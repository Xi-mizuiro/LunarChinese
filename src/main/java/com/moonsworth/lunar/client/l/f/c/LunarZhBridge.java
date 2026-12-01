package com.moonsworth.lunar.client.l.f.c;

import java.io.FileWriter;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 由 agent 定义进目标类所在加载器：
 * 含中文的文本交给模组的 MC 字体；纯英文在注入处直接走 Lunar 原方法，保留原版字体。
 *
 * 垂直居中：Lunar 按自己的字号（CFont 的 ewo 字段）排版，模组统一用 MC 9px 从同一个 y 顶部往下画，
 * 字号越大文字越靠上。绘制前把 y 往下补 (ewo - 9) * YK，让 MC 字形的视觉中心贴近 Lunar 的行框中心。
 */
public final class LunarZhBridge {

    public static volatile Method DRAW;
    public static volatile Method WIDTH;

    private static final AtomicInteger COUNT = new AtomicInteger();
    private static final String LOG = System.getProperty("user.home") + "/.lunarclient/lunarzh-agent.log";
    /** 调试日志默认关闭，由模组配置或 -Dlunarzh.debug=1 控制 */
    private static volatile boolean DEBUG = Boolean.getBoolean("lunarzh.debug");
    /** 总开关：关闭后所有文本恢复 Lunar 原文 */
    private static volatile boolean ENABLED = true;
    /** 纯英文是否保留 Lunar 原版字体；关闭后所有文本走 Minecraft 字体 */
    private static volatile boolean KEEP_ENGLISH = true;
    /** 是否翻译回放/暂停菜单等原生英文标签 */
    private static volatile boolean LABELS_ON = true;
    /** 是否翻译 HUD 短标签：No target / Sprinting */
    private static volatile boolean HUD_LABELS = true;

    /** 注入代码在每次绘制前传入的 CFont 实例（Genesis 加载器），只用来读字号 */
    private static volatile Object FONT;
    private static volatile Field SIZE_FIELD;
    private static volatile boolean SIZE_RESOLVED;
    private static volatile float LAST_SIZE = -1f;
    /** 补偿系数，可用 -Dlunarzh.yk=... 调；0.5 表示把行框多出来的高度上下平分 */
    private static volatile double YK = readYk();
    private static volatile boolean SIZE_LOGGED;
    private static final java.util.Set<String> LABELS = java.util.Collections.newSetFromMap(new java.util.concurrent.ConcurrentHashMap<String, Boolean>());
    /** 只对个别按钮标签补 y（单位与绘制坐标一致），不参与其它文本 */
    private static final java.util.Map<String, Double> NUDGE = new java.util.HashMap<String, Double>();

    /**
     * 原生界面固定英文标签 → 中文。Lunar 原生 UI 的语言枚举只有 12 种、没有中文，
     * 运行时日志固定回落 en_US，所以带"_lang"的资源改不动这些字，只能在绘制层替换。
     * 仅收敛到 Replay 两个界面用到的词，避免误伤聊天/服务器名/文件名。
     */
    private static final java.util.Map<String, String> TR_EXACT = new java.util.HashMap<String, String>();
    private static final java.util.Map<String, String> TR_EXACT_NOSPACE = new java.util.HashMap<String, String>();
    /** "标签: 值" 结构的左侧标签 */
    private static final java.util.Map<String, String> TR_LABEL = new java.util.HashMap<String, String>();
    /** 下拉选项的值 */
    private static final java.util.Map<String, String> TR_VALUE = new java.util.HashMap<String, String>();
    /** HUD 短标签，单独受开关控制 */
    private static final java.util.Map<String, String> TR_HUD = new java.util.HashMap<String, String>();
    private static final java.util.Set<String> TR_LOGGED = java.util.Collections.newSetFromMap(new java.util.concurrent.ConcurrentHashMap<String, Boolean>());

    static {
        NUDGE.put("模组", 3.0);
        // MODS 页左下角三个按钮：Lunar 用 size=2 的小字号排版，中文字形比英文高，
        // 从同一顶部往下画会贴到底边；统一上移 2 个单位让视觉居中。
        NUDGE.put("编辑界面布局", -1.5);
        NUDGE.put("配置分享", -1.5);
        NUDGE.put("保存为新配置", -1.5);
        loadNudgeFile();

        // 标题
        putExact("REPLAY VIEWER", "回放查看");
        putExact("REPLAY MOD SETTINGS", "回放模组设置");
        putExact("SETTINGS", "设置");
        // 暂停菜单里与「选项…」并列的独立按钮，保留 Lunar 品牌名
        putExact("LUNAR OPTIONS...", "Lunar 选项...");
        putExact("LUNAR OPTIONS", "Lunar 选项");
        putExact("LUNAR OPTIONS…", "Lunar 选项…");
        // 暂停菜单的多人游戏入口（Lunar 写死在 GuiButton 里的英文）
        putExact("MULTIPLAYER", "多人游戏");
        putExact("SHOW BLOOD PARTICLES", "显示血液粒子");
        putExact("NONE", "无");
        // Replay 相关按钮（ReplayMod 的 MC 按钮和 Lunar 原生按钮都会命中）
        putExact("REPLAY VIEWER", "回放查看");
        putExact("REPLAY MOD", "游戏回放");
        putExact("REPLAY SETTINGS", "回放设置");
        putExact("START RECORDING", "开始录制");
        putExact("STOP RECORDING", "停止录制");
        putExact("PAUSE RECORDING", "暂停录制");
        putExact("RESUME RECORDING", "继续录制");
        putExact("EXIT REPLAY", "退出回放");
        putExact("OPEN REPLAY FOLDER", "打开回放文件夹");
        putExact("OPEN REPLAY FOLDER...", "打开回放文件夹...");
        putExact("REPLAYS", "回放列表");
        putExact("REPLAY", "回放");
        putExact("RECORD", "录制");
        putExact("RECORDING", "录制中");
        putExact("OPEN REPLAY", "打开回放");
        putExact("VIEW REPLAY", "查看回放");
        // Replay Viewer 按钮
        putExact("LOAD", "加载");
        putExact("RENAME", "重命名");
        putExact("DELETE", "删除");
        putExact("EDIT", "编辑");
        putExact("CANCEL", "取消");
        // 设置项里的独立词/下拉值（兜底：控件把标签和值拆开画时也能命中）
        putExact("CAMERA", "镜头");
        putExact("CLASSIC", "经典");
        putExact("GAMMA", "伽马值");
        putExact("NIGHT VISION", "夜视");
        putExact("BOTH", "同时");
        putExact("INTERPOLATOR", "插值器");

        // 设置项标签（"LABEL: 值"）
        TR_LABEL.put("ENABLE NOTIFICATIONS", "启用通知");
        TR_LABEL.put("RECORD SERVER", "录制服务器");
        TR_LABEL.put("RECORD SINGLEPLAYER", "录制单人游戏");
        TR_LABEL.put("RECORDING INDICATOR", "录制指示器");
        TR_LABEL.put("AUTOMATIC RECORDING", "自动录制");
        TR_LABEL.put("RENAME DIALOG", "重命名对话框");
        TR_LABEL.put("SHOW CHAT", "显示聊天");
        TR_LABEL.put("SHOW PATH PREVIEW", "显示路径预览");
        TR_LABEL.put("CAMERA", "镜头");
        TR_LABEL.put("DEFAULT INTERPOLATOR", "默认插值器");
        TR_LABEL.put("FULL BRIGHTNESS", "高亮度");

        // 下拉值（长短两种写法都收，防止控件自行换行）
        TR_VALUE.put("CLASSIC", "经典");
        TR_VALUE.put("GAMMA", "伽马值");
        TR_VALUE.put("NIGHT VISION", "夜视");
        TR_VALUE.put("BOTH", "同时");
        TR_VALUE.put("CATMULL ROM SPLINE INTERPOLATOR", "Catmull Rom 样条插值器");
        TR_VALUE.put("CATMULL ROM SPLINE", "Catmull Rom 样条");
        TR_VALUE.put("CUBIC SPLINE INTERPOLATOR", "三次样条插值器");
        TR_VALUE.put("CUBIC SPLINE", "三次样条");
        TR_VALUE.put("LINEAR INTERPOLATOR", "线性插值器");
        TR_VALUE.put("VANILLA-ISH", "原版风格");
        TR_VALUE.put("INTERPOLATOR", "插值器");

        // HUD 短标签
        TR_HUD.put("NO TARGET", "无目标");
        TR_HUD.put("NO TARGETS", "无目标");
        TR_HUD.put("SPRINTING", "疾跑");
        TR_HUD.put("SNEAKING", "潜行");
        TR_HUD.put("FLYING", "飞行");
    }

    private static void putExact(String en, String zh) {
        TR_EXACT.put(en, zh);
        TR_EXACT_NOSPACE.put(en.replace(" ", ""), zh);
    }

    /** 由模组通过 agent 绑定的方法调用，运行时更新设置 */
    public static void setConfig(boolean enabled, boolean keepEnglish, boolean labels,
                                 boolean hudLabels, boolean debug, double yk) {
        ENABLED = enabled;
        KEEP_ENGLISH = keepEnglish;
        LABELS_ON = labels;
        HUD_LABELS = hudLabels;
        DEBUG = debug;
        YK = yk;
        log("config: enabled=" + enabled + " keepEnglish=" + keepEnglish + " labels=" + labels
                + " hud=" + hudLabels + " debug=" + debug + " yk=" + yk);
    }

    /** 标题类文字会被 Lunar 按字距插空格（R E P L A Y ...），所以再做一次去空格匹配 */
    public static String translate(String text) {
        if (!ENABLED) return text;
        if (text == null || text.length() == 0) return text;
        String upper = text.toUpperCase(java.util.Locale.ROOT);
        if (HUD_LABELS) {
            String hud = TR_HUD.get(upper);
            if (hud != null) return hud;
        }
        if (!LABELS_ON) return text;
        String out = TR_EXACT.get(upper);
        if (out == null) out = TR_EXACT_NOSPACE.get(upper.replace(" ", ""));
        if (out == null) {
            int i = text.indexOf(": ");
            if (i > 0) {
                String label = TR_LABEL.get(text.substring(0, i).toUpperCase(java.util.Locale.ROOT));
                if (label != null) {
                    String value = text.substring(i + 2);
                    String v = TR_VALUE.get(value.toUpperCase(java.util.Locale.ROOT));
                    out = label + "：" + (v != null ? v : value);
                }
            }
        }
        if (out == null) return text;
        if (TR_LOGGED.size() < 300 && TR_LOGGED.add(text + "|" + out)) {
            log("tr: [" + text + "] -> [" + out + "]");
        }
        return out;
    }

    /** 供设置界面的「参考」分类展示：英文原文、写死的中文、类别 */
    public static String[] reference() {
        java.util.TreeSet<String> out = new java.util.TreeSet<String>();
        for (java.util.Map.Entry<String, String> e : TR_EXACT.entrySet()) {
            out.add(e.getKey() + "\t" + e.getValue() + "\t原生标签");
        }
        for (java.util.Map.Entry<String, String> e : TR_LABEL.entrySet()) {
            out.add(e.getKey() + "\t" + e.getValue() + "\t设置项");
        }
        for (java.util.Map.Entry<String, String> e : TR_VALUE.entrySet()) {
            out.add(e.getKey() + "\t" + e.getValue() + "\t下拉值");
        }
        for (java.util.Map.Entry<String, String> e : TR_HUD.entrySet()) {
            out.add(e.getKey() + "\t" + e.getValue() + "\tHUD");
        }
        return out.toArray(new String[0]);
    }

    /** 外部微调表：~/.lunarclient/lunarzh-nudge.txt，每行「标签=数值」，无需重新打包 */
    private static void loadNudgeFile() {
        String p = System.getProperty("user.home") + "/.lunarclient/lunarzh-nudge.txt";
        java.io.File f = new java.io.File(p);
        if (!f.isFile()) return;
        try {
            java.io.BufferedReader r = new java.io.BufferedReader(
                    new java.io.InputStreamReader(new java.io.FileInputStream(f), "UTF-8"));
            try {
                String line;
                while ((line = r.readLine()) != null) {
                    line = line.trim();
                    if (line.isEmpty() || line.startsWith("#")) continue;
                    int eq = line.indexOf('=');
                    if (eq <= 0) continue;
                    String k = line.substring(0, eq).replaceAll("\\s+", "");
                    try {
                        NUDGE.put(k, Double.parseDouble(line.substring(eq + 1).trim()));
                    } catch (Throwable ignored) {
                    }
                }
            } finally {
                r.close();
            }
        } catch (Throwable ignored) {
        }
    }

    private LunarZhBridge() {
    }

    private static double readYk() {
        try {
            return Double.parseDouble(System.getProperty("lunarzh.yk", "0.0"));
        } catch (Throwable t) {
            return 0.5;
        }
    }

    /** 注入点：b.a(d,String,DDIZ)F 方法头 ALOAD 0 -> 这里 */
    public static void setFont(Object font) {
        if (font == null) return;
        FONT = font;
        LAST_SIZE = readSize(font);
    }

    private static Method HEIGHT;

    private static float readSize(Object font) {
        try {
            if (!SIZE_RESOLVED) {
                SIZE_RESOLVED = true;
                HEIGHT = findHeightMethod(font.getClass());
                if (HEIGHT == null) SIZE_FIELD = findSizeField(font.getClass());
            }
            if (HEIGHT != null) {
                Object r = HEIGHT.invoke(font);
                return r instanceof Number ? ((Number) r).floatValue() : -1f;
            }
            Field f = SIZE_FIELD;
            if (f == null) return -1f;
            return f.getFloat(font);
        } catch (Throwable t) {
            return -1f;
        }
    }

    /** 优先用 getHeight()（公有的行高接口，不随混淆字段名变化） */
    private static Method findHeightMethod(Class<?> c) {
        Class<?> k = c;
        while (k != null && k != Object.class) {
            try {
                for (Method m : k.getMethods()) {
                    if ("getHeight".equals(m.getName()) && m.getParameterTypes().length == 0
                            && m.getReturnType() == int.class) {
                        m.setAccessible(true);
                        return m;
                    }
                }
            } catch (Throwable ignored) {
            }
            k = k.getSuperclass();
        }
        return null;
    }

    /** 退化路径：按已知混淆名找 float 字号字段（v2.23.23 是 ewo，v2.23.24 是 ewu） */
    private static Field findSizeField(Class<?> c) {
        String[] names = {"ewo", "ewu"};
        Class<?> k = c;
        while (k != null && k != Object.class) {
            for (String name : names) {
                try {
                    Field f = k.getDeclaredField(name);
                    if (f.getType() == float.class) {
                        f.setAccessible(true);
                        return f;
                    }
                } catch (Throwable ignored) {
                }
            }
            k = k.getSuperclass();
        }
        return null;
    }

    public static boolean hasCjk(String text) {
        if (!ENABLED) return false;
        if (text == null || text.length() == 0) return false;
        if (!KEEP_ENGLISH) return true;
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) >= 0x100) return true;
        }
        return false;
    }

    public static float tryDraw(String text, double x, double y, int color, boolean shadow) {
        Method m = DRAW;
        int n = COUNT.incrementAndGet();
        float size = LAST_SIZE;
        double oy = (size > 4f && size < 80f) ? (size - 9.0) * YK : 0.0;
        // 暂停菜单那个大「模组」按钮：Lunar 自己把字号行压在按钮偏上处，
        // 中文用 9px 字形顶对齐画出来同样偏上（实测差 11～12 物理像素 ≈ 3 个绘制单位）。
        // 只对这个按钮的标签补一点 y，其它文本一律不动。
        // 暂停菜单「模组」仍只在大字号生效，避免误伤侧边栏同名的 size=4 小标签；
        // MODS 页左下三个按钮是 size=2，单独放行。
        if (text != null) {
            String flat = text.replaceAll("\\s+", "");
            Double dy = NUDGE.get(flat);
            boolean modsButton = "编辑界面布局".equals(flat) || "配置分享".equals(flat) || "保存为新配置".equals(flat);
            if (dy != null && (size >= 8f || modsButton)) oy += dy;
        }
        if (!SIZE_LOGGED) {
            SIZE_LOGGED = true;
            log("font size probe: size=" + size + " yk=" + YK + " oy=" + oy);
        }
        // 只在启动初期和极低频采样时写日志，避免面板常驻时日志暴涨；
        // 短标签（模组/设置/路径点/已启用…）单独按位置去重记录一次，方便核对字号
        if (n <= 60 || n % 20000 == 0) {
            log("#" + n + " draw=" + (m != null) + " size=" + size + " text=" + text + " x=" + (int) x + " y=" + (int) y
                    + " oy=" + String.format(java.util.Locale.ROOT, "%.2f", oy)
                    + " color=" + Integer.toHexString(color) + " shadow=" + shadow);
        } else if (!shadow && text != null && text.length() <= 4 && hasCjk(text)) {
            String key = size + "|" + (int) x + "|" + (int) y;
            if (!LABELS.contains(key)) {
                LABELS.add(key);
                log("label size=" + size + " y=" + (int) y + " oy=" + String.format(java.util.Locale.ROOT, "%.2f", oy) + " text=" + text);
            }
        }
        if (m == null) return 0f;
        String out = translate(text);
        try {
            Object r = m.invoke(null, out, x, y + oy, color, shadow);
            return r instanceof Number ? ((Number) r).floatValue() : 0f;
        } catch (Throwable t) {
            return 0f;
        }
    }

    public static float width(String text) {
        Method m = WIDTH;
        String out = translate(text);
        if (m == null) return out == null ? 0f : out.length() * 6f;
        try {
            Object r = m.invoke(null, out);
            return r instanceof Number ? ((Number) r).floatValue() : 0f;
        } catch (Throwable t) {
            return text == null ? 0f : text.length() * 6f;
        }
    }

    private static void log(String msg) {
        if (!DEBUG) return;
        try {
            java.io.OutputStreamWriter w = new java.io.OutputStreamWriter(
                    new java.io.FileOutputStream(LOG, true), "UTF-8");
            try {
                w.write(new SimpleDateFormat("HH:mm:ss.SSS").format(new Date())
                        + " [Bridge] " + msg + System.lineSeparator());
            } finally {
                w.close();
            }
        } catch (Throwable ignored) {
        }
    }
}




