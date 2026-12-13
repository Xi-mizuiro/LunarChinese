package lunarzh;

import java.io.IOException;
import java.util.Locale;

import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;

/** LunarChinese 设置界面：左右分栏留出呼吸空间，底部只显示版本与作者 */
public class LunarZhConfigGui extends GuiScreen {

    private static final float[] YK_VALUES = {-1.0f, -0.5f, 0.0f, 0.5f, 1.0f, 1.5f, 2.0f};
    private static final int[] KEY_VALUES = {65, 66, 67, 68, 157, 0};
    private static final String[] KEY_NAMES = {"F7", "F8", "F9", "F10", "右 Ctrl", "关闭"};

    private final GuiScreen parent;
    private GuiButton bEnabled;
    private GuiButton bWeb;
    private GuiButton bPromo;
    private GuiButton bHud;
    private GuiButton bLabels;
    private GuiButton bKeep;
    private GuiButton bYk;
    private GuiButton bOpenKey;
    private GuiButton bDebug;
    private GuiButton bText;
    private GuiButton bFont;
    private GuiButton bLang;
    private GuiButton bWebBeta;
    private GuiButton bCheck;
    private int betaCbX;
    private int betaCbY;
    private int betaCbW;
    private int introCbX;
    private int introCbY;
    private int introCbW;
    private static final int CB_SIZE = 11;
    /** 左右两栏之间的间距 */
    private static final int COL_GAP = 16;
    /** 按钮行之间额外留出的空隙 */
    private static final int ROW_GAP = 4;
    /** 底部一排按钮之间的间距 */
    private static final int BTN_GAP = 8;
    private boolean webBetaAvailable;
    private int ykIndex = 2;
    private int keyIndex = 0;
    private int btnW;
    private int startY;
    private int step;
    private boolean twoColumns;
    private int leftX;
    private int rightX;

    public LunarZhConfigGui(GuiScreen parent) {
        this.parent = parent;
    }

    @Override
    public void func_73866_w_() {
        field_146292_n.clear();
        ykIndex = nearestYk(LunarZhConfig.yk);
        keyIndex = nearestKey(LunarZhConfig.openKey);
        int width = field_146294_l;
        int height = field_146295_m;
        int cx = width / 2;
        webBetaAvailable = parent != null
                && parent.getClass().getName().startsWith("com.moonsworth.lunar.legacy.wrapper");
        twoColumns = width >= 300;
        int rows = twoColumns ? 6 : 12;
        step = twoColumns ? (height < 300 ? 21 : 22) : 17;
        int btnH = step - ROW_GAP;
        btnW = twoColumns ? Math.min(170, (width - 40) / 2) : Math.min(220, width - 24);
        startY = Math.max(58, height / 2 - (rows * step) / 2);
        leftX = twoColumns ? cx - btnW - COL_GAP / 2 : cx - btnW / 2;
        rightX = cx + COL_GAP / 2;
        int[] xs = new int[12];
        int[] ys = new int[12];
        for (int i = 0; i < 12; i++) {
            int col = twoColumns ? (i < 6 ? 0 : 1) : 0;
            int row = twoColumns ? i % 6 : i;
            xs[i] = col == 0 ? leftX : rightX;
            ys[i] = startY + row * step;
        }
        bEnabled = new GuiButton(1, xs[0], ys[0], btnW, btnH, "");
        bWeb = new GuiButton(2, xs[1], ys[1], btnW, btnH, "");
        bPromo = new GuiButton(3, xs[2], ys[2], btnW, btnH, "");
        bHud = new GuiButton(4, xs[3], ys[3], btnW, btnH, "");
        bLabels = new GuiButton(5, xs[4], ys[4], btnW, btnH, "");
        bKeep = new GuiButton(6, xs[5], ys[5], btnW, btnH, "");
        bYk = new GuiButton(7, xs[6], ys[6], btnW, btnH, "");
        bOpenKey = new GuiButton(8, xs[7], ys[7], btnW, btnH, "");
        bDebug = new GuiButton(9, xs[8], ys[8], btnW, btnH, "");
        bText = new GuiButton(10, xs[9], ys[9], btnW, btnH, "");
        bFont = new GuiButton(11, xs[10], ys[10], btnW, btnH, "");
        bLang = new GuiButton(12, xs[11], ys[11], btnW, btnH, "");
        field_146292_n.add(bEnabled);
        field_146292_n.add(bWeb);
        field_146292_n.add(bPromo);
        field_146292_n.add(bHud);
        field_146292_n.add(bLabels);
        field_146292_n.add(bKeep);
        field_146292_n.add(bYk);
        field_146292_n.add(bOpenKey);
        field_146292_n.add(bDebug);
        field_146292_n.add(bText);
        field_146292_n.add(bFont);
        field_146292_n.add(bLang);
        int cbRowY = startY + rows * step + 8;
        int bottom = cbRowY + 16;
        FontRenderer fr = field_146297_k.field_71466_p;
        betaCbW = CB_SIZE + 5 + fr.func_78256_a("包含 Beta 版本");
        introCbW = CB_SIZE + 5 + fr.func_78256_a("启动动画");
        int cbTotal = betaCbW + 18 + introCbW;
        int cbLeft = cx - cbTotal / 2;
        betaCbX = cbLeft;
        betaCbY = cbRowY;
        introCbX = cbLeft + betaCbW + 18;
        introCbY = cbRowY;
        int buttonCount = webBetaAvailable ? 4 : 3;
        int bw = Math.min(92, (width - 24) / buttonCount - BTN_GAP);
        int total = bw * buttonCount + (buttonCount - 1) * BTN_GAP;
        int bx = cx - total / 2;
        field_146292_n.add(new GuiButton(20, bx, bottom, bw, 20, "恢复默认"));
        int nextX = bx + bw + BTN_GAP;
        if (webBetaAvailable) {
            bWebBeta = new GuiButton(22, nextX, bottom, bw, 20, "网页设置 Beta");
            // Lunar 的按钮渲染会跳过 disabled 按钮，这里保持可用，点击后由 requestWebPanel 打开网页
            bWebBeta.field_146125_m = true;
            field_146292_n.add(bWebBeta);
            nextX += bw + BTN_GAP;
        } else {
            // 从 Config 或兼容界面进入时网页层不可用，不显示无效入口
            bWebBeta = null;
        }
        bCheck = new GuiButton(23, nextX, bottom, bw, 20, "检查更新");
        field_146292_n.add(bCheck);
        field_146292_n.add(new GuiButton(21, nextX + bw + BTN_GAP, bottom, bw, 20, "完成"));
        refresh();
    }

    private void refresh() {
        bEnabled.field_146126_j = label("启用翻译", LunarZhConfig.enabled);
        bWeb.field_146126_j = label("网页 UI 汉化", LunarZhConfig.webI18n);
        bPromo.field_146126_j = label("活动横幅汉化", LunarZhConfig.promo);
        bHud.field_146126_j = label("HUD 短标签", LunarZhConfig.hudLabels);
        bLabels.field_146126_j = label("原生英文标签", LunarZhConfig.labels);
        bKeep.field_146126_j = label("纯英文原字体", LunarZhConfig.keepEnglish);
        bYk.field_146126_j = "垂直偏移: " + String.format(Locale.ROOT, "%.1f", YK_VALUES[ykIndex]);
        bOpenKey.field_146126_j = "快捷键: " + KEY_NAMES[keyIndex];
        bDebug.field_146126_j = label("调试日志", LunarZhConfig.debug);
        bText.field_146126_j = "自定义文本...";
        String fontName = LunarZhFont.active() ? LunarZhFont.status() : "Minecraft";
        bFont.field_146126_j = fitButton("字体: ", fontName);
        bLang.field_146126_j = "语言文件...";
        if (bWebBeta != null) {
            bWebBeta.field_146126_j = "网页设置 Beta";
            bWebBeta.field_146125_m = true;
        }
        if (bCheck != null) {
            bCheck.field_146126_j = checkLabel();
        }
    }

    /** 检查更新按钮文字随异步状态变化 */
    private static String checkLabel() {
        if (LunarZhUpdate.checking) {
            return "检查中...";
        }
        if (LunarZhUpdate.hasUpdate()) {
            return "发现新版本";
        }
        if (LunarZhUpdate.checked
                && System.currentTimeMillis() - LunarZhUpdate.checkedAt < 5000L) {
            return "已是最新";
        }
        return "检查更新";
    }

    private static String label(String name, boolean on) {
        return name + ": " + (on ? "开" : "关");
    }

    /** 按钮文字超宽时截断字体名，避免撑出按钮 */
    private String fitButton(String prefix, String text) {
        FontRenderer fr = field_146297_k.field_71466_p;
        int max = btnW - 8;
        if (fr.func_78256_a(prefix + text) <= max) {
            return prefix + text;
        }
        while (text.length() > 3 && fr.func_78256_a(prefix + text + "...") > max) {
            text = text.substring(0, text.length() - 1);
        }
        return prefix + text + "...";
    }

    private static int nearestYk(float v) {
        int best = 0;
        float diff = Math.abs(YK_VALUES[0] - v);
        for (int i = 1; i < YK_VALUES.length; i++) {
            float d = Math.abs(YK_VALUES[i] - v);
            if (d < diff) {
                diff = d;
                best = i;
            }
        }
        return best;
    }

    private static int nearestKey(int key) {
        for (int i = 0; i < KEY_VALUES.length; i++) {
            if (KEY_VALUES[i] == key) {
                return i;
            }
        }
        return 0;
    }

    @Override
    protected void func_146284_a(GuiButton button) throws IOException {
        switch (button.field_146127_k) {
            case 1:
                LunarZhConfig.enabled = !LunarZhConfig.enabled;
                break;
            case 2:
                LunarZhConfig.webI18n = !LunarZhConfig.webI18n;
                break;
            case 3:
                LunarZhConfig.promo = !LunarZhConfig.promo;
                break;
            case 4:
                LunarZhConfig.hudLabels = !LunarZhConfig.hudLabels;
                break;
            case 5:
                LunarZhConfig.labels = !LunarZhConfig.labels;
                break;
            case 6:
                LunarZhConfig.keepEnglish = !LunarZhConfig.keepEnglish;
                break;
            case 7:
                ykIndex = (ykIndex + 1) % YK_VALUES.length;
                LunarZhConfig.yk = YK_VALUES[ykIndex];
                break;
            case 8:
                keyIndex = (keyIndex + 1) % KEY_VALUES.length;
                LunarZhConfig.openKey = KEY_VALUES[keyIndex];
                break;
            case 9:
                LunarZhConfig.debug = !LunarZhConfig.debug;
                break;
            case 10:
                field_146297_k.func_147108_a(new LunarZhTextGui(this));
                return;
            case 11:
                field_146297_k.func_147108_a(new LunarZhFontGui(this));
                return;
            case 12:
                field_146297_k.func_147108_a(new LunarZhLangFileGui(this));
                return;
            case 20:
                LunarZhConfig.reset();
                ykIndex = nearestYk(LunarZhConfig.yk);
                keyIndex = nearestKey(LunarZhConfig.openKey);
                break;
            case 21:
                field_146297_k.func_147108_a(parent);
                return;
            case 22:
                if (webBetaAvailable) {
                    LunarZhMod.log("config: request web beta panel");
                    LunarZhMod.requestWebPanel = true;
                    // 先关掉原版设置界面，否则网页层会被 MC 界面挡在后面
                    field_146297_k.func_147108_a(null);
                } else {
                    LunarZhMod.log("config: web beta only available in main menu");
                }
                return;
            case 23:
                if (LunarZhUpdate.hasUpdate()) {
                    field_146297_k.func_147108_a(new LunarZhUpdateGui(this));
                } else {
                    LunarZhUpdate.checkAsync();
                }
                refresh();
                return;
            default:
                return;
        }
        LunarZhConfig.save();
        refresh();
    }

    @Override
    public void func_73863_a(int mouseX, int mouseY, float partialTicks) {
        func_146276_q_();
        FontRenderer fr = field_146297_k.field_71466_p;
        int cx = field_146294_l / 2;
        func_73732_a(fr, "LunarChinese 设置", cx, 12, 0xFFFFFF);
        func_73732_a(fr, "配置自动保存在 config/lunarzh.cfg", cx, 24, 0xA0A0A0);
        String hint = LunarZhConfig.enabled
                ? "网页相关选项重新打开页面后生效，其余即时生效"
                : "翻译已关闭：按快捷键或此界面重新启用";
        func_73732_a(fr, hint, cx, 36, LunarZhConfig.enabled ? 0xA0A0A0 : 0xFFB060);
        if (webBetaAvailable) {
            func_73732_a(fr, "Beta 网页设置不稳定，仅主菜单可用",
                    cx, 48, 0xE0B060);
        }
        if (bCheck != null) {
            bCheck.field_146126_j = checkLabel();
        }
        if (twoColumns) {
            Gui.func_73734_a(cx, startY - 12, cx + 1, startY + 6 * step - 4, 0x30FFFFFF);
            fr.func_78276_b("翻译开关", leftX + 2, startY - 11, 0x909090);
            fr.func_78276_b("选项与工具", rightX + 2, startY - 11, 0x909090);
        }
        super.func_73863_a(mouseX, mouseY, partialTicks);
        drawCheck(fr, "包含 Beta 版本", betaCbX, betaCbY, LunarZhConfig.updateBeta, mouseX, mouseY);
        drawCheck(fr, "启动动画", introCbX, introCbY, LunarZhConfig.intro, mouseX, mouseY);
        drawCornerInfo(fr);
    }

    @Override
    public void func_73864_a(int mouseX, int mouseY, int mouseButton) throws IOException {
        if (mouseButton == 0 && inCheck(mouseX, mouseY, betaCbX, betaCbY, betaCbW)) {
            LunarZhConfig.updateBeta = !LunarZhConfig.updateBeta;
            LunarZhConfig.save();
            refresh();
            return;
        }
        if (mouseButton == 0 && inCheck(mouseX, mouseY, introCbX, introCbY, introCbW)) {
            LunarZhConfig.intro = !LunarZhConfig.intro;
            LunarZhConfig.save();
            refresh();
            return;
        }
        super.func_73864_a(mouseX, mouseY, mouseButton);
    }

    private static boolean inCheck(int mx, int my, int x, int y, int w) {
        return mx >= x && mx < x + w && my >= y && my < y + CB_SIZE;
    }

    /** 底部信息：只保留版本与作者 */
    private void drawCornerInfo(FontRenderer fr) {
        int cx = field_146294_l / 2;
        if (field_146294_l >= 360 && field_146295_m >= 320) {
            drawRainbowCenter(fr, "LunarChinese " + LunarZhMod.VERSION, cx, field_146295_m - 26);
            drawCenter(fr, "作者 " + LunarZhMeta.AUTHORS, cx, field_146295_m - 14, 0x808080);
        } else {
            drawCenter(fr, "v" + LunarZhMod.VERSION + " · " + LunarZhMeta.AUTHORS,
                    cx, field_146295_m - 11, 0x808080);
        }
    }

    /** 复选框：方框 + 文字，整行可点 */
    private static void drawCheck(FontRenderer fr, String text, int x, int y,
            boolean on, int mouseX, int mouseY) {
        int w = CB_SIZE + 5 + fr.func_78256_a(text);
        boolean hover = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + CB_SIZE;
        Gui.func_73734_a(x, y, x + CB_SIZE, y + CB_SIZE, hover ? 0xFFFFFFFF : 0xFFA0A0A0);
        Gui.func_73734_a(x + 1, y + 1, x + CB_SIZE - 1, y + CB_SIZE - 1, 0xFF101010);
        if (on) {
            Gui.func_73734_a(x + 2, y + 2, x + CB_SIZE - 2, y + CB_SIZE - 2, 0xFF4FC3F7);
        }
        fr.func_78276_b(text, x + CB_SIZE + 5, y + 2, hover ? 0xFFFFFF : 0xE0E0E0);
    }

    /**
     * 作者行彩虹流动：逐字符取 HSB 色轮，相位由 nanoTime 驱动整体平移。
     * 每帧相位连续变化，60fps 下位移远小于 1px，观感平滑无跳变。
     */
    private static void drawRainbowCenter(FontRenderer fr, String text, int cx, int y) {
        int x = cx - fr.func_78256_a(text) / 2;
        float phase = (System.nanoTime() % 8000000000L) / 8000000000f;
        for (int k = 0; k < text.length(); k++) {
            String ch = text.substring(k, k + 1);
            fr.func_78276_b(ch, x, y, hsv((k * 0.052f + phase) % 1.0f, 0.70f, 1.0f));
            x += fr.func_78256_a(ch);
        }
    }

    /** HSV -> 0xRRGGBB，手写避免引入 java.awt */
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

    private static void drawCenter(FontRenderer fr, String text, int cx, int y, int color) {
        fr.func_78276_b(text, cx - fr.func_78256_a(text) / 2, y, color);
    }
}
