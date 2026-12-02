package lunarzh;

import java.io.File;
import java.io.FileInputStream;
import java.security.MessageDigest;
import java.util.Locale;

/**
 * 运行期元信息：jar 大小、SHA-256、作者、链接。
 * 首次读取时算一次，之后静态复用，避免每帧做 IO。
 */
public final class LunarZhMeta {

    public static final String AUTHORS = "Trusler / Xi_mizuiro (XXXi)";
    public static final String AUTHOR1 = "Trusler";
    public static final String AUTHOR2 = "Xi_mizuiro";

    /** 仓库与主页地址，改这里即可 */
    public static final String URL_REPO = "https://github.com/Xi-mizuiro/LunarChinese";
    public static final String URL_AUTHOR1 = "https://github.com/Trusler258";
    public static final String URL_AUTHOR2 = "https://github.com/Xi-mizuiro";

    private static final char[] HEX = "0123456789ABCDEF".toCharArray();

    private static String hash;
    private static long size;
    private static boolean loaded;

    private LunarZhMeta() {
    }

    public static synchronized void ensure() {
        if (loaded) {
            return;
        }
        loaded = true;
        try {
            File self = new File(LunarZhMeta.class.getProtectionDomain()
                    .getCodeSource().getLocation().toURI());
            if (!self.isFile()) {
                hash = "开发环境";
                return;
            }
            size = self.length();
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            FileInputStream in = new FileInputStream(self);
            try {
                byte[] buf = new byte[16384];
                int n;
                while ((n = in.read(buf)) > 0) {
                    md.update(buf, 0, n);
                }
            } finally {
                in.close();
            }
            byte[] digest = md.digest();
            StringBuilder sb = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                sb.append(HEX[(b >>> 4) & 0x0F]).append(HEX[b & 0x0F]);
            }
            hash = sb.toString();
        } catch (Throwable t) {
            hash = "校验不可用";
        }
    }

    /** 首 8 位 + 后 8 位，长度不足时原样返回 */
    public static String shortHash() {
        ensure();
        if (hash == null) {
            return "未读取";
        }
        if (hash.length() < 20) {
            return hash;
        }
        return hash.substring(0, 8) + "..." + hash.substring(hash.length() - 8);
    }

    public static long size() {
        ensure();
        return size;
    }

    /** "3,279,037 字节"，未知时返回空串 */
    public static String sizeText() {
        ensure();
        return size > 0 ? String.format(Locale.ROOT, "%,d 字节", size) : "";
    }

    /** 系统标识：Windows x64 / macOS arm64 / Linux x64，用于多平台反馈 */
    public static String platform() {
        String arch = System.getProperty("os.arch", "");
        String a = arch.toLowerCase(Locale.ROOT);
        String archName;
        if (a.equals("aarch64") || a.equals("arm64")) {
            archName = "arm64";
        } else if (a.contains("64")) {
            archName = "x64";
        } else if (a.contains("arm")) {
            archName = "arm";
        } else if (a.contains("86")) {
            archName = "x86";
        } else {
            archName = arch.length() > 0 ? arch : "unknown";
        }
        return LunarZhPlatform.NAME + " " + archName;
    }

    /** 用系统默认浏览器打开链接，放到后台线程避免卡主线程 */
    public static void openUrl(final String url) {
        LunarZhMod.log("open url: " + url);
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    if (java.awt.Desktop.isDesktopSupported()) {
                        java.awt.Desktop d = java.awt.Desktop.getDesktop();
                        if (d.isSupported(java.awt.Desktop.Action.BROWSE)) {
                            d.browse(new java.net.URI(url));
                            return;
                        }
                    }
                } catch (Throwable ignored) {
                }
                String[] cmd = LunarZhPlatform.openCommand(url);
                if (cmd != null) {
                    try {
                        Runtime.getRuntime().exec(cmd);
                    } catch (Throwable t) {
                        LunarZhMod.log("open url failed: " + t);
                    }
                }
            }
        }, "lunarzh-open-url");
        t.setDaemon(true);
        t.start();
    }
}
