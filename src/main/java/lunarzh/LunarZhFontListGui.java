package lunarzh;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;

/** 系统字体列表，带搜索和分页 */
public class LunarZhFontListGui extends GuiScreen {

    private static final int PAGE_SIZE = 9;

    private final GuiScreen parent;
    private final LunarZhInput search = new LunarZhInput();
    private final String[] all;
    private List<String> filtered = new ArrayList<String>();
    private int page;

    public LunarZhFontListGui(GuiScreen parent) {
        this.parent = parent;
        this.all = LunarZhFont.systemFonts();
    }

    @Override
    public void func_73866_w_() {
        field_146292_n.clear();
        int cx = field_146294_l / 2;
        int searchW = Math.min(300, field_146294_l - 80);
        search.x = cx - searchW / 2;
        search.y = 44;
        search.w = searchW;
        search.h = 16;
        search.placeholder = "搜索系统字体";
        field_146292_n.add(new GuiButton(1, cx - 160, field_146295_m - 28, 70, 20, "上一页"));
        field_146292_n.add(new GuiButton(2, cx - 86, field_146295_m - 28, 70, 20, "下一页"));
        field_146292_n.add(new GuiButton(3, cx + 12, field_146295_m - 28, 80, 20, "返回"));
        refresh();
    }

    private void refresh() {
        String q = search.text.trim().toLowerCase(java.util.Locale.ROOT);
        List<String> out = new ArrayList<String>();
        for (String name : all) {
            if (q.isEmpty() || name.toLowerCase(java.util.Locale.ROOT).contains(q)) {
                out.add(name);
            }
        }
        filtered = out;
        int max = Math.max(0, (filtered.size() - 1) / PAGE_SIZE);
        if (page > max) page = max;
        if (page < 0) page = 0;
    }

    @Override
    protected void func_146284_a(GuiButton button) throws IOException {
        switch (button.field_146127_k) {
            case 1:
                if (page > 0) page--;
                return;
            case 2:
                if ((page + 1) * PAGE_SIZE < filtered.size()) page++;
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
        func_73732_a(fr, "系统字体", field_146294_l / 2, 8, 0xFFFFFF);
        func_73732_a(fr, "共 " + filtered.size() + " 个字体，标注「中文」的字体包含中文字形",
                field_146294_l / 2, 28, 0xA0A0A0);
        search.draw(fr);
        int left = 10;
        int right = field_146294_l - 10;
        int from = page * PAGE_SIZE;
        for (int i = 0; i < PAGE_SIZE && from + i < filtered.size(); i++) {
            String name = filtered.get(from + i);
            int y = 70 + i * 22;
            if (mouseX >= left && mouseX <= right && mouseY >= y && mouseY < y + 22) {
                Gui.func_73734_a(left, y, right, y + 21, 0x30FFFFFF);
            }
            boolean current = LunarZhConfig.fontMode == LunarZhFont.MODE_SYSTEM
                    && name.equals(LunarZhConfig.fontValue);
            if (current) {
                Gui.func_73734_a(left, y, right, y + 21, 0x40FFD060);
            }
            String tag = LunarZhFont.canDisplay(name) ? "中文" : "英文";
            int tw = fr.func_78256_a(tag);
            fr.func_78276_b(tag, right - tw - 4, y + 6, LunarZhFont.canDisplay(name) ? 0x70E070 : 0x808080);
            fr.func_78276_b(fit(fr, name, right - left - tw - 16), left + 4, y + 6,
                    current ? 0xFFD060 : 0xFFFFFF);
        }
        int maxPage = Math.max(1, (filtered.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        func_73732_a(fr, "第 " + (page + 1) + " / " + maxPage + " 页",
                field_146294_l / 2, field_146295_m - 44, 0xA0A0A0);
        super.func_73863_a(mouseX, mouseY, partialTicks);
    }

    private static String fit(FontRenderer fr, String text, int maxWidth) {
        if (text == null) {
            return "";
        }
        if (fr.func_78256_a(text) <= maxWidth) {
            return text;
        }
        String ellipsis = "...";
        int end = text.length();
        while (end > 0 && fr.func_78256_a(text.substring(0, end) + ellipsis) > maxWidth) {
            end--;
        }
        return text.substring(0, end) + ellipsis;
    }

    @Override
    public void func_73864_a(int mouseX, int mouseY, int mouseButton) throws IOException {
        if (mouseButton != 0) {
            return;
        }
        if (search.click(mouseX, mouseY)) {
            return;
        }
        super.func_73864_a(mouseX, mouseY, mouseButton);
        if (field_146297_k.field_71462_r != this) {
            return;
        }
        int left = 10;
        int right = field_146294_l - 10;
        int from = page * PAGE_SIZE;
        for (int i = 0; i < PAGE_SIZE && from + i < filtered.size(); i++) {
            int y = 70 + i * 22;
            if (mouseX >= left && mouseX <= right && mouseY >= y && mouseY < y + 22) {
                LunarZhConfig.fontMode = LunarZhFont.MODE_SYSTEM;
                LunarZhConfig.fontValue = filtered.get(from + i);
                LunarZhConfig.save();
                field_146297_k.func_147108_a(parent);
                return;
            }
        }
    }

    @Override
    public void func_73869_a(char typedChar, int keyCode) throws IOException {
        if (search.focused) {
            if (keyCode == 1) {
                search.focused = false;
                return;
            }
            if (keyCode == 28) {
                refresh();
                return;
            }
            if (keyCode == 47 && (org.lwjgl.input.Keyboard.isKeyDown(29)
                    || org.lwjgl.input.Keyboard.isKeyDown(157))) {
                search.paste(GuiScreen.func_146277_j());
                refresh();
                return;
            }
            search.key(typedChar, keyCode);
            refresh();
            return;
        }
        if (keyCode == 1) {
            field_146297_k.func_147108_a(parent);
        }
    }
}
