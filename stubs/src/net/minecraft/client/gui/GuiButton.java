package net.minecraft.client.gui;

/** 编译用空实现，不打包进 jar；成员名使用 1.8.9 SRG，运行时不需要再映射 */
public class GuiButton {

    public int field_146127_k;
    public String field_146126_j;
    public boolean field_146125_m = true;

    public GuiButton(int id, int x, int y, int width, int height, String displayString) {
        this.field_146127_k = id;
        this.field_146126_j = displayString;
    }
}
