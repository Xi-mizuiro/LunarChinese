package lunarzh;

import java.io.IOException;

import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;

/** 单条译文的编辑界面：显示英文原文与当前中文，可保存或清除自定义 */
public class LunarZhEditGui extends GuiScreen {

    private final GuiScreen parent;
    private final LunarZhTextCatalog.Entry entry;
    private final LunarZhInput input = new LunarZhInput();
    private String message = "";

    public LunarZhEditGui(GuiScreen parent, LunarZhTextCatalog.Entry entry) {
        this.parent = parent;
        this.entry = entry;
    }

    @Override
    public void func_73866_w_() {
        field_146292_n.clear();
        input.setText(entry.zh);
        input.maxLength = 4096;
        input.focused = true;
        input.x = field_146294_l / 2 - 160;
        input.y = field_146295_m / 2 + 18;
        input.w = 320;
        input.h = 18;
        int cx = field_146294_l / 2;
        int y = field_146295_m - 28;
        field_146292_n.add(new GuiButton(1, cx - 176, y, 80, 20, "保存"));
        field_146292_n.add(new GuiButton(2, cx - 92, y, 100, 20, "清除自定义"));
        field_146292_n.add(new GuiButton(3, cx + 12, y, 80, 20, "粘贴"));
        field_146292_n.add(new GuiButton(4, cx + 96, y, 80, 20, "取消"));
    }

    @Override
    protected void func_146284_a(GuiButton button) throws IOException {
        switch (button.field_146127_k) {
            case 1:
                save();
                return;
            case 2:
                LunarZhTextCatalog.clearOverride(entry.path);
                field_146297_k.func_147108_a(parent);
                return;
            case 3:
                input.paste(GuiScreen.func_146277_j());
                return;
            case 4:
                field_146297_k.func_147108_a(parent);
                return;
            default:
        }
    }

    private void save() {
        LunarZhTextCatalog.setOverride(entry.path, input.text);
        field_146297_k.func_147108_a(parent);
    }

    @Override
    public void func_73863_a(int mouseX, int mouseY, float partialTicks) {
        func_146276_q_();
        FontRenderer fr = field_146297_k.field_71466_p;
        func_73732_a(fr, "编辑翻译", field_146294_l / 2, 12, 0xFFFFFF);
        fr.func_78276_b(fit(fr, entry.path, field_146294_l - 40), 20, 30, 0xFFD060);
        fr.func_78276_b("英文原文：", 20, 46, 0xA0A0A0);
        int lines = drawWrapped(fr, entry.en, 20, 58, field_146294_l - 40, 0xE0E0E0, 3);
        int y = 58 + lines * 10 + 6;
        String src = LunarZhTextCatalog.hasOverride(entry.path) ? "（已自定义）"
                : (LunarZhTextCatalog.hasFileOverride(entry.path) ? "（来自语言文件）" : "");
        fr.func_78276_b("当前中文：" + src, 20, y, 0xA0A0A0);
        input.y = y + 12;
        input.draw(fr);
        String builtin = LunarZhTextCatalog.builtinZh(entry.path);
        if (builtin != null && !builtin.isEmpty()) {
            fr.func_78276_b(fit(fr, "默认译文：" + builtin, field_146294_l - 40),
                    20, input.y + input.h + 8, 0x808080);
        }
        if (!message.isEmpty()) {
            func_73732_a(fr, message, field_146294_l / 2, input.y + input.h + 22, 0xFF8080);
        }
        func_73732_a(fr, "支持 Ctrl+V 粘贴；Enter 保存，Esc 取消；网页 UI 会立即刷新，游戏内界面下次打开生效",
                field_146294_l / 2, field_146295_m - 44, 0x808080);
        super.func_73863_a(mouseX, mouseY, partialTicks);
    }

    private static int drawWrapped(FontRenderer fr, String text, int x, int y, int maxWidth, int color, int maxLines) {
        if (text == null || text.isEmpty()) {
            return 1;
        }
        int line = 0;
        int start = 0;
        for (int i = 0; i <= text.length(); i++) {
            if (i == text.length() || fr.func_78256_a(text.substring(start, i)) > maxWidth) {
                int end = i == text.length() ? i : Math.max(start + 1, i - 1);
                if (line >= maxLines) {
                    String s = text.substring(start, Math.max(start, end - 1)) + "...";
                    fr.func_78276_b(s, x, y + line * 10, color);
                    return line + 1;
                }
                fr.func_78276_b(text.substring(start, end), x, y + line * 10, color);
                line++;
                start = end;
                i = end;
                if (start >= text.length()) {
                    return line;
                }
            }
        }
        return Math.max(1, line);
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
        if (mouseButton == 0) {
            input.click(mouseX, mouseY);
        }
        super.func_73864_a(mouseX, mouseY, mouseButton);
    }

    @Override
    public void func_73869_a(char typedChar, int keyCode) throws IOException {
        if (keyCode == 1) {
            field_146297_k.func_147108_a(parent);
            return;
        }
        if (keyCode == 28) {
            save();
            return;
        }
        if (keyCode == 47 && (org.lwjgl.input.Keyboard.isKeyDown(29)
                || org.lwjgl.input.Keyboard.isKeyDown(157))) {
            input.paste(GuiScreen.func_146277_j());
            return;
        }
        input.key(typedChar, keyCode);
    }
}
