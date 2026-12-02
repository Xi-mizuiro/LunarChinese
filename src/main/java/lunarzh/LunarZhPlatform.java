package lunarzh;

import java.io.File;
import java.util.Locale;

/**
 * 平台标识与平台相关路径。
 * 平台专属逻辑统一用 WINDOWS / MACOS / LINUX 判断，值为 1 时才执行，
 * 避免 Windows 专用命令或路径在 macOS/Linux 上被执行。
 */
public final class LunarZhPlatform {

    /** 1 表示当前系统，0 表示不是 */
    public static final int WINDOWS;
    public static final int MACOS;
    public static final int LINUX;
    public static final String NAME;

    static {
        String os = System.getProperty("os.name", "");
        String lower = os.toLowerCase(Locale.ROOT);
        boolean win = lower.contains("win");
        boolean mac = lower.contains("mac") || lower.contains("darwin");
        boolean linux = lower.contains("linux");
        WINDOWS = win ? 1 : 0;
        MACOS = mac ? 1 : 0;
        LINUX = linux ? 1 : 0;
        if (win) {
            NAME = "Windows";
        } else if (mac) {
            NAME = "macOS";
        } else if (linux) {
            NAME = "Linux";
        } else {
            NAME = os.length() > 0 ? os : "Unknown";
        }
    }

    private LunarZhPlatform() {
    }

    /** 系统浏览器打开命令：Windows 用 rundll32，macOS 用 open，Linux 用 xdg-open */
    public static String[] openCommand(String url) {
        if (WINDOWS == 1) {
            return new String[]{"rundll32", "url.dll,FileProtocolHandler", url};
        }
        if (MACOS == 1) {
            return new String[]{"open", url};
        }
        if (LINUX == 1) {
            return new String[]{"xdg-open", url};
        }
        return null;
    }

    /** Lunar 启动器配置文件：原生安装三平台都是 ~/.lunarclient/settings/launcher.json */
    public static File launcherConfig() {
        return new File(System.getProperty("user.home", "."), ".lunarclient/settings/launcher.json");
    }

    /**
     * 系统字体目录，供自定义字体浏览使用；找不到时回退到用户主目录。
     * 内置字体仍是默认入口，这里只在用户主动点击时使用。
     */
    public static File fontDir() {
        File dir = null;
        if (WINDOWS == 1) {
            String win = System.getenv("WINDIR");
            dir = new File(win == null || win.length() == 0 ? "C:\\Windows" : win, "Fonts");
        } else if (MACOS == 1) {
            dir = new File("/System/Library/Fonts");
        } else if (LINUX == 1) {
            dir = new File("/usr/share/fonts");
            if (!dir.isDirectory()) {
                dir = new File(System.getProperty("user.home", "."), ".fonts");
            }
        }
        if (dir != null && dir.isDirectory()) {
            return dir;
        }
        return new File(System.getProperty("user.home", "."));
    }
}
