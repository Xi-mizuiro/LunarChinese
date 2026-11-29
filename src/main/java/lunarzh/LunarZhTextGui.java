package lunarzh;

import java.io.IOException;
import java.util.Collections;
import java.util.List;

import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;

/** 自定义文本：按分类或搜索浏览全部译文，点击条目编辑 */
public class LunarZhTextGui extends GuiScreen {

    private static final int PAGE_SIZE = 9;

    private final GuiScreen parent;
    private final LunarZhInput search = new LunarZhInput();
    private final List<String> categories;
    private int categoryIndex;
    private int page;
    private List<LunarZhTextCatalog.Entry> visible = Collections.emptyList();
    private int rowsTop = 72;
    private int rowHeight = 24;

    public LunarZhTextGui(GuiScreen parent) {
        this.parent = parent;
        LunarZhTextCatalog.ensureLoaded();
        this.categories = LunarZhTextCatalog.categories();
    }

    @Override
    public void func_73866_w_() {
        field_146292_n.clear();
        int cx = field_146294_l / 2;
        int searchW = Math.min(300, field_146294_l - 80);
        search.x = cx - searchW / 2;
        search.y = 48;
        search.w = searchW;
        search.h = 16;
        search.placeholder = "搜索键名 / 英文 / 中文";
        int topY = 28;
        field_146292_n.add(new GuiButton(1, cx - searchW / 2 - 76, topY, 70, 18, "上一类"));
        field_146292_n.add(new GuiButton(2, cx + searchW / 2 + 6, topY, 70, 18, "下一类"));
        field_146292_n.add(new GuiButton(3, cx - 160, field_146295_m - 28, 70, 20, "上一页"));
        field_146292_n.add(new GuiButton(4, cx - 86, field_146295_m - 28, 70, 20, "下一页"));
        field_146292_n.add(new GuiButton(5, cx + 40, field_146295_m - 28, 70, 20, "返回"));
        field_146292_n.add(new GuiButton(6, search.x + search.w + 4, 47, 50, 18, "清空"));
        refresh();
    }

    private void refresh() {
        String q = search.text.trim();
        if (!q.isEmpty()) {
            visible = LunarZhTextCatalog.search(q);
        } else {
            visible = LunarZhTextCatalog.entries(categories.get(categoryIndex));
        }
        int max = Math.max(0, (visible.size() - 1) / PAGE_SIZE);
        if (page < 0) page = 0;
        if (page > max) page = max;
    }

    private List<LunarZhTextCatalog.Entry> pageEntries() {
        int from = page * PAGE_SIZE;
        int to = Math.min(visible.size(), from + PAGE_SIZE);
        if (from >= to) {
            return Collections.emptyList();
        }
        return visible.subList(from, to);
    }

    @Override
    protected void func_146284_a(GuiButton button) throws IOException {
        switch (button.field_146127_k) {
            case 1:
                if (categoryIndex > 0) categoryIndex--;
                page = 0;
                search.focused = false;
                search.setText("");
                refresh();
                return;
            case 2:
                if (categoryIndex < categories.size() - 1) categoryIndex++;
                page = 0;
                search.focused = false;
                search.setText("");
                refresh();
                return;
            case 3:
                if (page > 0) page--;
                return;
            case 4:
                if ((page + 1) * PAGE_SIZE < visible.size()) page++;
                return;
            case 5:
                field_146297_k.func_147108_a(parent);
                return;
            case 6:
                search.setText("");
                search.focused = false;
                page = 0;
                refresh();
                return;
            default:
        }
    }

    @Override
    public void func_73863_a(int mouseX, int mouseY, float partialTicks) {
        func_146276_q_();
        FontRenderer fr = field_146297_k.field_71466_p;
        func_73732_a(fr, "自定义文本", field_146294_l / 2, 8, 0xFFFFFF);
        String category;
        if (!search.text.trim().isEmpty()) {
            category = "搜索：" + search.text.trim() + "  (" + visible.size() + " 条)";
        } else {
            String key = categories.get(categoryIndex);
            category = "分类：" + LunarZhTextCatalog.categoryName(key)
                    + "  (" + visible.size() + " 条)";
        }
        func_73732_a(fr, category, field_146294_l / 2, 30, 0xFFD060);
        search.draw(fr);
        int left = 10;
        int right = field_146294_l - 10;
        List<LunarZhTextCatalog.Entry> list = pageEntries();
        for (int i = 0; i < list.size(); i++) {
            int y = rowsTop + i * rowHeight;
            if (mouseX >= left && mouseX <= right && mouseY >= y && mouseY < y + rowHeight) {
                Gui.func_73734_a(left, y, right, y + rowHeight - 1, 0x30FFFFFF);
            }
            LunarZhTextCatalog.Entry e = list.get(i);
            boolean changed = e.overridden || e.fileOverride;
            int color = changed ? 0xFFD060 : 0xFFFFFF;
            String tag;
            if (e.reference) {
                tag = "参考";
            } else if (e.path.startsWith("web::")) {
                tag = "网页";
            } else {
                tag = fitTail(fr, e.path, Math.min(170, (right - left) / 5));
            }
            int tagW = fr.func_78256_a(tag) + 8;
            String en = e.en.isEmpty() ? e.path : e.en;
            fr.func_78276_b(fit(fr, en, right - left - tagW - 12), left + 4, y + 3, 0xA0A0A0);
            fr.func_78276_b(tag, right - tagW + 4, y + 3, e.reference ? 0x70A0FF : 0x707070);
            String prefix = e.overridden ? "[自定] " : (e.fileOverride ? "[文件] " : "");
            String zh = prefix + (e.zh.isEmpty() ? "（空）" : e.zh);
            fr.func_78276_b(fit(fr, zh, right - left - 8), left + 4, y + 13, color);
        }
        int maxPage = Math.max(1, (visible.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        func_73732_a(fr, "第 " + (page + 1) + " / " + maxPage + " 页",
                field_146294_l / 2, field_146295_m - 44, 0xA0A0A0);
        String hint = categories.get(categoryIndex).equals(LunarZhTextCatalog.REFERENCE_CATEGORY)
                ? "参考分类是内置写死的标签，只用于对照，不能修改"
                : "点击条目编辑；语言文件 config/lunarzh.lang 可在「设置 - 语言文件」里重载";
        func_73732_a(fr, hint, field_146294_l / 2, field_146295_m - 57, 0x808080);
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

    private static String fitTail(FontRenderer fr, String text, int maxWidth) {
        if (text == null) {
            return "";
        }
        if (fr.func_78256_a(text) <= maxWidth) {
            return text;
        }
        String ellipsis = "...";
        int start = 0;
        while (start < text.length() && fr.func_78256_a(ellipsis + text.substring(start)) > maxWidth) {
            start++;
        }
        return ellipsis + text.substring(start);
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
        List<LunarZhTextCatalog.Entry> list = pageEntries();
        if (mouseX < left || mouseX > right) {
            return;
        }
        for (int i = 0; i < list.size(); i++) {
            int y = rowsTop + i * rowHeight;
            if (mouseY >= y && mouseY < y + rowHeight) {
                LunarZhTextCatalog.Entry e = list.get(i);
                if (!e.reference) {
                    field_146297_k.func_147108_a(new LunarZhEditGui(this, e));
                }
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
            if (keyCode == 47 && isCtrlDown()) {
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

    private static boolean isCtrlDown() {
        return org.lwjgl.input.Keyboard.isKeyDown(29) || org.lwjgl.input.Keyboard.isKeyDown(157);
    }
}
