package net.minecraftforge.fml.client;

import java.util.Set;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;

/** 编译用空实现，不打包进 jar；运行期使用 Forge 真实接口 */
public interface IModGuiFactory {

    void initialize(Minecraft minecraftInstance);

    Class<? extends GuiScreen> mainConfigGuiClass();

    Set<RuntimeOptionCategoryElement> runtimeGuiCategories();

    RuntimeOptionGuiHandler getHandlerFor(RuntimeOptionCategoryElement element);

    class RuntimeOptionCategoryElement {
    }

    interface RuntimeOptionGuiHandler {
    }
}
