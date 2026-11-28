package lunarzh;

import com.moonsworth.lunar.client.l.f.c.b;
import com.moonsworth.lunar.client.l.f.c.d;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

/**
 * 替换 Lunar 的 CFont：CFont 只按 char 码索引 256 个字形，中文（>U+00FF）必然空白。
 * 这里保留原字体的全部 ASCII 状态（直接把旧实例的字段搬过来），
 * 只在字符串里出现非 Latin-1 字符时，改用 Minecraft 自带字体（有 CJK 字形）绘制。
 */
public class CjkFont extends b {

    private static Object mc;
    private static Object fr;
    private static Method mWidth;
    private static Method mDraw;
    private static Method mDrawShadow;
    private static boolean mcTried;
    private static int cjkDraws;

    public CjkFont(Object original) throws Exception {
        super((com.moonsworth.lunar.c.C.B) get(original, "eqp"), ((Float) get(original, "eqr")).floatValue());
        copyState(original, this);
        Object idx = get(this, "eqx");
        if (idx instanceof Integer && ((Integer) idx).intValue() < 0) {
            try {
                bBj();
            } catch (Throwable ignored) {
            }
        }
    }

    // ---------- 状态拷贝 ----------

    private static Object get(Object o, String name) throws Exception {
        for (Class<?> c = o.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                return f.get(o);
            } catch (NoSuchFieldException ignored) {
            }
        }
        return null;
    }

    private static void copyState(Object from, Object to) {
        String[] names = {"equ", "eqO", "eqP", "eqQ", "eqv", "eqx", "eqy", "antiAlias", "eqw",
                "rendered", "remaining", "index", "eqJ", "eqL", "eqN", "colorCode"};
        for (String name : names) {
            try {
                Field src = field(from, name);
                Field dst = field(to, name);
                if (src == null || dst == null) continue;
                src.setAccessible(true);
                dst.setAccessible(true);
                dst.set(to, src.get(from));
            } catch (Throwable ignored) {
            }
        }
    }

    private static Field field(Object o, String name) {
        for (Class<?> c = o.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            try {
                return c.getDeclaredField(name);
            } catch (NoSuchFieldException ignored) {
            }
        }
        return null;
    }

    // ---------- MC 字体 ----------

    private static void initMc() {
        if (mcTried) return;
        mcTried = true;
        try {
            Class<?> mcClass = Class.forName("net.minecraft.client.Minecraft");
            mc = mcClass.getMethod("getMinecraft").invoke(null);
            fr = mcClass.getField("fontRendererObj").get(mc);
            Class<?> frClass = fr.getClass();
            mWidth = frClass.getMethod("getStringWidth", String.class);
            mDraw = frClass.getMethod("drawString", String.class, int.class, int.class, int.class);
            mDrawShadow = frClass.getMethod("drawStringWithShadow", String.class, int.class, int.class, int.class);
        } catch (Throwable t) {
            fr = null;
        }
    }

    private static int mcWidth(String s) {
        initMc();
        if (fr == null || s.isEmpty()) return 0;
        try {
            return ((Integer) mWidth.invoke(fr, s)).intValue();
        } catch (Throwable t) {
            return 0;
        }
    }

    private static int mcCharWidth(char c) {
        return mcWidth(String.valueOf(c));
    }

    private static void mcDraw(String s, int x, int y, int rgb, boolean shadow) {
        initMc();
        if (fr == null) return;
        try {
            if (shadow) mDrawShadow.invoke(fr, s, Integer.valueOf(x), Integer.valueOf(y), Integer.valueOf(rgb));
            else mDraw.invoke(fr, s, Integer.valueOf(x), Integer.valueOf(y), Integer.valueOf(rgb));
        } catch (Throwable ignored) {
        }
    }

    // ---------- 字符判断 ----------

    private static boolean hasCjk(String s) {
        if (s == null) return false;
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) >= 0x100) return true;
        }
        return false;
    }

    /** 去掉 §x 颜色/格式码 */
    private static String strip(String s) {
        if (s.indexOf('\u00a7') < 0) return s;
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\u00a7' && i + 1 < s.length()) {
                i++;
                continue;
            }
            sb.append(c);
        }
        return sb.toString();
    }

    // ---------- 覆盖绘制 ----------

    @Override
    public float a(d renderer, String string, double x, double y, int color, boolean shadow) {
        if (string == null) return 0f;
        if (!hasCjk(string)) {
            return super.a(renderer, string, x, y, color, shadow);
        }
        initMc();
        if (fr == null) {
            return super.a(renderer, string, x, y, color, shadow);
        }
        String clean = strip(string);
        int rgb = color == 0x20FFFFFF ? 0xFFFFFF : color;
        if ((rgb & 0xFC000000) == 0) rgb |= 0xFF000000;
        if (shadow) rgb = (rgb & 0xFCFCFC) >> 2 | rgb & 0xFF000000;
        mcDraw(clean, (int) Math.round(x), (int) Math.round(y), rgb & 0xFFFFFF, shadow);
        if (cjkDraws++ < 3) {
            System.out.println("[LunarZh] cjk draw: " + clean + " @ " + (int) x + "," + (int) y);
        }
        return (float) (x + mcWidth(clean));
    }

    @Override
    public float nP(String string) {
        if (string == null) return 0f;
        float w = super.nP(strip(string));
        if (hasCjk(string)) {
            for (int i = 0; i < string.length(); i++) {
                char c = string.charAt(i);
                if (c >= 0x100) w += mcCharWidth(c);
            }
        }
        return w;
    }
}
