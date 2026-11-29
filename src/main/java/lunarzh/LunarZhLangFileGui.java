package lunarzh;

import java.io.IOException;

import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;

/** 语言文件管理：导出完整中文语料库、重新加载手工修改 */
public class LunarZhLangFileGui extends GuiScreen {

    private final GuiScreen parent;
    private String status = "";

    public LunarZhLangFileGui(GuiScreen parent) {
        this.parent = parent;
    }

    @Override
    public void func_73866_w_() {
        field_146292_n.clear();
        int cx = field_146294_l / 2;
        int y = field_146295_m / 2 - 30;
        field_146292_n.add(new GuiButton(1, cx - 120, y, 240, 20, "导出 / 重新导出语料库"));
        field_146292_n.add(new GuiButton(2, cx - 120, y + 26, 240, 20, "重新加载语言文件"));
        field_146292_n.add(new GuiButton(3, cx - 60, y + 70, 120, 20, "返回"));
    }

    @Override
    protected void func_146284_a(GuiButton button) throws IOException {
        switch (button.field_146127_k) {
            case 1:
                boolean ok = LunarZhTextCatalog.exportLanguageFile(true);
                status = ok ? "已导出；旧文件已备份为 lunarzh.lang.bak" : "导出失败，请查看日志";
                return;
            case 2:
                int changed = LunarZhTextCatalog.reloadLanguageFile();
                status = "已重新加载，文件中有 " + changed + " 条改动";
                return;
            case 3:
                field_146297_k.func_147108_a(parent);
                return;
            default:
        }
    }

    @Override
    public void func_73863_a(int mouseX, int mouseY, float partialTicks) {
        func_146276_q_();
        FontRenderer fr = field_146297_k.field_71466_p;
        func_73732_a(fr, "语言文件", field_146294_l / 2, 16, 0xFFFFFF);
        func_73732_a(fr, "config/lunarzh.lang", field_146294_l / 2, 34, 0xFFD060);
        func_73732_a(fr, "语言表 " + LunarZhTextCatalog.languageEntryCount()
                        + " 条，网页 UI " + LunarZhTextCatalog.webEntryCount() + " 条",
                field_146294_l / 2, 52, 0xA0A0A0);
        int y = field_146295_m / 2 + 78;
        func_73732_a(fr, "格式：语言表 key=中文",
                field_146294_l / 2, y, 0xA0A0A0);
        func_73732_a(fr, "网页 UI：web|English=中文",
                field_146294_l / 2, y + 12, 0xA0A0A0);
        func_73732_a(fr, "只应用与内置译文不同的行；以 # 开头的是注释",
                field_146294_l / 2, y + 24, 0xA0A0A0);
        func_73732_a(fr, "修改后点「重新加载」或重启游戏；导出会先备份旧文件",
                field_146294_l / 2, y + 36, 0x808080);
        if (!status.isEmpty()) {
            func_73732_a(fr, status, field_146294_l / 2, field_146295_m - 30, 0x70E070);
        }
        super.func_73863_a(mouseX, mouseY, partialTicks);
    }
}
