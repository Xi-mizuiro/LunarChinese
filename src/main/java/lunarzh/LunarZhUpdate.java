package lunarzh;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * 更新检查：异步拉取仓库根目录的 update.json，只读取版本号、发布页和说明。
 * 优先 raw.githubusercontent.com，失败后回退 jsDelivr；不阻塞客户端线程，也不上传任何数据。
 */
public final class LunarZhUpdate {

    private static final String RELEASES = "https://github.com/Xi-mizuiro/LunarChinese/releases";
    /** 国内网络下 jsDelivr 的 fastly / gcore / testingcf 镜像可用，raw 作为最后兜底 */
    private static final String[] SOURCES = {
            "https://fastly.jsdelivr.net/gh/Xi-mizuiro/LunarChinese@main/update.json",
            "https://gcore.jsdelivr.net/gh/Xi-mizuiro/LunarChinese@main/update.json",
            "https://testingcf.jsdelivr.net/gh/Xi-mizuiro/LunarChinese@main/update.json",
            "https://raw.githubusercontent.com/Xi-mizuiro/LunarChinese/main/update.json"
    };

    public static volatile boolean checking;
    public static volatile boolean checked;
    public static volatile String latest = "";
    public static volatile String url = "";
    public static volatile String notes = "";
    public static volatile String error = "";
    public static volatile long checkedAt;

    private LunarZhUpdate() {
    }

    /** 远端版本高于当前版本时为 true */
    public static boolean hasUpdate() {
        return latest.length() > 0 && compare(latest, LunarZhMod.VERSION) > 0;
    }

    public static void checkAsync() {
        if (checking) {
            return;
        }
        checking = true;
        checked = false;
        error = "";
        latest = "";
        url = "";
        notes = "";
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                runCheck();
            }
        }, "lunarzh-update");
        t.setDaemon(true);
        t.start();
    }

    private static void runCheck() {
        String text = null;
        String lastErr = "";
        for (String src : SOURCES) {
            try {
                text = fetch(src);
                if (text != null && text.length() > 0) {
                    break;
                }
            } catch (Throwable e) {
                lastErr = e.getClass().getSimpleName();
            }
        }
        if (text == null || text.length() == 0) {
            error = lastErr.length() > 0 ? "网络不可用（" + lastErr + "）" : "网络不可用";
        } else {
            try {
                JsonObject o = new JsonParser().parse(text).getAsJsonObject();
                latest = opt(o, "version");
                url = opt(o, "url");
                notes = opt(o, "notes");
                // 只接受本仓库的发布页，避免镜像内容被篡改后跳到别处
                if (!url.startsWith("https://github.com/Xi-mizuiro/LunarChinese/releases/")) {
                    url = RELEASES;
                }
                if (latest.length() == 0) {
                    error = "清单缺少版本号";
                }
            } catch (Throwable e) {
                error = "清单解析失败";
            }
        }
        checked = true;
        checkedAt = System.currentTimeMillis();
        checking = false;
        LunarZhMod.log("update check: current=" + LunarZhMod.VERSION + " latest=" + latest
                + " error=" + error);
    }

    private static String fetch(String src) throws Exception {
        String u = src + (src.indexOf('?') >= 0 ? "&" : "?") + "t=" + System.currentTimeMillis();
        HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection();
        try {
            c.setConnectTimeout(5000);
            c.setReadTimeout(8000);
            c.setInstanceFollowRedirects(true);
            c.setRequestProperty("User-Agent", "LunarChinese/" + LunarZhMod.VERSION);
            if (c.getResponseCode() != 200) {
                return null;
            }
            InputStream in = c.getInputStream();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            try {
                byte[] buf = new byte[4096];
                int n;
                while ((n = in.read(buf)) > 0 && out.size() < 65536) {
                    out.write(buf, 0, n);
                }
            } finally {
                in.close();
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } finally {
            c.disconnect();
        }
    }

    private static String opt(JsonObject o, String key) {
        try {
            if (o.has(key) && !o.get(key).isJsonNull()) {
                return o.get(key).getAsString();
            }
        } catch (Throwable ignored) {
        }
        return "";
    }

    /** 版本比较：数字段逐段比较；同为核心版本时正式版高于 Beta，Beta 数字大者更高 */
    static int compare(String a, String b) {
        int[] ca = core(a);
        int[] cb = core(b);
        for (int i = 0; i < 3; i++) {
            if (ca[i] != cb[i]) {
                return ca[i] > cb[i] ? 1 : -1;
            }
        }
        int ba = beta(a);
        int bb = beta(b);
        if (ba < 0 && bb < 0) {
            return 0;
        }
        if (ba < 0) {
            return 1;
        }
        if (bb < 0) {
            return -1;
        }
        return ba == bb ? 0 : (ba > bb ? 1 : -1);
    }

    private static int[] core(String v) {
        int[] r = new int[3];
        int i = 0;
        int idx = 0;
        while (i < v.length() && idx < 3) {
            char ch = v.charAt(i);
            if (ch < '0' || ch > '9') {
                break;
            }
            int n = 0;
            while (i < v.length() && v.charAt(i) >= '0' && v.charAt(i) <= '9') {
                n = n * 10 + (v.charAt(i) - '0');
                i++;
            }
            r[idx++] = n;
            if (i < v.length() && v.charAt(i) == '.') {
                i++;
            } else {
                break;
            }
        }
        return r;
    }

    /** 返回 Beta 序号，-1 表示正式版 */
    private static int beta(String v) {
        String s = v.toLowerCase(java.util.Locale.ROOT);
        int i = s.indexOf("beta");
        if (i < 0) {
            return -1;
        }
        int j = i + 4;
        while (j < s.length() && Character.isDigit(s.charAt(j))) {
            j++;
        }
        if (j == i + 4) {
            return 0;
        }
        try {
            return Integer.parseInt(s.substring(i + 4, j));
        } catch (Throwable t) {
            return 0;
        }
    }
}
