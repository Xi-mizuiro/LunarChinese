package lunarzh;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * 语言表目录：内置中文、英文原文、用户自定义译文。
 * 语言表来自模组内置 zh_CN.json，英文原文来自 lunar-lang.jar 的 en_US.json。
 */
public final class LunarZhTextCatalog {

    public static final class Entry {
        public final String path;
        public final String en;
        public final String zh;
        public final boolean reference;
        public final boolean overridden;
        public final boolean fileOverride;

        Entry(String path, String en, String zh, boolean reference, boolean overridden, boolean fileOverride) {
            this.path = path;
            this.en = en == null ? "" : en;
            this.zh = zh == null ? "" : zh;
            this.reference = reference;
            this.overridden = overridden;
            this.fileOverride = fileOverride;
        }
    }

    public static final String WEB_CATEGORY = "web";
    public static final String REFERENCE_CATEGORY = "ref";
    private static final String WEB_PREFIX = "web::";
    private static final String LANG_WEB_PREFIX = "web|";

    private static final Map<String, String> CATEGORY_NAMES = new LinkedHashMap<String, String>();
    private static final List<String> CATEGORY_ORDER = new ArrayList<String>();

    private static JsonObject chinese;
    private static final Map<String, String> FLAT_ZH = new HashMap<String, String>();
    private static final Map<String, String> FLAT_EN = new HashMap<String, String>();
    private static final Map<String, String> OVERRIDES = new LinkedHashMap<String, String>();
    private static final Map<String, String> LANGUAGE_FILE = new LinkedHashMap<String, String>();
    private static final Map<String, String> WEB_MAP = new LinkedHashMap<String, String>();
    private static final Map<String, String> WEB_OVERRIDES = new LinkedHashMap<String, String>();
    private static final Map<String, String> WEB_FILE = new LinkedHashMap<String, String>();
    private static final Map<String, List<Entry>> CACHE = new HashMap<String, List<Entry>>();
    private static List<Entry> searchCache;
    private static String searchQuery = "";
    private static boolean loaded;

    static {
        CATEGORY_NAMES.put("features", "功能");
        CATEGORY_NAMES.put("shared_info", "共享信息");
        CATEGORY_NAMES.put("main_menu", "主菜单");
        CATEGORY_NAMES.put("time", "时间");
        CATEGORY_NAMES.put("settings", "设置");
        CATEGORY_NAMES.put("gui", "界面");
        CATEGORY_NAMES.put("polling_rate", "轮询率");
        CATEGORY_NAMES.put("live_experience", "实时体验");
        CATEGORY_NAMES.put("rewind", "回放编辑");
        CATEGORY_NAMES.put("messages", "消息");
        CATEGORY_NAMES.put("popups", "弹窗");
        CATEGORY_NAMES.put("safety", "安全");
        CATEGORY_NAMES.put("user", "用户");
        CATEGORY_NAMES.put("date", "日期");
        CATEGORY_NAMES.put(WEB_CATEGORY, "网页 UI（可改）");
        CATEGORY_NAMES.put(REFERENCE_CATEGORY, "原生标签（参考，只读）");
    }

    private LunarZhTextCatalog() {
    }

    public static synchronized void ensureLoaded() {
        if (loaded) {
            return;
        }
        loaded = true;
        try {
            InputStream in = LunarZhTextCatalog.class.getResourceAsStream("/lunarzh/zh_CN.json");
            if (in != null) {
                try {
                    chinese = new JsonParser().parse(new InputStreamReader(in, StandardCharsets.UTF_8))
                            .getAsJsonObject();
                } finally {
                    in.close();
                }
            }
        } catch (Throwable t) {
            LunarZhMod.log("text catalog zh load failed: " + t);
        }
        if (chinese == null) {
            chinese = new JsonObject();
        }
        flatten(chinese, "", FLAT_ZH);
        loadOverrides();
        loadEnglish();
        loadWebMap();
        loadLanguageFile();
        buildCategories();
    }

    private static void loadEnglish() {
        try {
            File jar = findLangJar();
            if (jar == null) {
                return;
            }
            ZipFile zip = new ZipFile(jar);
            try {
                ZipEntry e = zip.getEntry("lang/lunar/en_US.json");
                if (e == null) {
                    return;
                }
                InputStreamReader r = new InputStreamReader(zip.getInputStream(e), StandardCharsets.UTF_8);
                try {
                    JsonObject en = new JsonParser().parse(r).getAsJsonObject();
                    flatten(en, "", FLAT_EN);
                } finally {
                    r.close();
                }
            } finally {
                zip.close();
            }
        } catch (Throwable t) {
            LunarZhMod.log("text catalog en load failed: " + t);
        }
    }

    private static File findLangJar() {
        File lunar = LunarZhMod.locateLunarJar();
        if (lunar != null) {
            File f = new File(lunar.getParentFile(), "lunar-lang.jar");
            if (f.isFile()) {
                return f;
            }
        }
        File fallback = new File(System.getProperty("user.home"),
                ".lunarclient/offline/multiver/lunar-lang.jar");
        return fallback.isFile() ? fallback : null;
    }

    private static void buildCategories() {
        CATEGORY_ORDER.clear();
        for (Map.Entry<String, JsonElement> e : chinese.entrySet()) {
            if ("language".equals(e.getKey()) || !e.getValue().isJsonObject()) {
                continue;
            }
            CATEGORY_ORDER.add(e.getKey());
        }
        CATEGORY_ORDER.add(WEB_CATEGORY);
        CATEGORY_ORDER.add(REFERENCE_CATEGORY);
    }

    /** 解析 i18n.js 顶部的 MAP 对象，作为网页 UI 的可编辑译文 */
    private static void loadWebMap() {
        try {
            InputStream in = LunarZhTextCatalog.class.getResourceAsStream("/lunarzh/i18n.js");
            if (in == null) {
                return;
            }
            byte[] buf = new byte[in.available() > 0 ? in.available() : 4096];
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            try {
                int n;
                while ((n = in.read(buf)) > 0) {
                    bos.write(buf, 0, n);
                }
            } finally {
                in.close();
            }
            String js = new String(bos.toByteArray(), StandardCharsets.UTF_8);
            int start = js.indexOf("var MAP = {");
            if (start < 0) {
                return;
            }
            int end = js.indexOf("\n};", start);
            if (end < 0) {
                end = js.indexOf("};", start);
            }
            if (end < 0) {
                return;
            }
            String block = js.substring(start, end);
            java.util.regex.Matcher m = java.util.regex.Pattern.compile(
                    "^\\s*\"((?:\\\\.|[^\"\\\\])*)\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"\\s*,?\\s*$",
                    java.util.regex.Pattern.MULTILINE).matcher(block);
            while (m.find()) {
                WEB_MAP.put(unescapeJs(m.group(1)), unescapeJs(m.group(2)));
            }
        } catch (Throwable t) {
            LunarZhMod.log("text catalog web map load failed: " + t);
        }
    }

    private static String unescapeJs(String s) {
        if (s == null || s.indexOf('\\') < 0) {
            return s == null ? "" : s;
        }
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c != '\\' || i + 1 >= s.length()) {
                sb.append(c);
                continue;
            }
            char n = s.charAt(++i);
            if (n == 'n') sb.append('\n');
            else if (n == 't') sb.append('\t');
            else if (n == 'r') sb.append('\r');
            else if (n == 'u' && i + 4 < s.length()) {
                try {
                    sb.append((char) Integer.parseInt(s.substring(i + 1, i + 5), 16));
                    i += 4;
                } catch (Throwable t) {
                    sb.append(n);
                }
            } else {
                sb.append(n);
            }
        }
        return sb.toString();
    }

    /**
     * 可编辑语言文件：config/lunarzh.lang
     * 语言表条目写成 key=中文，网页 UI 条目写成 web|English=中文。
     * 文件中与内置译文不同的条目会作为覆盖生效；文件不存在时自动生成完整语料库。
     */
    public static File languageFile() {
        try {
            File dir = new File(net.minecraft.client.Minecraft.func_71410_x().field_71412_D, "config");
            return new File(dir, "lunarzh.lang");
        } catch (Throwable t) {
            return new File(System.getProperty("user.home"), ".lunarclient/lunarzh.lang");
        }
    }

    private static void loadLanguageFile() {
        File f = languageFile();
        if (!f.isFile()) {
            // 首次启动：释放完整中文语料库
            exportLanguageFile(false);
            return;
        }
        try {
            BufferedReader r = new BufferedReader(new InputStreamReader(
                    new FileInputStream(f), StandardCharsets.UTF_8));
            try {
                String line;
                boolean first = true;
                while ((line = r.readLine()) != null) {
                    if (first) {
                        first = false;
                        if (line.length() > 0 && line.charAt(0) == '\ufeff') {
                            line = line.substring(1);
                        }
                    }
                    String trimmed = line.trim();
                    if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                        continue;
                    }
                    int eq = indexOfUnescapedEquals(line);
                    if (eq <= 0) {
                        continue;
                    }
                    String keyPart = line.substring(0, eq);
                    String rawValue = line.substring(eq + 1);
                    // 支持 key = value 的写法，同时保留译文本身以空格开头的情况
                    if (keyPart.endsWith(" ") && rawValue.startsWith(" ")) {
                        rawValue = rawValue.substring(1);
                    }
                    String rawKey = keyPart.trim();
                    if (rawKey.startsWith(LANG_WEB_PREFIX)) {
                        String key = unescapeLang(rawKey.substring(LANG_WEB_PREFIX.length()));
                        String value = unescapeLang(rawValue);
                        if (!value.equals(WEB_MAP.get(key))) {
                            WEB_FILE.put(key, value);
                        }
                    } else {
                        String key = unescapeLang(rawKey);
                        String value = unescapeLang(rawValue);
                        if (!value.equals(FLAT_ZH.get(key))) {
                            LANGUAGE_FILE.put(key, value);
                        }
                    }
                }
            } finally {
                r.close();
            }
            LunarZhMod.log("language file loaded: lang=" + LANGUAGE_FILE.size()
                    + " web=" + WEB_FILE.size());
        } catch (Throwable t) {
            LunarZhMod.log("language file load failed: " + t);
        }
    }

    /** 导出当前生效的完整中文语料库；backup=true 时先把旧文件备份为 .bak */
    public static boolean exportLanguageFile(boolean backup) {
        try {
            File f = languageFile();
            File dir = f.getParentFile();
            if (dir != null && !dir.isDirectory() && !dir.mkdirs()) {
                return false;
            }
            if (backup && f.isFile()) {
                File bak = new File(f.getPath() + ".bak");
                copyFile(f, bak);
            }
            TreeMap<String, String> lang = new TreeMap<String, String>();
            lang.putAll(FLAT_ZH);
            lang.putAll(LANGUAGE_FILE);
            lang.putAll(OVERRIDES);
            TreeMap<String, String> web = new TreeMap<String, String>();
            web.putAll(WEB_MAP);
            web.putAll(WEB_FILE);
            web.putAll(WEB_OVERRIDES);
            if (lang.isEmpty() && web.isEmpty()) {
                LunarZhMod.log("language file export skipped: empty corpus");
                return false;
            }
            StringBuilder sb = new StringBuilder(262144);
            sb.append("# LunarChinese 语言文件\n");
            sb.append("# 语言表：key=中文\n");
            sb.append("# 网页 UI：web|English=中文\n");
            sb.append("# 以 # 开头为注释；换行/制表符/反斜杠/等号请写成 \\n \\t \\\\ \\=\n");
            sb.append("# 修改后重启游戏，或在「设置 - 语言文件」里点「重新加载」\n");
            sb.append("# 本文件共 ").append(lang.size()).append(" 条语言表译文、")
                    .append(web.size()).append(" 条网页译文\n\n");
            sb.append("# ===== 语言表 =====\n");
            for (Map.Entry<String, String> e : lang.entrySet()) {
                sb.append(escapeLang(e.getKey())).append('=')
                        .append(escapeLang(e.getValue())).append('\n');
            }
            sb.append("\n# ===== 网页 UI =====\n");
            for (Map.Entry<String, String> e : web.entrySet()) {
                sb.append(LANG_WEB_PREFIX).append(escapeLang(e.getKey())).append('=')
                        .append(escapeLang(e.getValue())).append('\n');
            }
            if (!writeTextSafe(f, sb.toString())) {
                LunarZhMod.log("language file export failed: safe write returned false");
                return false;
            }
            LunarZhMod.log("language file exported: " + f.getAbsolutePath()
                    + " lang=" + lang.size() + " web=" + web.size());
            return true;
        } catch (Throwable t) {
            LunarZhMod.log("language file export failed: " + t);
            return false;
        }
    }

    /** 重新读取 config/lunarzh.lang 并立即应用 */
    public static int reloadLanguageFile() {
        ensureLoaded();
        LANGUAGE_FILE.clear();
        WEB_FILE.clear();
        loadLanguageFile();
        CACHE.clear();
        searchCache = null;
        searchQuery = "";
        LunarZhMod.applyOverridesNow();
        LunarZhMod.refreshWebOverrides();
        LunarZhMod.refreshLanguageUi();
        return LANGUAGE_FILE.size() + WEB_FILE.size();
    }

    public static int languageFileOverrideCount() {
        ensureLoaded();
        return LANGUAGE_FILE.size() + WEB_FILE.size();
    }

    public static int languageEntryCount() {
        ensureLoaded();
        return FLAT_ZH.size();
    }

    public static int webEntryCount() {
        ensureLoaded();
        return WEB_MAP.size();
    }

    public static boolean hasFileOverride(String path) {
        ensureLoaded();
        if (path != null && path.startsWith(WEB_PREFIX)) {
            return WEB_FILE.containsKey(path.substring(WEB_PREFIX.length()));
        }
        return LANGUAGE_FILE.containsKey(path);
    }

    private static void copyFile(File src, File dst) throws java.io.IOException {
        java.io.FileInputStream in = new java.io.FileInputStream(src);
        try {
            java.io.FileOutputStream out = new java.io.FileOutputStream(dst);
            try {
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) {
                    out.write(buf, 0, n);
                }
            } finally {
                out.close();
            }
        } finally {
            in.close();
        }
    }

    /**
     * 安全写入文本：先写 .lunarzh.tmp 并 sync，再原子替换；原子替换失败时回退普通替换。
     * 与 launcher.json 的写入策略一致，避免写入中断留下半截文件。
     */
    private static boolean writeTextSafe(File f, String text) {
        File dir = f.getParentFile();
        if (dir != null && !dir.isDirectory() && !dir.mkdirs()) {
            return false;
        }
        File tmp = new File(f.getPath() + ".lunarzh.tmp");
        FileOutputStream out = null;
        try {
            out = new FileOutputStream(tmp);
            out.write(text.getBytes(StandardCharsets.UTF_8));
            out.flush();
            out.getFD().sync();
            out.close();
            out = null;
            try {
                java.nio.file.Files.move(tmp.toPath(), f.toPath(),
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                        java.nio.file.StandardCopyOption.ATOMIC_MOVE);
            } catch (Throwable atomicFail) {
                LunarZhMod.log("atomic replace failed, fallback: " + atomicFail);
                if (f.isFile() && !f.delete()) {
                    return false;
                }
                if (!tmp.renameTo(f)) {
                    copyFile(tmp, f);
                }
            }
            return true;
        } catch (Throwable t) {
            LunarZhMod.log("safe write failed: " + f + " " + t);
            return false;
        } finally {
            if (out != null) {
                try {
                    out.close();
                } catch (Throwable ignored) {
                }
            }
            if (tmp.isFile()) {
                tmp.delete();
            }
        }
    }

    private static String escapeLang(String s) {
        if (s == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\') sb.append("\\\\");
            else if (c == '\n') sb.append("\\n");
            else if (c == '\r') sb.append("\\r");
            else if (c == '\t') sb.append("\\t");
            else if (c == '=') sb.append("\\=");
            else sb.append(c);
        }
        return sb.toString();
    }

    /** 找到第一个未被反斜杠转义的等号，支持网页键名里本身带 = */
    private static int indexOfUnescapedEquals(String s) {
        int slashes = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\') {
                slashes++;
                continue;
            }
            if (c == '=' && slashes % 2 == 0) {
                return i;
            }
            slashes = 0;
        }
        return -1;
    }

    private static String unescapeLang(String s) {
        if (s == null || s.indexOf('\\') < 0) {
            return s == null ? "" : s;
        }
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c != '\\' || i + 1 >= s.length()) {
                sb.append(c);
                continue;
            }
            char n = s.charAt(++i);
            if (n == 'n') sb.append('\n');
            else if (n == 'r') sb.append('\r');
            else if (n == 't') sb.append('\t');
            else sb.append(n);
        }
        return sb.toString();
    }

    /** 网页覆盖表，供注入脚本使用；语言文件优先，GUI 自定义最后覆盖 */
    public static String webOverridesJson() {
        ensureLoaded();
        JsonObject obj = new JsonObject();
        for (Map.Entry<String, String> e : WEB_FILE.entrySet()) {
            obj.addProperty(e.getKey(), e.getValue());
        }
        for (Map.Entry<String, String> e : WEB_OVERRIDES.entrySet()) {
            obj.addProperty(e.getKey(), e.getValue());
        }
        return obj.toString();
    }

    private static void flatten(JsonObject obj, String prefix, Map<String, String> out) {
        for (Map.Entry<String, JsonElement> e : obj.entrySet()) {
            String path = prefix.isEmpty() ? e.getKey() : prefix + "." + e.getKey();
            JsonElement v = e.getValue();
            if (v.isJsonObject()) {
                flatten(v.getAsJsonObject(), path, out);
            } else if (v.isJsonPrimitive() && v.getAsJsonPrimitive().isString()) {
                out.put(path, v.getAsString());
            }
        }
    }

    public static synchronized void setEnglishSnapshot(JsonObject en) {
        if (en == null) {
            return;
        }
        Map<String, String> temp = new HashMap<String, String>();
        flatten(en, "", temp);
        for (Map.Entry<String, String> e : temp.entrySet()) {
            if (!FLAT_EN.containsKey(e.getKey())) {
                FLAT_EN.put(e.getKey(), e.getValue());
            }
        }
    }

    public static List<String> categories() {
        ensureLoaded();
        return CATEGORY_ORDER;
    }

    public static String categoryName(String key) {
        String name = CATEGORY_NAMES.get(key);
        return name == null ? key : name;
    }

    public static List<Entry> entries(String category) {
        ensureLoaded();
        if (REFERENCE_CATEGORY.equals(category)) {
            return referenceEntries();
        }
        if (WEB_CATEGORY.equals(category)) {
            List<Entry> cached = CACHE.get(WEB_CATEGORY);
            if (cached != null) {
                return cached;
            }
            List<Entry> out = new ArrayList<Entry>();
            for (Map.Entry<String, String> e : WEB_MAP.entrySet()) {
                String path = WEB_PREFIX + e.getKey();
                String key = e.getKey();
                boolean gui = WEB_OVERRIDES.containsKey(key);
                boolean file = !gui && WEB_FILE.containsKey(key);
                String zh = gui ? WEB_OVERRIDES.get(key) : (file ? WEB_FILE.get(key) : e.getValue());
                out.add(new Entry(path, key, zh, false, gui, file));
            }
            CACHE.put(WEB_CATEGORY, out);
            return out;
        }
        List<Entry> cached = CACHE.get(category);
        if (cached != null) {
            return cached;
        }
        List<Entry> out = new ArrayList<Entry>();
        JsonElement root = chinese.get(category);
        if (root != null && root.isJsonObject()) {
            Map<String, String> flat = new LinkedHashMap<String, String>();
            flatten(root.getAsJsonObject(), category, flat);
            for (Map.Entry<String, String> e : flat.entrySet()) {
                String path = e.getKey();
                String builtin = e.getValue();
                boolean gui = OVERRIDES.containsKey(path);
                boolean file = !gui && LANGUAGE_FILE.containsKey(path);
                String zh = gui ? OVERRIDES.get(path) : (file ? LANGUAGE_FILE.get(path) : builtin);
                out.add(new Entry(path, FLAT_EN.get(path), zh, false, gui, file));
            }
        }
        Collections.sort(out, new java.util.Comparator<Entry>() {
            @Override
            public int compare(Entry a, Entry b) {
                return a.path.compareToIgnoreCase(b.path);
            }
        });
        CACHE.put(category, out);
        return out;
    }

    private static List<Entry> referenceEntries() {
        List<Entry> out = new ArrayList<Entry>();
        String[] lines = LunarZhMod.referenceLines();
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            if (line == null || line.isEmpty()) {
                continue;
            }
            String[] parts = line.split("\t");
            String en = parts.length > 0 ? parts[0] : "";
            String zh = parts.length > 1 ? parts[1] : "";
            String note = parts.length > 2 ? parts[2] : "参考";
            out.add(new Entry("#" + (i + 1) + "  " + note, en, zh, true, false, false));
        }
        return out;
    }

    public static List<Entry> search(String query) {
        ensureLoaded();
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) {
            return Collections.emptyList();
        }
        if (q.equals(searchQuery) && searchCache != null) {
            return searchCache;
        }
        List<Entry> all = new ArrayList<Entry>();
        for (String key : CATEGORY_ORDER) {
            if (REFERENCE_CATEGORY.equals(key)) {
                continue;
            }
            all.addAll(entries(key));
        }
        List<Entry> out = new ArrayList<Entry>();
        for (Entry e : all) {
            if (e.path.toLowerCase(Locale.ROOT).contains(q)
                    || e.en.toLowerCase(Locale.ROOT).contains(q)
                    || e.zh.toLowerCase(Locale.ROOT).contains(q)) {
                out.add(e);
            }
        }
        searchQuery = q;
        searchCache = out;
        return out;
    }

    public static String builtinZh(String path) {
        ensureLoaded();
        if (path != null && path.startsWith(WEB_PREFIX)) {
            return WEB_MAP.get(path.substring(WEB_PREFIX.length()));
        }
        return FLAT_ZH.get(path);
    }

    public static boolean hasOverride(String path) {
        ensureLoaded();
        if (path != null && path.startsWith(WEB_PREFIX)) {
            return WEB_OVERRIDES.containsKey(path.substring(WEB_PREFIX.length()));
        }
        return OVERRIDES.containsKey(path);
    }

    public static void setOverride(String path, String value) {
        ensureLoaded();
        if (value == null) {
            value = "";
        }
        if (path != null && path.startsWith(WEB_PREFIX)) {
            String key = path.substring(WEB_PREFIX.length());
            String base = WEB_FILE.containsKey(key) ? WEB_FILE.get(key) : WEB_MAP.get(key);
            if (value.equals(base)) {
                WEB_OVERRIDES.remove(key);
            } else {
                WEB_OVERRIDES.put(key, value);
            }
        } else {
            String base = LANGUAGE_FILE.containsKey(path) ? LANGUAGE_FILE.get(path) : FLAT_ZH.get(path);
            if (value.equals(base)) {
                OVERRIDES.remove(path);
            } else {
                OVERRIDES.put(path, value);
            }
        }
        invalidate();
        saveOverrides();
    }

    public static void clearOverride(String path) {
        ensureLoaded();
        boolean changed;
        if (path != null && path.startsWith(WEB_PREFIX)) {
            changed = WEB_OVERRIDES.remove(path.substring(WEB_PREFIX.length())) != null;
        } else {
            changed = OVERRIDES.remove(path) != null;
        }
        if (changed) {
            invalidate();
            saveOverrides();
        }
    }

    private static void invalidate() {
        CACHE.clear();
        searchCache = null;
        searchQuery = "";
        LunarZhMod.applyOverridesNow();
        LunarZhMod.refreshWebOverrides();
        LunarZhMod.refreshLanguageUi();
    }

    public static void applyOverrides(JsonObject target) {
        if (target == null) {
            return;
        }
        ensureLoaded();
        for (Map.Entry<String, String> e : LANGUAGE_FILE.entrySet()) {
            setPath(target, e.getKey(), e.getValue());
        }
        for (Map.Entry<String, String> e : OVERRIDES.entrySet()) {
            setPath(target, e.getKey(), e.getValue());
        }
    }

    private static void setPath(JsonObject target, String path, String value) {
        String[] parts = path.split("\\.");
        JsonObject cur = target;
        for (int i = 0; i < parts.length - 1; i++) {
            JsonElement e = cur.get(parts[i]);
            if (e == null || !e.isJsonObject()) {
                return;
            }
            cur = e.getAsJsonObject();
        }
        cur.addProperty(parts[parts.length - 1], value);
    }

    private static File overridesFile() {
        try {
            File dir = new File(net.minecraft.client.Minecraft.func_71410_x().field_71412_D, "config");
            return new File(dir, "lunarzh-tr.json");
        } catch (Throwable t) {
            return new File(System.getProperty("user.home"), ".lunarclient/lunarzh-tr.json");
        }
    }

    private static void loadOverrides() {
        File f = overridesFile();
        if (!f.isFile()) {
            return;
        }
        try {
            java.io.InputStreamReader r = new java.io.InputStreamReader(
                    new java.io.FileInputStream(f), StandardCharsets.UTF_8);
            try {
                JsonObject obj = new JsonParser().parse(r).getAsJsonObject();
                for (Map.Entry<String, JsonElement> e : obj.entrySet()) {
                    if (!e.getValue().isJsonPrimitive()) {
                        continue;
                    }
                    String key = e.getKey();
                    if (key.startsWith(WEB_PREFIX)) {
                        WEB_OVERRIDES.put(key.substring(WEB_PREFIX.length()), e.getValue().getAsString());
                    } else {
                        OVERRIDES.put(key, e.getValue().getAsString());
                    }
                }
            } finally {
                r.close();
            }
        } catch (Throwable t) {
            LunarZhMod.log("text overrides load failed: " + t);
        }
    }

    private static void saveOverrides() {
        try {
            File f = overridesFile();
            JsonObject obj = new JsonObject();
            for (Map.Entry<String, String> e : OVERRIDES.entrySet()) {
                obj.addProperty(e.getKey(), e.getValue());
            }
            for (Map.Entry<String, String> e : WEB_OVERRIDES.entrySet()) {
                obj.addProperty(WEB_PREFIX + e.getKey(), e.getValue());
            }
            String text = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(obj);
            // 写前校验：保证落盘的始终是合法 JSON
            try {
                new JsonParser().parse(text);
            } catch (Throwable bad) {
                LunarZhMod.log("text overrides json invalid, skip save: " + bad);
                return;
            }
            if (f.isFile()) {
                copyFile(f, new File(f.getPath() + ".bak"));
            }
            if (!writeTextSafe(f, text)) {
                LunarZhMod.log("text overrides save failed: safe write returned false");
            }
        } catch (Throwable t) {
            LunarZhMod.log("text overrides save failed: " + t);
        }
    }
}
