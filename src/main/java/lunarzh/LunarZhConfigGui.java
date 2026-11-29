package lunarzh;

import java.io.IOException;
import java.util.Locale;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;

/** LunarChinese 设置界面：暂停菜单、原版选项、快捷键或 Forge 模组列表均可打开 */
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
    private int ykIndex = 2;
    private int keyIndex = 0;
    private boolean compact;
    private int titleY;

    public LunarZhConfigGui(GuiScreen parent) {
        this.parent = parent;
    }

    @Override
    public void func_73866_w_() {
        field_146292_n.clear();
        ykIndex = nearestYk(LunarZhConfig.yk);
        keyIndex = nearestKey(LunarZhConfig.openKey);
        int cx = field_146294_l / 2;
        int height = field_146295_m;
        compact = height < 350;
        int btnW = compact ? 150 : 220;
        int rowH = 21;
        int rows = compact ? 6 : 12;
        int startY = compact ? height / 2 - 96 : height / 2 - 138;
        titleY = startY - 24;
        int x0 = compact ? cx - btnW - 4 : cx - btnW / 2;
        int x1 = compact ? cx + 4 : x0;
        int[] xs = new int[12];
        int[] ys = new int[12];
        for (int i = 0; i < 12; i++) {
            int col = compact ? (i < rows ? 0 : 1) : 0;
            int row = compact && i >= rows ? i - rows : i;
            xs[i] = col == 0 ? x0 : x1;
            ys[i] = startY + row * rowH;
        }
        bEnabled = new GuiButton(1, xs[0], ys[0], btnW, 20, "");
        bWeb = new GuiButton(2, xs[1], ys[1], btnW, 20, "");
        bPromo = new GuiButton(3, xs[2], ys[2], btnW, 20, "");
        bHud = new GuiButton(4, xs[3], ys[3], btnW, 20, "");
        bLabels = new GuiButton(5, xs[4], ys[4], btnW, 20, "");
        bKeep = new GuiButton(6, xs[5], ys[5], btnW, 20, "");
        bYk = new GuiButton(7, xs[6], ys[6], btnW, 20, "");
        bOpenKey = new GuiButton(8, xs[7], ys[7], btnW, 20, "");
        bDebug = new GuiButton(9, xs[8], ys[8], btnW, 20, "");
        bText = new GuiButton(10, xs[9], ys[9], btnW, 20, "");
        bFont = new GuiButton(11, xs[10], ys[10], btnW, 20, "");
        bLang = new GuiButton(12, xs[11], ys[11], btnW, 20, "");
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
        int bottom = compact ? startY + rows * rowH + 6 : startY + 12 * rowH + 4;
        field_146292_n.add(new GuiButton(20, cx - 104, bottom, 100, 20, "恢复默认"));
        field_146292_n.add(new GuiButton(21, cx + 4, bottom, 100, 20, "完成"));
        refresh();
    }

    private void refresh() {
        bEnabled.field_146126_j = label("启用翻译", LunarZhConfig.enabled);
        bWeb.field_146126_j = label(compact ? "网页 UI" : "网页 UI 汉化", LunarZhConfig.webI18n);
        bPromo.field_146126_j = label(compact ? "活动横幅" : "活动横幅汉化", LunarZhConfig.promo);
        bHud.field_146126_j = label("HUD 短标签", LunarZhConfig.hudLabels);
        bLabels.field_146126_j = label(compact ? "原生标签" : "原生英文标签", LunarZhConfig.labels);
        bKeep.field_146126_j = label(compact ? "英文原字体" : "纯英文保留原字体", LunarZhConfig.keepEnglish);
        bYk.field_146126_j = "垂直偏移: " + String.format(Locale.ROOT, "%.1f", YK_VALUES[ykIndex]);
        bOpenKey.field_146126_j = "设置快捷键: " + KEY_NAMES[keyIndex];
        bDebug.field_146126_j = label("调试日志", LunarZhConfig.debug);
        bText.field_146126_j = "自定义文本...";
        String fontName = LunarZhFont.active() ? LunarZhFont.status() : "Minecraft";
        if (fontName.length() > 24) {
            fontName = fontName.substring(0, 21) + "...";
        }
        bFont.field_146126_j = "字体: " + fontName;
        bLang.field_146126_j = "语言文件...";
    }

    private static String label(String name, boolean on) {
        return name + ": " + (on ? "开" : "关");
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
            default:
                return;
        }
        LunarZhConfig.save();
        refresh();
    }

    @Override
    public void func_73863_a(int mouseX, int mouseY, float partialTicks) {
        func_146276_q_();
        func_73732_a(field_146297_k.field_71466_p, "LunarChinese 设置",
                field_146294_l / 2, titleY, 0xFFFFFF);
        func_73732_a(field_146297_k.field_71466_p, "配置自动保存在 config/lunarzh.cfg",
                field_146294_l / 2, titleY + 11, 0xA0A0A0);
        super.func_73863_a(mouseX, mouseY, partialTicks);
        String hint = LunarZhConfig.enabled
                ? "网页相关选项重新打开页面后生效，其余即时生效"
                : "翻译已关闭：按快捷键或此界面重新启用";
        func_73732_a(field_146297_k.field_71466_p, hint,
                field_146294_l / 2, field_146295_m - 16, LunarZhConfig.enabled ? 0xA0A0A0 : 0xFFB060);
    }
}
