package lunarzh;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;

/** 自定义字体文件浏览器：在电脑上浏览目录并选择 .ttf/.otf/.ttc */
public class LunarZhFontFileGui extends GuiScreen {

    private static final int PAGE_SIZE = 10;

    private final GuiScreen parent;
    private File dir;
    private final List<File> entries = new ArrayList<File>();
    private int page;
    private String error = "";

    public LunarZhFontFileGui(GuiScreen parent) {
        this.parent = parent;
        this.dir = LunarZhFont.fontsDir();
    }

    @Override
    public void func_73866_w_() {
        field_146292_n.clear();
        int cx = field_146294_l / 2;
        int y = field_146295_m - 28;
        field_146292_n.add(new GuiButton(1, cx - 230, y, 70, 20, "上一页"));
        field_146292_n.add(new GuiButton(2, cx - 156, y, 70, 20, "下一页"));
        field_146292_n.add(new GuiButton(3, cx - 70, y, 70, 20, "上一级"));
        field_146292_n.add(new GuiButton(4, cx + 4, y, 90, 20, "内置字体"));
        field_146292_n.add(new GuiButton(5, cx + 98, y, 70, 20, "取消"));
        field_146292_n.add(new GuiButton(6, field_146294_l - 110, 4, 100, 20, "系统字体目录"));
        rebuild();
    }

    private void rebuild() {
        entries.clear();
        if (dir == null) {
            File[] roots = File.listRoots();
            if (roots != null) {
                entries.addAll(Arrays.asList(roots));
            }
        } else {
            File parent = dir.getParentFile();
            if (parent != null) {
                entries.add(parent);
            }
            File[] files = dir.listFiles();
            if (files != null) {
                List<File> dirs = new ArrayList<File>();
                List<File> fonts = new ArrayList<File>();
                for (File f : files) {
                    if (f.isDirectory()) {
                        dirs.add(f);
                    } else if (LunarZhFont.isFontFile(f)) {
                        fonts.add(f);
                    }
                }
                Collections.sort(dirs, new Comparator<File>() {
                    @Override
                    public int compare(File a, File b) {
                        return a.getName().compareToIgnoreCase(b.getName());
                    }
                });
                Collections.sort(fonts, new Comparator<File>() {
                    @Override
                    public int compare(File a, File b) {
                        return a.getName().compareToIgnoreCase(b.getName());
                    }
                });
                entries.addAll(dirs);
                entries.addAll(fonts);
            }
        }
        int max = Math.max(0, (entries.size() - 1) / PAGE_SIZE);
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
                if ((page + 1) * PAGE_SIZE < entries.size()) page++;
                return;
            case 3:
                if (dir != null) {
                    dir = dir.getParentFile();
                    page = 0;
                    rebuild();
                }
                return;
            case 4:
                dir = LunarZhFont.fontsDir();
                page = 0;
                rebuild();
                return;
            case 5:
                field_146297_k.func_147108_a(parent);
                return;
            case 6:
                dir = LunarZhPlatform.fontDir();
                page = 0;
                error = "";
                rebuild();
                return;
            default:
        }
    }

    @Override
    public void func_73863_a(int mouseX, int mouseY, float partialTicks) {
        func_146276_q_();
        FontRenderer fr = field_146297_k.field_71466_p;
        func_73732_a(fr, "选择字体文件", field_146294_l / 2, 8, 0xFFFFFF);
        String path = dir == null ? "此电脑" : dir.getAbsolutePath();
        if (path.length() > 70) {
            path = "..." + path.substring(path.length() - 67);
        }
        func_73732_a(fr, path, field_146294_l / 2, 28, 0xFFD060);
        if (!error.isEmpty()) {
            func_73732_a(fr, error, field_146294_l / 2, 42, 0xFF7070);
        }
        int left = 10;
        int right = field_146294_l - 10;
        int from = page * PAGE_SIZE;
        for (int i = 0; i < PAGE_SIZE && from + i < entries.size(); i++) {
            File f = entries.get(from + i);
            int y = 62 + i * 20;
            if (mouseX >= left && mouseX <= right && mouseY >= y && mouseY < y + 20) {
                Gui.func_73734_a(left, y, right, y + 19, 0x30FFFFFF);
            }
            boolean isDir = f.isDirectory();
            boolean isParent = dir != null && f.equals(dir.getParentFile());
            String name;
            if (isParent) {
                name = "..";
            } else if (dir == null) {
                name = f.getAbsolutePath();
            } else {
                name = f.getName();
            }
            String tag = isDir ? (isParent ? "上级" : "目录") : "字体";
            int tw = fr.func_78256_a(tag);
            fr.func_78276_b(tag, right - tw - 4, y + 5, isDir ? 0x70A0FF : 0xFFD060);
            fr.func_78276_b(fit(fr, name, right - left - tw - 16), left + 4, y + 5,
                    isDir ? 0xFFFFFF : 0xE0E0E0);
        }
        int maxPage = Math.max(1, (entries.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        func_73732_a(fr, "第 " + (page + 1) + " / " + maxPage + " 页",
                field_146294_l / 2, field_146295_m - 44, 0xA0A0A0);
        func_73732_a(fr, "支持 .ttf / .otf / .ttc；内置字体在 config/lunarzh/fonts，点击字体文件立即应用",
                field_146294_l / 2, field_146295_m - 56, 0x808080);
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
        super.func_73864_a(mouseX, mouseY, mouseButton);
        if (field_146297_k.field_71462_r != this) {
            return;
        }
        int left = 10;
        int right = field_146294_l - 10;
        int from = page * PAGE_SIZE;
        for (int i = 0; i < PAGE_SIZE && from + i < entries.size(); i++) {
            int y = 62 + i * 20;
            if (mouseX >= left && mouseX <= right && mouseY >= y && mouseY < y + 20) {
                File f = entries.get(from + i);
                if (f.isDirectory()) {
                    dir = f;
                    page = 0;
                    error = "";
                    rebuild();
                } else {
                    LunarZhConfig.fontMode = LunarZhFont.MODE_FILE;
                    LunarZhConfig.fontValue = f.getAbsolutePath();
                    LunarZhConfig.save();
                    if (LunarZhFont.active()) {
                        field_146297_k.func_147108_a(parent);
                    } else {
                        error = "无法加载该字体文件，请换一个 .ttf 或 .otf";
                        LunarZhConfig.fontMode = LunarZhFont.MODE_DEFAULT;
                        LunarZhConfig.fontValue = "";
                        LunarZhConfig.save();
                    }
                }
                return;
            }
        }
    }
}
