package net.minecraft.client;

import java.io.File;

import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.world.World;

/** 编译用空实现，不打包进 jar；成员名使用 1.8.9 SRG，运行时不需要再映射 */
public class Minecraft {

    public File field_71412_D;
    public GuiScreen field_71462_r;
    public FontRenderer field_71466_p;
    /** theWorld：为 null 表示在菜单/大厅，不在游戏世界内 */
    public World field_71441_e;

    public static Minecraft func_71410_x() {
        return null;
    }

    public void func_147108_a(GuiScreen screen) {
    }
}
