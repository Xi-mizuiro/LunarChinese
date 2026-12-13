package lunarzh.agent;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 启动前只修 FreeLook 的视角枚举：中文显示名 -> 英文枚举 id。
 *
 * FreeLook 的 mode 用本地化显示名序列化（"前进" / "第三人称" / "第一人称"），
 * 而 Lunar 读档发生在中文语言表注入之前，此时 id() 是 Forward / Third / First，
 * 中文值匹配不上就回落默认 THIRD。这里在 premain（读档之前）把已写坏的值改回英文。
 *
 * 约束：只改 FreeLook 的 mode 字段；其它设置、其它 mod 一律不碰。
 */
public final class SettingsNormalizer {

    private static final Charset UTF8 = Charset.forName("UTF-8");

    /** 只认这三个值，其余任何字符串都不替换 */
    private static final Map<String, String> FREELOOK_MODE = new LinkedHashMap<String, String>();

    static {
        FREELOOK_MODE.put("前进", "Forward");
        FREELOOK_MODE.put("第三人称", "Third");
        FREELOOK_MODE.put("第一人称", "First");
    }

    private SettingsNormalizer() {
    }

    /** 只由 premain 调用：此时游戏还没读设置文件 */
    public static void run() {
        try {
            File game = findSettingsRoot();
            if (game == null) {
                LunarZhAgent.log("normalize: settings dir not found, skip");
                return;
            }
            File[] entries = game.listFiles();
            if (entries == null) {
                return;
            }
            int changed = 0;
            for (File entry : entries) {
                if (entry == null || !entry.isDirectory()) {
                    continue;
                }
                String name = entry.getName();
                if ("mods".equalsIgnoreCase(name) || name.startsWith("game-backup")
                        || name.startsWith("launcher-cache")) {
                    continue;
                }
                try {
                    if (fixProfile(entry)) {
                        changed++;
                    }
                } catch (Throwable t) {
                    LunarZhAgent.log("normalize " + name + " failed: " + t);
                }
            }
            if (changed > 0) {
                LunarZhAgent.log("normalize: done, profiles changed=" + changed);
            }
        } catch (Throwable t) {
            // 任何异常都不能影响游戏启动
            LunarZhAgent.log("normalize aborted: " + t);
        }
    }

    private static File findSettingsRoot() {
        java.util.List<String> homes = new ArrayList<String>();
        homes.add(System.getProperty("user.home"));
        homes.add(System.getenv("USERPROFILE"));
        homes.add(System.getenv("HOME"));
        for (String home : homes) {
            if (home == null || home.isEmpty()) {
                continue;
            }
            File win = new File(new File(home, ".lunarclient"), "settings" + File.separator + "game");
            if (win.isDirectory()) {
                return win;
            }
            File mac = new File(new File(new File(home, "Library"), "Application Support"),
                    "lunarclient" + File.separator + "settings" + File.separator + "game");
            if (mac.isDirectory()) {
                return mac;
            }
        }
        return null;
    }

    private static boolean fixProfile(File profile) throws IOException {
        boolean changed = false;
        File perMod = new File(new File(profile, "mods"), "FREELOOK.json");
        if (perMod.isFile()) {
            String text = readText(perMod);
            String out = rewrite(text, false, profile.getName() + "/mods/FREELOOK.json", "options.mode");
            if (!out.equals(text)) {
                writeText(perMod, out);
                changed = true;
            }
        }
        File monolithic = new File(profile, "mods.json");
        if (monolithic.isFile()) {
            String text = readText(monolithic);
            String out = rewrite(text, true, profile.getName() + "/mods.json", "FREELOOK.options.mode");
            if (!out.equals(text)) {
                writeText(monolithic, out);
                changed = true;
                File hashFile = new File(new File(profile, "mods"), ".monolithic-sha256");
                if (hashFile.isFile()) {
                    updateHash(hashFile, sha256(out));
                } else {
                    LunarZhAgent.log("normalize " + profile.getName()
                            + "/mods.json: no .monolithic-sha256, hash unchanged");
                }
            }
        }
        return changed;
    }

    private static String rewrite(String text, boolean monolithic, String label, String pathLabel) {
        JParser.Node root;
        try {
            root = new JParser(text).parse();
        } catch (Throwable t) {
            LunarZhAgent.log("normalize " + label + ": parse failed, skipped");
            return text;
        }
        JParser.StrNode mode = findMode(root, monolithic);
        if (mode == null) {
            return text;
        }
        String en = FREELOOK_MODE.get(mode.value);
        if (en == null) {
            return text;
        }
        LunarZhAgent.log("normalize " + label + ": " + pathLabel + " " + mode.value + " -> " + en);
        // 只替换这一段字符串字面量，其余字节原样保留
        return text.substring(0, mode.start) + "\"" + en + "\"" + text.substring(mode.end);
    }

    private static JParser.StrNode findMode(JParser.Node root, boolean monolithic) {
        JParser.Node node;
        if (monolithic) {
            node = child(child(child(root, "FREELOOK"), "options"), "mode");
            if (node == null) {
                node = child(child(child(child(root, "features"), "FREELOOK"), "options"), "mode");
            }
        } else {
            node = child(child(root, "options"), "mode");
        }
        return node instanceof JParser.StrNode ? (JParser.StrNode) node : null;
    }

    private static JParser.Node child(JParser.Node node, String key) {
        if (!(node instanceof JParser.ObjNode)) {
            return null;
        }
        return ((JParser.ObjNode) node).members.get(key);
    }

    private static void updateHash(File hashFile, String sha) throws IOException {
        String text = readText(hashFile);
        Matcher m = Pattern.compile("(?m)^mods\\.json=([0-9a-fA-F]{64})$").matcher(text);
        if (!m.find()) {
            LunarZhAgent.log("normalize: .monolithic-sha256 has no mods.json line, skipped");
            return;
        }
        String out = m.replaceFirst("mods.json=" + Matcher.quoteReplacement(sha));
        if (!out.equals(text)) {
            writeText(hashFile, out);
            LunarZhAgent.log("normalize: hash updated");
        }
    }

    private static String sha256(String text) throws IOException {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(text.getBytes(UTF8));
            StringBuilder sb = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                sb.append(String.format(Locale.ROOT, "%02x", b & 0xff));
            }
            return sb.toString();
        } catch (Exception e) {
            throw new IOException("sha256 unavailable");
        }
    }

    private static String readText(File file) throws IOException {
        FileInputStream in = new FileInputStream(file);
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
            }
            return new String(out.toByteArray(), UTF8);
        } finally {
            in.close();
        }
    }

    private static void writeText(File target, String text) throws IOException {
        byte[] bytes = text.getBytes(UTF8);
        File tmp = new File(target.getParentFile(), target.getName() + ".lunarzh.tmp");
        FileOutputStream fos = new FileOutputStream(tmp);
        try {
            fos.write(bytes);
            fos.getFD().sync();
        } finally {
            fos.close();
        }
        try {
            Files.move(tmp.toPath(), target.toPath(),
                    StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
        } finally {
            if (tmp.exists()) {
                tmp.delete();
            }
        }
    }

    /** 极简 JSON 解析：只为了拿到字符串字面量的起止位置，不做任何结构重写 */
    private static final class JParser {

        abstract static class Node {
            final int start;
            final int end;

            Node(int start, int end) {
                this.start = start;
                this.end = end;
            }
        }

        static final class StrNode extends Node {
            final String value;

            StrNode(int start, int end, String value) {
                super(start, end);
                this.value = value;
            }
        }

        static final class ObjNode extends Node {
            final LinkedHashMap<String, Node> members = new LinkedHashMap<String, Node>();

            ObjNode(int start, int end) {
                super(start, end);
            }
        }

        static final class ArrNode extends Node {
            final List<Node> items = new ArrayList<Node>();

            ArrNode(int start, int end) {
                super(start, end);
            }
        }

        static final class OtherNode extends Node {
            OtherNode(int start, int end) {
                super(start, end);
            }
        }

        private final String s;
        private final int len;
        private int i;

        JParser(String s) {
            this.s = s;
            this.len = s.length();
            if (len > 0 && s.charAt(0) == '\uFEFF') {
                i = 1;
            }
        }

        Node parse() {
            skip();
            Node v = value();
            skip();
            if (i != len) {
                throw new IllegalArgumentException("trailing data");
            }
            return v;
        }

        private void skip() {
            while (i < len) {
                char c = s.charAt(i);
                if (c == ' ' || c == '\t' || c == '\r' || c == '\n') {
                    i++;
                } else {
                    break;
                }
            }
        }

        private Node value() {
            skip();
            if (i >= len) {
                throw new IllegalArgumentException("eof");
            }
            char c = s.charAt(i);
            if (c == '{') {
                return object();
            }
            if (c == '[') {
                return array();
            }
            if (c == '"') {
                return string();
            }
            if (s.startsWith("true", i)) {
                i += 4;
                return new OtherNode(i - 4, i);
            }
            if (s.startsWith("false", i)) {
                i += 5;
                return new OtherNode(i - 5, i);
            }
            if (s.startsWith("null", i)) {
                i += 4;
                return new OtherNode(i - 4, i);
            }
            return number();
        }

        private Node object() {
            int start = i;
            i++;
            ObjNode node = new ObjNode(start, start);
            skip();
            if (i < len && s.charAt(i) == '}') {
                i++;
                return new ObjNode(start, i);
            }
            while (true) {
                skip();
                if (i >= len || s.charAt(i) != '"') {
                    throw new IllegalArgumentException("key expected");
                }
                StrNode key = string();
                skip();
                if (i >= len || s.charAt(i) != ':') {
                    throw new IllegalArgumentException("colon expected");
                }
                i++;
                node.members.put(key.value, value());
                skip();
                if (i < len && s.charAt(i) == ',') {
                    i++;
                    continue;
                }
                if (i < len && s.charAt(i) == '}') {
                    i++;
                    break;
                }
                throw new IllegalArgumentException("comma or brace expected");
            }
            return node;
        }

        private Node array() {
            int start = i;
            i++;
            ArrNode node = new ArrNode(start, start);
            skip();
            if (i < len && s.charAt(i) == ']') {
                i++;
                return new ArrNode(start, i);
            }
            while (true) {
                node.items.add(value());
                skip();
                if (i < len && s.charAt(i) == ',') {
                    i++;
                    continue;
                }
                if (i < len && s.charAt(i) == ']') {
                    i++;
                    break;
                }
                throw new IllegalArgumentException("comma or bracket expected");
            }
            return node;
        }

        private StrNode string() {
            int start = i;
            i++;
            StringBuilder sb = new StringBuilder();
            while (i < len) {
                char c = s.charAt(i);
                if (c == '"') {
                    i++;
                    return new StrNode(start, i, sb.toString());
                }
                if (c == '\\') {
                    i++;
                    if (i >= len) {
                        break;
                    }
                    char e = s.charAt(i++);
                    switch (e) {
                        case '"':
                            sb.append('"');
                            break;
                        case '\\':
                            sb.append('\\');
                            break;
                        case '/':
                            sb.append('/');
                            break;
                        case 'b':
                            sb.append('\b');
                            break;
                        case 'f':
                            sb.append('\f');
                            break;
                        case 'n':
                            sb.append('\n');
                            break;
                        case 'r':
                            sb.append('\r');
                            break;
                        case 't':
                            sb.append('\t');
                            break;
                        case 'u':
                            if (i + 4 > len) {
                                throw new IllegalArgumentException("bad unicode escape");
                            }
                            sb.append((char) Integer.parseInt(s.substring(i, i + 4), 16));
                            i += 4;
                            break;
                        default:
                            throw new IllegalArgumentException("bad escape");
                    }
                } else {
                    sb.append(c);
                    i++;
                }
            }
            throw new IllegalArgumentException("unclosed string");
        }

        private Node number() {
            int start = i;
            while (i < len) {
                char c = s.charAt(i);
                if ((c >= '0' && c <= '9') || c == '-' || c == '+' || c == '.'
                        || c == 'e' || c == 'E') {
                    i++;
                } else {
                    break;
                }
            }
            if (start == i) {
                throw new IllegalArgumentException("number expected");
            }
            return new OtherNode(start, i);
        }
    }
}
