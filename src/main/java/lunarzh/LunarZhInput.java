package lunarzh;

import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;

/** 极简单行输入框：支持光标、退格、删除、粘贴，避开 GuiTextField 的混淆差异 */
public final class LunarZhInput {

    public String text = "";
    public int cursor;
    public boolean focused;
    public int x;
    public int y;
    public int w;
    public int h;
    public int maxLength = 2048;
    public String placeholder = "";

    public void setText(String value) {
        text = value == null ? "" : value;
        cursor = text.length();
    }

    public boolean click(int mouseX, int mouseY) {
        focused = mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + h;
        if (focused) {
            cursor = text.length();
        }
        return focused;
    }

    public void paste(String value) {
        if (!focused || value == null || value.isEmpty()) {
            return;
        }
        insert(value);
    }

    public void key(char typedChar, int keyCode) {
        if (!focused) {
            return;
        }
        if (keyCode == 14) {
            if (cursor > 0) {
                text = text.substring(0, cursor - 1) + text.substring(cursor);
                cursor--;
            }
            return;
        }
        if (keyCode == 211) {
            if (cursor < text.length()) {
                text = text.substring(0, cursor) + text.substring(cursor + 1);
            }
            return;
        }
        if (keyCode == 203) {
            if (cursor > 0) cursor--;
            return;
        }
        if (keyCode == 205) {
            if (cursor < text.length()) cursor++;
            return;
        }
        if (keyCode == 199) {
            cursor = 0;
            return;
        }
        if (keyCode == 207) {
            cursor = text.length();
            return;
        }
        if (typedChar >= 32 && typedChar != 127 && typedChar != '\u00a7') {
            insert(String.valueOf(typedChar));
        }
    }

    private void insert(String value) {
        int room = maxLength - text.length();
        if (room <= 0) {
            return;
        }
        if (value.length() > room) {
            value = value.substring(0, room);
        }
        text = text.substring(0, cursor) + value + text.substring(cursor);
        cursor += value.length();
    }

    public void draw(FontRenderer fr) {
        int border = focused ? 0xFFE0E0E0 : 0xFF707070;
        Gui.func_73734_a(x - 1, y - 1, x + w + 1, y + h + 1, border);
        Gui.func_73734_a(x, y, x + w, y + h, 0xC0000000);
        String visible = text;
        int start = 0;
        int inner = w - 8;
        while (cursor - start > 0 && fr.func_78256_a(visible) > inner) {
            start++;
            visible = text.substring(start);
        }
        int end = text.length();
        while (end > cursor && fr.func_78256_a(text.substring(start, end)) > inner) {
            end--;
        }
        String shown = text.substring(start, end);
        int ty = y + (h - 8) / 2;
        if (text.isEmpty() && !placeholder.isEmpty()) {
            fr.func_78276_b(placeholder, x + 3, ty, 0x707070);
        } else {
            fr.func_78276_b(shown, x + 3, ty, 0xFFFFFF);
        }
        if (focused && (System.currentTimeMillis() / 500L) % 2L == 0L) {
            int caret = x + 3 + fr.func_78256_a(text.substring(start, Math.max(start, cursor)));
            Gui.func_73734_a(caret, y + 3, caret + 1, y + h - 3, 0xFFFFFFFF);
        }
    }
}
