package lunarzh;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * 更新检查：优先请求 GitHub Releases API，失败后回退仓库根目录的 update.json 镜像。
 * 支持正式版与 Beta 两个渠道，不阻塞客户端线程，也不上传任何数据。
 */
public final class LunarZhUpdate {

    private static final String RELEASES = "https://github.com/Xi-mizuiro/LunarChinese/releases";
    private static final String API = "https://api.github.com/repos/Xi-mizuiro/LunarChinese/releases?per_page=20";
    /** API 不可用时使用镜像清单，jsDelivr 可能缓存旧内容 */
    private static final String[] SOURCES = {
            "https://fastly.jsdelivr.net/gh/Xi-mizuiro/LunarChinese@main/update.json",
            "https://gcore.jsdelivr.net/gh/Xi-mizuiro/LunarChinese@main/update.json",
            "https://testingcf.jsdelivr.net/gh/Xi-mizuiro/LunarChinese@main/update.json",
            "https://raw.githubusercontent.com/Xi-mizuiro/LunarChinese/main/update.json"
    };

    public static volatile boolean checking;
    public static volatile boolean checked;
    /** 最新测试版本（含 Beta/Alpha）及其发布页 */
    public static volatile String latest = "";
    public static volatile String url = "";
    /** 最新正式版及其发布页 */
    public static volatile String stable = "";
    public static volatile String stableUrl = "";
    public static volatile String notes = "";
    public static volatile String error = "";
    public static volatile long checkedAt;
    private static volatile long lastStartAt;
    private static final long MIN_INTERVAL_MS = 5000L;
    /** 比当前版本新的发布列表，按版本从高到低排列 */
    public static volatile java.util.List<Release> releases = new java.util.ArrayList<Release>();

    private LunarZhUpdate() {
    }

    /** 单个可更新版本 */
    public static final class Release {
        public final String version;
        public final String url;
        public final boolean prerelease;

        public Release(String version, String url, boolean prerelease) {
            this.version = version;
            this.url = url;
            this.prerelease = prerelease;
        }
    }

    /** 当前勾选渠道对应的最新远端版本 */
    public static String targetVersion() {
        Release r = firstAvailable();
        return r != null ? r.version : "";
    }

    public static String targetUrl() {
        Release r = firstAvailable();
        return r != null && validUrl(r.url) ? r.url : RELEASES;
    }

    /** 当前渠道存在比当前版本更新的版本时为 true */
    public static boolean hasUpdate() {
        return firstAvailable() != null;
    }

    public static int availableCount() {
        int n = 0;
        for (Release r : releases) {
            if (visible(r)) {
                n++;
            }
        }
        return n;
    }

    /** 当前渠道下所有可用新版本，供选择列表使用 */
    public static java.util.List<Release> available() {
        java.util.List<Release> out = new java.util.ArrayList<Release>();
        for (Release r : releases) {
            if (visible(r)) {
                out.add(r);
            }
        }
        return out;
    }

    private static Release firstAvailable() {
        for (Release r : releases) {
            if (visible(r)) {
                return r;
            }
        }
        return null;
    }

    /** 未勾选 Beta 时只显示正式版 */
    private static boolean visible(Release r) {
        return LunarZhConfig.updateBeta || (!r.prerelease && isStable(r.version));
    }

    public static void checkAsync() {
        if (checking) {
            return;
        }
        long now = System.currentTimeMillis();
        // 5 秒内重复请求直接忽略，避免连续点击刷接口
        if (now - lastStartAt < MIN_INTERVAL_MS) {
            return;
        }
        lastStartAt = now;
        checking = true;
        checked = false;
        error = "";
        latest = "";
        url = "";
        stable = "";
        stableUrl = "";
        notes = "";
        releases = new java.util.ArrayList<Release>();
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
        String lastErr = "";
        boolean ok = false;
        try {
            ok = checkApi();
        } catch (Throwable e) {
            lastErr = e.getClass().getSimpleName();
        }
        if (!ok) {
            ok = checkManifest(lastErr);
        }
        checked = true;
        checkedAt = System.currentTimeMillis();
        checking = false;
        LunarZhMod.log("update check: current=" + LunarZhMod.VERSION + " beta=" + latest
                + " stable=" + stable + " error=" + error);
    }

    /** GitHub Releases API 实时返回，避免镜像缓存旧清单 */
    private static boolean checkApi() throws Exception {
        String text = fetch(API);
        if (text == null || text.length() == 0) {
            return false;
        }
        JsonArray arr = new JsonParser().parse(text).getAsJsonArray();
        String newest = "";
        String newestUrl = "";
        String stableV = "";
        String stableU = "";
        java.util.List<Release> found = new java.util.ArrayList<Release>();
        for (JsonElement el : arr) {
            JsonObject o = el.getAsJsonObject();
            if (optBool(o, "draft")) {
                continue;
            }
            String tag = opt(o, "tag_name");
            if (!tag.startsWith("v")) {
                continue;
            }
            String ver = tag.substring(1);
            String html = opt(o, "html_url");
            boolean pre = optBool(o, "prerelease") || !isStable(ver);
            if (newest.length() == 0) {
                newest = ver;
                newestUrl = html;
            }
            if (!pre && stableV.length() == 0) {
                stableV = ver;
                stableU = html;
            }
            if (compare(ver, LunarZhMod.VERSION) > 0) {
                found.add(new Release(ver, validUrl(html) ? html : "", pre));
            }
        }
        if (newest.length() == 0) {
            return false;
        }
        latest = newest;
        url = validUrl(newestUrl) ? newestUrl : "";
        stable = stableV;
        stableUrl = validUrl(stableU) ? stableU : "";
        sortReleases(found);
        releases = found;
        return true;
    }

    private static boolean checkManifest(String lastErr) {
        String text = null;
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
            return false;
        }
        try {
            JsonObject o = new JsonParser().parse(text).getAsJsonObject();
            latest = opt(o, "beta");
            if (latest.length() == 0) {
                latest = opt(o, "version");
            }
            url = validUrl(opt(o, "betaUrl")) ? opt(o, "betaUrl") : "";
            if (url.length() == 0) {
                url = validUrl(opt(o, "url")) ? opt(o, "url") : "";
            }
            stable = opt(o, "stable");
            stableUrl = validUrl(opt(o, "stableUrl")) ? opt(o, "stableUrl") : "";
            notes = opt(o, "notes");
            if (latest.length() == 0 && stable.length() == 0) {
                error = "清单缺少版本号";
                return false;
            }
            java.util.List<Release> found = new java.util.ArrayList<Release>();
            if (latest.length() > 0 && compare(latest, LunarZhMod.VERSION) > 0) {
                found.add(new Release(latest, validUrl(url) ? url : "", !isStable(latest)));
            }
            if (stable.length() > 0 && !stable.equals(latest)
                    && compare(stable, LunarZhMod.VERSION) > 0) {
                found.add(new Release(stable, validUrl(stableUrl) ? stableUrl : "", false));
            }
            sortReleases(found);
            releases = found;
            return true;
        } catch (Throwable e) {
            error = "清单解析失败";
            return false;
        }
    }

    private static void sortReleases(java.util.List<Release> list) {
        java.util.Collections.sort(list, new java.util.Comparator<Release>() {
            @Override
            public int compare(Release a, Release b) {
                return LunarZhUpdate.compare(b.version, a.version);
            }
        });
    }

    /** 只接受本仓库的发布页，避免镜像内容被篡改后跳到别处 */
    private static boolean validUrl(String u) {
        return u != null && u.startsWith("https://github.com/Xi-mizuiro/LunarChinese/releases/");
    }

    /** 不含 Beta/Alpha/RC 等测试标识的版本视为正式版 */
    private static boolean isStable(String v) {
        if (v == null || v.length() == 0) {
            return false;
        }
        String s = v.toLowerCase(java.util.Locale.ROOT);
        return !s.contains("alpha") && !s.contains("beta") && !s.contains("rc");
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
                while ((n = in.read(buf)) > 0 && out.size() < 1048576) {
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

    private static boolean optBool(JsonObject o, String key) {
        try {
            return o.has(key) && !o.get(key).isJsonNull() && o.get(key).getAsBoolean();
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** 版本比较：数字段逐段比较；同核心版本时 正式版 > RC > Beta > Alpha，同类序号大者更高 */
    static int compare(String a, String b) {
        int[] ca = core(a);
        int[] cb = core(b);
        for (int i = 0; i < 3; i++) {
            if (ca[i] != cb[i]) {
                return ca[i] > cb[i] ? 1 : -1;
            }
        }
        int ra = rank(a);
        int rb = rank(b);
        if (ra != rb) {
            return ra > rb ? 1 : -1;
        }
        int sa = sub(a);
        int sb = sub(b);
        return sa == sb ? 0 : (sa > sb ? 1 : -1);
    }

    /** 3 正式版，2 RC，1 Beta，0 Alpha */
    private static int rank(String v) {
        String s = v.toLowerCase(java.util.Locale.ROOT);
        if (s.contains("alpha")) {
            return 0;
        }
        if (s.contains("beta")) {
            return 1;
        }
        if (s.contains("rc")) {
            return 2;
        }
        return 3;
    }

    /** 取 Alpha/Beta/RC 后面的序号，没有编号时按 0 处理 */
    private static int sub(String v) {
        String s = v.toLowerCase(java.util.Locale.ROOT);
        String[] tags = {"alpha", "beta", "rc"};
        for (String tag : tags) {
            int i = s.indexOf(tag);
            if (i < 0) {
                continue;
            }
            int j = i + tag.length();
            while (j < s.length() && Character.isDigit(s.charAt(j))) {
                j++;
            }
            if (j == i + tag.length()) {
                return 0;
            }
            try {
                return Integer.parseInt(s.substring(i + tag.length(), j));
            } catch (Throwable t) {
                return 0;
            }
        }
        return 0;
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
}
