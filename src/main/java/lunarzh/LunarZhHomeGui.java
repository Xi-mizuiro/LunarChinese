package lunarzh;

import java.io.IOException;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import org.lwjgl.opengl.GL11;

/**
 * 新版 LunarChinese 主界面：Lunar 风格自绘（深色底、圆角描边按钮、顶部强调色）。
 * 原 Minecraft 风格的 LunarZhConfigGui 保留为兼容界面，可从「兼容界面」按钮或 Shift+F7 进入。
 */
public class LunarZhHomeGui extends GuiScreen {

    /** Lunar 品牌强调色 */
    private static final int ACCENT = 0x4FC3F7;
    private static final int ACCENT2 = 0x7C4DFF;

    private final GuiScreen parent;

    private final int[][] linkRects = new int[3][4];
    private final int[] setRect = new int[4];
    private final int[] compatRect = new int[4];

    private int titleY;
    private int dividerY;
    private int footY;
    private int mouseX;
    private int mouseY;

    public LunarZhHomeGui(GuiScreen parent) {
        this.parent = parent;
    }

    @Override
    public void func_73866_w_() {
        int w = field_146294_l;
        int h = field_146295_m;
        int cx = w / 2;

        int blockW = Math.min(372, w - 36);
        int btnW = (blockW - 20) / 3;
        if (btnW < 78) {
            btnW = 78;
        }
        int gap = 10;
        int totalW = btnW * 3 + gap * 2;
        int left = cx - totalW / 2;

        int cy = h / 2;
        titleY = cy - 76;
        dividerY = titleY + 52;

        int linkY = dividerY + 14;
        for (int i = 0; i < 3; i++) {
            linkRects[i][0] = left + i * (btnW + gap);
            linkRects[i][1] = linkY;
            linkRects[i][2] = btnW;
            linkRects[i][3] = 24;
        }

        int opW = Math.min(96, (blockW - 12) / 2);
        int opTotal = opW * 2 + 12;
        int opLeft = cx - opTotal / 2;
        int opY = linkY + 38;
        setRect[0] = opLeft;
        setRect[1] = opY;
        setRect[2] = opW;
        setRect[3] = 22;
        compatRect[0] = opLeft + opW + 12;
        compatRect[1] = opY;
        compatRect[2] = opW;
        compatRect[3] = 22;

        footY = h - 12;
    }

    @Override
    public void func_73863_a(int mx, int my, float partialTicks) {
        mouseX = mx;
        mouseY = my;
        int w = field_146294_l;
        int h = field_146295_m;
        int cx = w / 2;
        FontRenderer fr = Minecraft.func_71410_x().field_71466_p;

        // 底色
        Gui.func_73734_a(0, 0, w, h, 0xF00A0A0F);
        // 顶部强调色微光，三层递减模拟发光
        Gui.func_73734_a(0, 0, w, 1, 0xB04FC3F7);
        Gui.func_73734_a(0, 1, w, 2, 0x504FC3F7);
        Gui.func_73734_a(0, 2, w, 3, 0x204FC3F7);

        float phase = (System.nanoTime() % 7000000000L) / 7000000000f;

        // 标题：模组名 + 版本，彩虹流动
        String title = "LunarChinese";
        int titleW = fr.func_78256_a(title);
        float scale = Math.min(2.2f, (w - 60) / (float) Math.max(1, titleW));
        if (scale < 1.2f) {
            scale = 1.2f;
        }
        drawRainbowScaled(fr, title, cx, titleY, scale, phase);
        drawCentered(fr, "简体中文汉化 · v" + LunarZhMod.VERSION, cx, titleY + 26, 0xFFE0E0E0);

        // 渐变分隔线
        gradientLine(cx - 130, cx + 130, dividerY, ACCENT, ACCENT2);

        // 链接按钮
        linkButton(fr, "GitHub 仓库", linkRects[0], false);
        linkButton(fr, "作者 " + LunarZhMeta.AUTHOR1, linkRects[1], false);
        linkButton(fr, "作者 " + LunarZhMeta.AUTHOR2, linkRects[2], false);

        // 操作按钮
        actionButton(fr, "设置", setRect, true);
        actionButton(fr, "兼容界面", compatRect, false);

        // 底部信息
        String sizeText = LunarZhMeta.sizeText();
        String foot = (sizeText.isEmpty() ? "" : sizeText + "  ·  ") + "SHA-256 " + LunarZhMeta.shortHash();
        drawCentered(fr, foot, cx, footY - 10, 0xFF6E6E78);
        drawCentered(fr, "按 Shift+F7 直接进入兼容界面", cx, footY, 0xFF4A4A54);
    }

    // ---------- 绘制辅助 ----------

    private void linkButton(FontRenderer fr, String label, int[] r, boolean accent) {
        boolean hover = inRect(mouseX, mouseY, r);
        if (hover) {
            roundedRect(r[0] - 2, r[1] - 2, r[2] + 4, r[3] + 4, 6, 0x384FC3F7);
        }
        roundedRect(r[0] - 1, r[1] - 1, r[2] + 2, r[3] + 2, 5, hover ? 0xC04FC3F7 : 0x38FFFFFF);
        roundedRect(r[0], r[1], r[2], r[3], 4, hover ? 0xE01A2430 : 0xC0141A22);
        int color = hover ? 0xFFFFFFFF : 0xFFD6D6DC;
        fr.func_78276_b(label, r[0] + (r[2] - fr.func_78256_a(label)) / 2,
                r[1] + (r[3] - 8) / 2, color);
    }

    private void actionButton(FontRenderer fr, String label, int[] r, boolean primary) {
        boolean hover = inRect(mouseX, mouseY, r);
        int fill = primary
                ? (hover ? 0xF04FC3F7 : 0xC04FC3F7)
                : (hover ? 0xE0222836 : 0xC0181E28);
        int border = hover ? 0xE0FFFFFF : (primary ? 0x804FC3F7 : 0x38FFFFFF);
        roundedRect(r[0] - 1, r[1] - 1, r[2] + 2, r[3] + 2, 5, border);
        roundedRect(r[0], r[1], r[2], r[3], 4, fill);
        int color = primary ? (hover ? 0xFF06121A : 0xFF06121A) : (hover ? 0xFFFFFFFF : 0xFFD6D6DC);
        fr.func_78276_b(label, r[0] + (r[2] - fr.func_78256_a(label)) / 2,
                r[1] + (r[3] - 8) / 2, color);
    }

    /** 逐字符 HSB 色轮，相位随 nanoTime 整体平移，形成流动彩虹 */
    private static void drawRainbowScaled(FontRenderer fr, String s, int cx, int y, float scale, float phase) {
        int w = fr.func_78256_a(s);
        GL11.glPushMatrix();
        GL11.glTranslatef(cx - (w * scale) / 2f, (float) y, 0f);
        GL11.glScalef(scale, scale, 1f);
        int x = 0;
        for (int i = 0; i < s.length(); i++) {
            String ch = s.substring(i, i + 1);
            int rgb = hsv((i * 0.038f + phase) % 1.0f, 0.68f, 1.0f);
            fr.func_78276_b(ch, x, 0, rgb);
            x += fr.func_78256_a(ch);
        }
        GL11.glPopMatrix();
    }

    private static void drawCentered(FontRenderer fr, String s, int cx, int y, int color) {
        fr.func_78276_b(s, cx - fr.func_78256_a(s) / 2, y, color);
    }

    /** 8 段近似渐变，够平滑且只有 8 次 drawRect */
    private static void gradientLine(int x1, int x2, int y, int c1, int c2) {
        int segments = 8;
        int span = (x2 - x1) / segments;
        for (int i = 0; i < segments; i++) {
            float t = i / (float) (segments - 1);
            int c = lerpColor(c1, c2, t) | 0x70000000;
            Gui.func_73734_a(x1 + i * span, y, x1 + (i + 1) * span, y + 1, c);
        }
    }

    private static int lerpColor(int a, int b, float t) {
        int ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
        int br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
        int r = (int) (ar + (br - ar) * t);
        int g = (int) (ag + (bg - ag) * t);
        int bl = (int) (ab + (bb - ab) * t);
        return (r << 16) | (g << 8) | bl;
    }

    /** 圆角矩形：中间主体 + 逐行内缩模拟四角 */
    private static void roundedRect(int x, int y, int w, int h, int r, int color) {
        if (w <= 0 || h <= 0) {
            return;
        }
        if (r * 2 > h) {
            r = h / 2;
        }
        if (r * 2 > w) {
            r = w / 2;
        }
        Gui.func_73734_a(x, y + r, x + w, y + h - r, color);
        for (int i = 0; i < r; i++) {
            double dy = r - i - 0.5;
            double sq = Math.sqrt(Math.max(0.0, (double) r * r - dy * dy));
            int inset = (int) Math.round(r - sq);
            Gui.func_73734_a(x + inset, y + i, x + w - inset, y + i + 1, color);
            Gui.func_73734_a(x + inset, y + h - i - 1, x + w - inset, y + h - i, color);
        }
    }

    private static int hsv(float h, float s, float v) {
        int i = (int) (h * 6f);
        float f = h * 6f - i;
        float p = v * (1f - s);
        float q = v * (1f - f * s);
        float t = v * (1f - (1f - f) * s);
        float r, g, b;
        switch (i % 6) {
            case 0:  r = v; g = t; b = p; break;
            case 1:  r = q; g = v; b = p; break;
            case 2:  r = p; g = v; b = t; break;
            case 3:  r = p; g = q; b = v; break;
            case 4:  r = t; g = p; b = v; break;
            default: r = v; g = p; b = q; break;
        }
        return ((int) (r * 255) << 16) | ((int) (g * 255) << 8) | (int) (b * 255);
    }

    private static boolean inRect(int mx, int my, int[] r) {
        return mx >= r[0] && mx < r[0] + r[2] && my >= r[1] && my < r[1] + r[3];
    }

    // ---------- 交互 ----------

    @Override
    public void func_73864_a(int mx, int my, int button) throws IOException {
        if (button != 0) {
            return;
        }
        if (inRect(mx, my, linkRects[0])) {
            LunarZhMeta.openUrl(LunarZhMeta.URL_REPO);
            return;
        }
        if (inRect(mx, my, linkRects[1])) {
            LunarZhMeta.openUrl(LunarZhMeta.URL_AUTHOR1);
            return;
        }
        if (inRect(mx, my, linkRects[2])) {
            LunarZhMeta.openUrl(LunarZhMeta.URL_AUTHOR2);
            return;
        }
        if (inRect(mx, my, setRect)) {
            // 设置统一走 web 全屏设置页：置标志后关掉 MC 界面，由 pollWeb 在 CEF 侧打开
            LunarZhMod.log("home: request web settings");
            LunarZhMod.requestWebPanel = true;
            Minecraft.func_71410_x().func_147108_a(null);
            return;
        }
        if (inRect(mx, my, compatRect)) {
            LunarZhMod.log("home: open compat gui");
            Minecraft.func_71410_x().func_147108_a(new LunarZhConfigGui(parent));
        }
    }
}
