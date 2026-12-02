package lunarzh;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.File;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

/**
 * Lunar 界面中文的自定义字体渲染。
 *
 * Lunar 的 CFont 坐标是 GUI 像素，这里用 AWT 以 2 倍尺寸栅格化文字，
 * 再作为一张小纹理画到当前 GUI 矩阵上。默认模式不走这里，仍然用 Minecraft 字体。
 */
public final class LunarZhFont {

    public static final int MODE_DEFAULT = 0;
    public static final int MODE_SYSTEM = 1;
    public static final int MODE_FILE = 2;

    /** AWT 栅格尺寸，绘制时统一缩放到约 9px 字高 */
    private static final int AWT_SIZE = 18;
    private static final float SCALE = 0.5f;
    private static final float TOP_OFFSET = -1.25f;
    private static final int MAX_CACHE = 768;
    private static final int MAX_TEXTURE_WIDTH = 2048;

    private static volatile int mode = MODE_DEFAULT;
    private static volatile String value = "";
    private static volatile Font font;
    private static volatile String fontKey = "";
    private static volatile boolean dirty;
    private static volatile String status = "Minecraft 默认字体";
    private static volatile String error = "";

    private static final LinkedHashMap<String, Glyph> CACHE =
            new LinkedHashMap<String, Glyph>(64, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, Glyph> eldest) {
                    if (size() > MAX_CACHE) {
                        deleteTexture(eldest.getValue().texture);
                        return true;
                    }
                    return false;
                }
            };
    private static final Map<String, Font> FILE_FONTS = new HashMap<String, Font>();
    private static final Map<String, Float> WIDTH_CACHE = new HashMap<String, Float>();

    private static BufferedImage measureImage;
    private static Graphics2D measureGraphics;
    private static String[] systemFonts;
    private static final Map<String, Boolean> CJK_CACHE = new HashMap<String, Boolean>();
    /** 内置字体的释放目录，例如 config/lunarzh/fonts */
    private static File bundledDir;

    private LunarZhFont() {
    }

    /** 把模组内置的基础字体释放到配置目录，已存在时不覆盖，方便用户替换 */
    public static void ensureBundledFonts(File dir) {
        if (dir == null) {
            return;
        }
        bundledDir = dir;
        try {
            if (!dir.isDirectory() && !dir.mkdirs()) {
                return;
            }
            extract("/lunarzh/fonts/r.ttf", new File(dir, "LunarChinese-Regular.ttf"));
            extract("/lunarzh/fonts/b.ttf", new File(dir, "LunarChinese-Bold.ttf"));
            extract("/lunarzh/fonts/OFL.txt", new File(dir, "OFL.txt"));
        } catch (Throwable ignored) {
        }
    }

    /** 内置字体目录；未初始化时回退到当前目录下的 config/lunarzh/fonts */
    public static File fontsDir() {
        if (bundledDir != null) {
            return bundledDir;
        }
        return new File("config/lunarzh/fonts");
    }

    /** 内置常规字体文件 */
    public static File bundledRegular() {
        return new File(fontsDir(), "LunarChinese-Regular.ttf");
    }

    private static void extract(String resource, File out) throws Exception {
        if (out.isFile()) {
            return;
        }
        java.io.InputStream in = LunarZhFont.class.getResourceAsStream(resource);
        if (in == null) {
            return;
        }
        java.io.FileOutputStream os = new java.io.FileOutputStream(out);
        try {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                os.write(buf, 0, n);
            }
        } finally {
            try {
                in.close();
            } catch (Throwable ignored) {
            }
            os.close();
        }
    }

    public static void configure(int newMode, String newValue) {
        String v = newValue == null ? "" : newValue;
        if (newMode == mode && v.equals(value)) {
            return;
        }
        mode = newMode;
        value = v;
        font = null;
        fontKey = "";
        error = "";
        WIDTH_CACHE.clear();
        dirty = true;
        if (newMode == MODE_DEFAULT) {
            status = "Minecraft 默认字体";
            return;
        }
        try {
            if (newMode == MODE_SYSTEM) {
                font = new Font(v, Font.PLAIN, AWT_SIZE);
                fontKey = "sys:" + v;
                status = v;
            } else if (newMode == MODE_FILE) {
                File f = new File(v);
                if (!f.isFile()) {
                    error = "字体文件不存在";
                    status = "字体文件不存在";
                    return;
                }
                font = loadFileFont(f);
                if (font == null) {
                    error = "无法读取该字体文件";
                    status = "字体加载失败";
                    return;
                }
                fontKey = "file:" + f.getAbsolutePath();
                status = font.getFamily(Locale.ROOT) + " (" + f.getName() + ")";
            }
            if (font != null && !font.canDisplay('\u4e2d')) {
                error = "该字体缺少中文字形";
            }
        } catch (Throwable t) {
            font = null;
            fontKey = "";
            error = "字体加载失败: " + t.getMessage();
            status = "字体加载失败";
        }
    }

    private static Font loadFileFont(File f) {
        String key = f.getAbsolutePath();
        Font cached = FILE_FONTS.get(key);
        if (cached != null) {
            return cached;
        }
        try {
            Font loaded = Font.createFont(Font.TRUETYPE_FONT, f).deriveFont(Font.PLAIN, (float) AWT_SIZE);
            if (FILE_FONTS.size() > 4) {
                FILE_FONTS.clear();
            }
            FILE_FONTS.put(key, loaded);
            return loaded;
        } catch (Throwable t) {
            try {
                Font loaded = Font.createFont(Font.TYPE1_FONT, f).deriveFont(Font.PLAIN, (float) AWT_SIZE);
                FILE_FONTS.put(key, loaded);
                return loaded;
            } catch (Throwable ignored) {
                return null;
            }
        }
    }

    public static boolean active() {
        return mode != MODE_DEFAULT && font != null;
    }

    public static int mode() {
        return mode;
    }

    public static String value() {
        return value;
    }

    public static String status() {
        return status;
    }

    public static String error() {
        return error;
    }

    public static boolean canRender(String text) {
        if (!active() || text == null || text.isEmpty()) {
            return false;
        }
        FontMetrics fm = metrics();
        if (fm == null) {
            return false;
        }
        return fm.stringWidth(strip(text)) + 4 <= MAX_TEXTURE_WIDTH;
    }

    public static float width(String text) {
        if (!active() || text == null) {
            return 0f;
        }
        String s = strip(text);
        if (s.isEmpty()) {
            return 0f;
        }
        Float cached = WIDTH_CACHE.get(s);
        if (cached != null) {
            return cached.floatValue();
        }
        FontMetrics fm = metrics();
        if (fm == null) {
            return 0f;
        }
        float w = fm.stringWidth(s) * SCALE;
        if (WIDTH_CACHE.size() > 2048) {
            WIDTH_CACHE.clear();
        }
        WIDTH_CACHE.put(s, Float.valueOf(w));
        return w;
    }

    public static float draw(String text, double x, double y, int color, boolean shadow) {
        return drawScaled(text, x, y, color, shadow, 1.0f);
    }

    public static float drawScaled(String text, double x, double y, int color, boolean shadow, float scale) {
        if (!active() || text == null) {
            return 0f;
        }
        String s = strip(text);
        if (s.isEmpty()) {
            return 0f;
        }
        int alpha = (color >>> 24) & 0xFF;
        if (alpha == 0) {
            alpha = 0xFF;
        }
        if (alpha < 24) {
            return 0f;
        }
        // MC 1.8.9 的字体绘制只看 RGB，alpha 不参与混合；这里保持一致，避免 0x20FFFFFF 类颜色变淡
        alpha = 0xFF;
        int rgb = color & 0xFFFFFF;
        int mask = (GL11.GL_ENABLE_BIT | GL11.GL_TEXTURE_BIT | GL11.GL_COLOR_BUFFER_BIT
                | GL11.GL_CURRENT_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_LIGHTING_BIT
                | GL11.GL_POLYGON_BIT);
        Glyph glyph = null;
        GL11.glPushAttrib(mask);
        GL11.glPushMatrix();
        try {
            try {
                glyph = glyph(s);
            } catch (Throwable t) {
                return 0f;
            }
            if (glyph == null) {
                return 0f;
            }
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL11.GL_TEXTURE_ENV_MODE, GL11.GL_MODULATE);
            if (shadow) {
                int sr = ((rgb >> 16) & 0xFF) / 2;
                int sg = ((rgb >> 8) & 0xFF) / 2;
                int sb = (rgb & 0xFF) / 2;
                drawQuad(glyph, x + 1.0, y + TOP_OFFSET + 1.0, sr, sg, sb, alpha, scale);
            }
            drawQuad(glyph, x, y + TOP_OFFSET, (rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF, alpha, scale);
        } finally {
            GL11.glPopMatrix();
            GL11.glPopAttrib();
        }
        return glyph.width * scale;
    }

    private static void drawQuad(Glyph glyph, double x, double y, int r, int g, int b, int a, float scale) {
        float w = glyph.drawWidth * scale;
        float h = glyph.drawHeight * scale;
        GL11.glColor4f(r / 255f, g / 255f, b / 255f, a / 255f);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, glyph.texture);
        GL11.glBegin(GL11.GL_QUADS);
        // 图片第一行上传后对应 t=0，所以顶部用 0、底部用 1，避免文字上下翻转
        GL11.glTexCoord2f(0f, 0f);
        GL11.glVertex2f((float) x, (float) y);
        GL11.glTexCoord2f(0f, 1f);
        GL11.glVertex2f((float) x, (float) (y + h));
        GL11.glTexCoord2f(1f, 1f);
        GL11.glVertex2f((float) (x + w), (float) (y + h));
        GL11.glTexCoord2f(1f, 0f);
        GL11.glVertex2f((float) (x + w), (float) y);
        GL11.glEnd();
    }

    private static Glyph glyph(String text) {
        if (dirty) {
            dirty = false;
            for (Glyph g : CACHE.values()) {
                deleteTexture(g.texture);
            }
            CACHE.clear();
            WIDTH_CACHE.clear();
        }
        Glyph cached = CACHE.get(text);
        if (cached != null) {
            return cached;
        }
        Graphics2D g = graphics();
        if (g == null) {
            return null;
        }
        g.setFont(font);
        FontMetrics fm = g.getFontMetrics();
        int width = fm.stringWidth(text) + 4;
        int height = fm.getHeight() + 2;
        if (width <= 4 || height <= 2 || width > MAX_TEXTURE_WIDTH) {
            return null;
        }
        BufferedImage img = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D ig = img.createGraphics();
        try {
            ig.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            ig.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
            ig.setFont(font);
            ig.setColor(Color.WHITE);
            ig.drawString(text, 2, fm.getAscent() + 1);
        } finally {
            ig.dispose();
        }
        int[] pixels = ((DataBufferInt) img.getRaster().getDataBuffer()).getData();
        ByteBuffer buffer = BufferUtils.createByteBuffer(width * height * 4);
        for (int p : pixels) {
            buffer.put((byte) ((p >> 16) & 0xFF));
            buffer.put((byte) ((p >> 8) & 0xFF));
            buffer.put((byte) (p & 0xFF));
            buffer.put((byte) ((p >>> 24) & 0xFF));
        }
        buffer.flip();
        IntBuffer ids = BufferUtils.createIntBuffer(1);
        GL11.glGenTextures(ids);
        int texture = ids.get(0);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL11.GL_CLAMP);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL11.GL_CLAMP);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA, width, height, 0,
                GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, buffer);
        Glyph glyph = new Glyph();
        glyph.texture = texture;
        glyph.drawWidth = width * SCALE;
        glyph.drawHeight = height * SCALE;
        glyph.width = fm.stringWidth(text) * SCALE;
        CACHE.put(text, glyph);
        return glyph;
    }

    private static void deleteTexture(int texture) {
        if (texture <= 0) {
            return;
        }
        IntBuffer ids = BufferUtils.createIntBuffer(1);
        ids.put(0, texture);
        GL11.glDeleteTextures(ids);
    }

    private static FontMetrics metrics() {
        Graphics2D g = graphics();
        if (g == null || font == null) {
            return null;
        }
        g.setFont(font);
        return g.getFontMetrics();
    }

    private static Graphics2D graphics() {
        if (measureImage == null) {
            try {
                measureImage = new BufferedImage(8, 8, BufferedImage.TYPE_INT_ARGB);
                measureGraphics = measureImage.createGraphics();
            } catch (Throwable t) {
                return null;
            }
        }
        return measureGraphics;
    }

    /** 系统字体族，可显示中文的排在前面 */
    public static String[] systemFonts() {
        if (systemFonts != null) {
            return systemFonts;
        }
        List<String> names = new ArrayList<String>();
        try {
            String[] all = GraphicsEnvironment.getLocalGraphicsEnvironment()
                    .getAvailableFontFamilyNames(Locale.ROOT);
            for (String name : all) {
                if (name == null || name.isEmpty() || name.startsWith("@")) {
                    continue;
                }
                if (!names.contains(name)) {
                    names.add(name);
                }
            }
        } catch (Throwable ignored) {
        }
        final Map<String, Boolean> cjk = new HashMap<String, Boolean>();
        for (String name : names) {
            cjk.put(name, Boolean.valueOf(canDisplay(name)));
        }
        Collections.sort(names, new java.util.Comparator<String>() {
            @Override
            public int compare(String a, String b) {
                boolean ca = cjk.get(a).booleanValue();
                boolean cb = cjk.get(b).booleanValue();
                if (ca != cb) {
                    return ca ? -1 : 1;
                }
                return a.compareToIgnoreCase(b);
            }
        });
        systemFonts = names.toArray(new String[names.size()]);
        return systemFonts;
    }

    public static boolean canDisplay(String family) {
        Boolean cached = CJK_CACHE.get(family);
        if (cached != null) {
            return cached.booleanValue();
        }
        boolean ok = false;
        try {
            ok = new Font(family, Font.PLAIN, 12).canDisplay('\u4e2d');
        } catch (Throwable ignored) {
        }
        CJK_CACHE.put(family, Boolean.valueOf(ok));
        return ok;
    }

    public static boolean isFontFile(File f) {
        if (f == null || !f.isFile()) {
            return false;
        }
        String n = f.getName().toLowerCase(Locale.ROOT);
        return n.endsWith(".ttf") || n.endsWith(".otf") || n.endsWith(".ttc");
    }

    public static String strip(String text) {
        if (text == null || text.indexOf('\u00a7') < 0) {
            return text == null ? "" : text;
        }
        StringBuilder sb = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\u00a7' && i + 1 < text.length()) {
                i++;
                continue;
            }
            sb.append(c);
        }
        return sb.toString();
    }

    private static final class Glyph {
        int texture;
        float drawWidth;
        float drawHeight;
        float width;
    }
}
