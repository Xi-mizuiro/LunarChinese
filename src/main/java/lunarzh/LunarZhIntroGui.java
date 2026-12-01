package lunarzh;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import org.lwjgl.opengl.GL11;

/**
 * 启动汉化动画。
 * 做成独立 GuiScreen 而不是往主菜单上叠画：Lunar 用 mixin 改写了主菜单的渲染路径，
 * Forge 注入在 GuiScreen.drawScreen 里的 DrawScreenEvent 不会触发，叠画方案拿不到绘制时机。
 * 作为独立界面时走的是 MC 标准 GUI 渲染流程，投影矩阵与 GL 状态都由 MC 准备好。
 *
 * 收尾条件：翻译真正注入完成（LunarZhMod.translationReady）后淡出，
 * 最少停留 MIN_MS 保证动效完整，最多 MAX_MS 超时兜底。
 */
public class LunarZhIntroGui extends GuiScreen {

    private static final long MIN_MS = 1200L;
    private static final long MAX_MS = 8000L;
    private static final long FADE_MS = 320L;

    private final GuiScreen parent;
    private final long start = System.currentTimeMillis();
    private long fadeStart = -1L;

    public LunarZhIntroGui(GuiScreen parent) {
        this.parent = parent;
    }

    /** 每 tick 由 LunarZhMod 调用，决定何时进入淡出 */
    public void update() {
        if (fadeStart > 0L) {
            return;
        }
        long el = System.currentTimeMillis() - start;
        if (el >= MAX_MS) {
            fadeStart = System.currentTimeMillis();
            LunarZhMod.log("intro: timeout after " + el + "ms");
        } else if (el >= MIN_MS && LunarZhMod.translationReady) {
            fadeStart = System.currentTimeMillis();
            LunarZhMod.log("intro: ready after " + el + "ms");
        }
    }

    public boolean expired() {
        return fadeStart > 0L && System.currentTimeMillis() - fadeStart >= FADE_MS;
    }

    public GuiScreen parent() {
        return parent;
    }

    @Override
    public void func_73863_a(int mouseX, int mouseY, float partialTicks) {
        int w = field_146294_l;
        int h = field_146295_m;
        if (w <= 0 || h <= 0) {
            return;
        }
        long now = System.currentTimeMillis();
        long el = now - start;

        // 淡出进度
        float out = 0f;
        if (fadeStart > 0L) {
            out = Math.min(1f, (now - fadeStart) / (float) FADE_MS);
        }
        // 开场 400ms 淡入
        float in = Math.min(1f, el / 400f);
        float visible = (1f - out) * in;

        Gui.func_73734_a(0, 0, w, h, ((int) (visible * 255)) << 24);

        // 文字晚 120ms 淡入
        float ta = (1f - out) * Math.min(1f, Math.max(0f, (el - 120f) / 300f));
        int a = ((int) (ta * 255)) << 24;

        FontRenderer fr = Minecraft.func_71410_x().field_71466_p;
        int cx = w / 2;
        int cy = h / 2;

        drawRainbowTitle(fr, "LunarChinese", cx, cy - 46, 2.4f, a);
        drawCenteredText(fr, "简体中文汉化 · v" + LunarZhMod.VERSION, cx, cy - 8, a | 0xE8E8F0);

        String status = LunarZhMod.translationReady ? "翻译已就绪" : "正在注入语言表";
        drawCenteredText(fr, status, cx, cy + 8, a | 0x8A8A96);

        // 进度条：就绪前缓慢涨到 85%，就绪后直接满
        int barW = Math.min(220, w - 80);
        int bx = cx - barW / 2;
        int by = cy + 40;
        Gui.func_73734_a(bx, by, bx + barW, by + 2, 0x28FFFFFF);
        float prog = LunarZhMod.translationReady ? 1f : Math.min(0.85f, el / (float) MAX_MS);
        int fill = (int) (barW * prog);
        if (fill > 0) {
            Gui.func_73734_a(bx, by, bx + fill, by + 2, a | 0x4FC3F7);
        }
    }

    private static void drawCenteredText(FontRenderer fr, String s, int cx, int y, int color) {
        fr.func_78276_b(s, cx - fr.func_78256_a(s) / 2, y, color);
    }

    /** 逐字符色轮 + GL 缩放 */
    private static void drawRainbowTitle(FontRenderer fr, String s, int cx, int y, float scale, int alphaBits) {
        int w = fr.func_78256_a(s);
        float phase = (System.nanoTime() % 6000000000L) / 6000000000f;
        GL11.glPushMatrix();
        try {
            GL11.glTranslatef(cx - (w * scale) / 2f, (float) y, 0f);
            GL11.glScalef(scale, scale, 1f);
            int x = 0;
            for (int i = 0; i < s.length(); i++) {
                String ch = s.substring(i, i + 1);
                int rgb = hsvColor((i * 0.04f + phase) % 1.0f, 0.66f, 1.0f);
                fr.func_78276_b(ch, x, 0, alphaBits | rgb);
                x += fr.func_78256_a(ch);
            }
        } finally {
            GL11.glPopMatrix();
            GL11.glColor4f(1f, 1f, 1f, 1f);
        }
    }

    private static int hsvColor(float h, float s, float v) {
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
}
