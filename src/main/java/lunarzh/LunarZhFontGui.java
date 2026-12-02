package lunarzh;

import java.io.File;
import java.io.IOException;

import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;

/** 字体选择入口：默认 Minecraft、系统字体列表、自定义字体文件 */
public class LunarZhFontGui extends GuiScreen {

    private final GuiScreen parent;

    public LunarZhFontGui(GuiScreen parent) {
        this.parent = parent;
    }

    @Override
    public void func_73866_w_() {
        field_146292_n.clear();
        int cx = field_146294_l / 2;
        int y = field_146295_m / 2 - 90;
        field_146292_n.add(new GuiButton(1, cx - 120, y, 240, 20, "默认 Minecraft 字体"));
        field_146292_n.add(new GuiButton(2, cx - 120, y + 26, 240, 20, "使用内置字体"));
        field_146292_n.add(new GuiButton(3, cx - 120, y + 52, 240, 20, "从系统字体选择（可选）"));
        field_146292_n.add(new GuiButton(4, cx - 120, y + 78, 240, 20, "从字体文件选择"));
        field_146292_n.add(new GuiButton(5, cx - 60, y + 112, 120, 20, "返回"));
    }

    @Override
    protected void func_146284_a(GuiButton button) throws IOException {
        switch (button.field_146127_k) {
            case 1:
                LunarZhConfig.fontMode = LunarZhFont.MODE_DEFAULT;
                LunarZhConfig.fontValue = "";
                LunarZhConfig.save();
                return;
            case 2:
                LunarZhFont.ensureBundledFonts(LunarZhFont.fontsDir());
                File builtin = LunarZhFont.bundledRegular();
                if (builtin.isFile()) {
                    LunarZhConfig.fontMode = LunarZhFont.MODE_FILE;
                    LunarZhConfig.fontValue = builtin.getAbsolutePath();
                    LunarZhConfig.save();
                }
                return;
            case 3:
                field_146297_k.func_147108_a(new LunarZhFontListGui(this));
                return;
            case 4:
                field_146297_k.func_147108_a(new LunarZhFontFileGui(this));
                return;
            case 5:
                field_146297_k.func_147108_a(parent);
                return;
            default:
        }
    }

    @Override
    public void func_73863_a(int mouseX, int mouseY, float partialTicks) {
        func_146276_q_();
        FontRenderer fr = field_146297_k.field_71466_p;
        func_73732_a(fr, "选择字体", field_146294_l / 2, 16, 0xFFFFFF);
        func_73732_a(fr, "当前：" + LunarZhFont.status(), field_146294_l / 2, 34, 0xFFD060);
        int py = field_146295_m / 2 + 50;
        if (LunarZhFont.active()) {
            LunarZhFont.drawScaled("中文预览  LunarChinese  Aa",
                    field_146294_l / 2 - 155, py, 0xFFFFFF, false, 2.0f);
        } else {
            func_73732_a(fr, "当前使用 Minecraft 默认字体", field_146294_l / 2, py, 0xFFFFFF);
        }
        if (!LunarZhFont.error().isEmpty()) {
            func_73732_a(fr, LunarZhFont.error(), field_146294_l / 2, py + 24, 0xFF7070);
        }
        func_73732_a(fr, "字体只影响 Lunar 界面里的中文；原版与模组界面仍使用 Minecraft 字体",
                field_146294_l / 2, field_146295_m - 28, 0x808080);
        func_73732_a(fr, "内置字体已释放到 config/lunarzh/fonts，可直接替换；系统字体选择是可选项",
                field_146294_l / 2, field_146295_m - 16, 0x808080);
        super.func_73863_a(mouseX, mouseY, partialTicks);
    }
}
