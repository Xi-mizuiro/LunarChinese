package lunarzh;

import java.io.IOException;
import java.util.List;

import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiConfirmOpenLink;
import net.minecraft.client.gui.GuiScreen;

/** 可用新版本列表：按渠道列出所有比当前版本新的发布，点击选择要打开的版本 */
public class LunarZhUpdateGui extends GuiScreen {

    private static final int ROW_H = 24;
    private static final int TOP = 44;

    private final GuiScreen parent;
    private final List<LunarZhUpdate.Release> list;
    private GuiButton bPrev;
    private GuiButton bNext;
    private int page;
    private int maxRows;
    private int rowW;
    private String pendingUrl = "";

    public LunarZhUpdateGui(GuiScreen parent) {
        this.parent = parent;
        this.list = LunarZhUpdate.available();
    }

    @Override
    public void func_73866_w_() {
        field_146292_n.clear();
        int width = field_146294_l;
        int height = field_146295_m;
        rowW = Math.min(380, width - 40);
        maxRows = Math.max(1, (height - TOP - 56) / ROW_H);
        if (page * maxRows >= list.size()) {
            page = 0;
        }
        int bw = Math.min(96, (width - 24) / 3 - 4);
        int total = bw * 3 + 8;
        int bx = width / 2 - total / 2;
        bPrev = new GuiButton(1, bx, height - 28, bw, 20, "上一页");
        field_146292_n.add(bPrev);
        field_146292_n.add(new GuiButton(0, bx + bw + 4, height - 28, bw, 20, "返回"));
        bNext = new GuiButton(2, bx + (bw + 4) * 2, height - 28, bw, 20, "下一页");
        field_146292_n.add(bNext);
        updateButtons();
    }

    private void updateButtons() {
        if (bPrev != null) {
            bPrev.field_146125_m = page > 0;
        }
        if (bNext != null) {
            bNext.field_146125_m = (page + 1) * maxRows < list.size();
        }
    }

    @Override
    public void func_73863_a(int mouseX, int mouseY, float partialTicks) {
        func_146276_q_();
        FontRenderer fr = field_146297_k.field_71466_p;
        int width = field_146294_l;
        int height = field_146295_m;
        int cx = width / 2;
        func_73732_a(fr, "可用新版本", cx, 12, 0xFFFFFF);
        func_73732_a(fr, "当前 v" + LunarZhMod.VERSION
                + (LunarZhConfig.updateBeta ? " · 包含测试版" : " · 仅正式版"),
                cx, 26, 0xA0A0A0);
        int x = cx - rowW / 2;
        if (list.isEmpty()) {
            func_73732_a(fr, "没有可用的新版本", cx, TOP + 16, 0x909090);
        }
        for (int i = 0; i < maxRows; i++) {
            int idx = page * maxRows + i;
            if (idx >= list.size()) {
                break;
            }
            LunarZhUpdate.Release r = list.get(idx);
            int y = TOP + i * ROW_H;
            boolean hover = mouseX >= x && mouseX < x + rowW && mouseY >= y && mouseY < y + 20;
            Gui.func_73734_a(x, y, x + rowW, y + 20, hover ? 0x60FFFFFF : 0x28FFFFFF);
            fr.func_78276_b("v" + r.version, x + 8, y + 6, hover ? 0xFFFFFF : 0xE0E0E0);
            String tag = r.prerelease ? "测试版" : "正式版";
            fr.func_78276_b(tag, x + rowW - 8 - fr.func_78256_a(tag), y + 6,
                    r.prerelease ? 0xE0B060 : 0x80E0A0);
        }
        int pages = Math.max(1, (list.size() + maxRows - 1) / maxRows);
        func_73732_a(fr, "第 " + (page + 1) + " / " + pages + " 页 · 点击版本打开发布页",
                cx, height - 42, 0x808080);
        super.func_73863_a(mouseX, mouseY, partialTicks);
    }

    @Override
    public void func_73864_a(int mouseX, int mouseY, int mouseButton) throws IOException {
        if (mouseButton == 0) {
            int x = field_146294_l / 2 - rowW / 2;
            for (int i = 0; i < maxRows; i++) {
                int idx = page * maxRows + i;
                if (idx >= list.size()) {
                    break;
                }
                int y = TOP + i * ROW_H;
                if (mouseX >= x && mouseX < x + rowW && mouseY >= y && mouseY < y + 20) {
                    LunarZhUpdate.Release r = list.get(idx);
                    if (r.url.length() > 0) {
                        pendingUrl = r.url;
                        field_146297_k.func_147108_a(new GuiConfirmOpenLink(this, r.url, 0, true));
                    }
                    return;
                }
            }
        }
        super.func_73864_a(mouseX, mouseY, mouseButton);
    }

    @Override
    protected void func_146284_a(GuiButton button) throws IOException {
        if (button.field_146127_k == 0) {
            field_146297_k.func_147108_a(parent);
            return;
        }
        if (button.field_146127_k == 1 && page > 0) {
            page--;
        } else if (button.field_146127_k == 2 && (page + 1) * maxRows < list.size()) {
            page++;
        }
        updateButtons();
    }

    @Override
    public void func_73869_a(char typedChar, int keyCode) throws IOException {
        if (keyCode == 1) {
            field_146297_k.func_147108_a(parent);
            return;
        }
        super.func_73869_a(typedChar, keyCode);
    }

    /** 链接确认框回调：确认后打开浏览器，取消回到列表 */
    @Override
    public void func_73878_a(boolean result, int id) {
        if (result && pendingUrl.length() > 0) {
            try {
                java.awt.Desktop.getDesktop().browse(new java.net.URI(pendingUrl));
            } catch (Throwable t) {
                LunarZhMod.log("open link failed: " + t);
            }
        }
        field_146297_k.func_147108_a(this);
    }
}
