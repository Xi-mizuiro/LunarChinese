package lunarzh;

import java.util.Map;
import net.minecraftforge.fml.relauncher.IFMLLoadingPlugin;

/** 核心插件：让两个 ASM 转换器在游戏类加载之前就挂上（普通 @Mod 的静态块挂得太晚）。 */
public class LunarZhCorePlugin implements IFMLLoadingPlugin {
    @Override
    public String[] getASMTransformerClass() {
        return new String[] { "lunarzh.BrowserHookTransformer", "lunarzh.FontHookTransformer" };
    }

    @Override
    public String getModContainerClass() {
        return null;
    }

    @Override
    public String getSetupClass() {
        return null;
    }

    @Override
    public void injectData(Map<String, Object> data) { }

    @Override
    public String getAccessTransformerClass() {
        return null;
    }
}
