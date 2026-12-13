package lunarzh;

import java.io.File;
import java.lang.reflect.Method;

import net.minecraft.client.Minecraft;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.common.config.Property;

/**
 * 模组配置，保存在 config/lunarzh.cfg。
 * 网页相关选项在下次打开页面时生效，绘制相关选项即时生效。
 */
public final class LunarZhConfig {

    public static volatile boolean enabled = true;
    public static volatile boolean webI18n = true;
    public static volatile boolean promo = true;
    public static volatile boolean hudLabels = true;
    public static volatile boolean labels = true;
    public static volatile boolean keepEnglish = true;
    public static volatile float yk = 0.0f;
    public static volatile boolean debug = false;
    public static volatile int openKey = 65;
    /** true 时快捷键直接打开兼容界面（原 MC 风格）；false 打开新版 Lunar 风格主界面 */
    public static volatile boolean compatGui = false;
    /** 启动后自动检查更新，仅拉取版本清单，不上传数据 */
    public static volatile boolean updateCheck = true;
    /** 更新检查是否包含 Beta/Alpha 测试版本；关闭时只检查正式版 */
    public static volatile boolean updateBeta = false;
    /** 启动时播放汉化动画；关闭后直接进主菜单 */
    public static volatile boolean intro = true;
    public static volatile int fontMode = LunarZhFont.MODE_DEFAULT;
    public static volatile String fontValue = "";

    private static Configuration cfg;
    private static Property pEnabled;
    private static Property pWeb;
    private static Property pPromo;
    private static Property pHud;
    private static Property pLabels;
    private static Property pKeep;
    private static Property pYk;
    private static Property pDebug;
    private static Property pOpenKey;
    private static Property pCompatGui;
    private static Property pUpdateCheck;
    private static Property pUpdateBeta;
    private static Property pIntro;
    private static Property pFontMode;
    private static Property pFontValue;
    private static volatile boolean dirty = true;

    private LunarZhConfig() {
    }

    public static void load() {
        try {
            File dir = new File(Minecraft.func_71410_x().field_71412_D, "config");
            LunarZhFont.ensureBundledFonts(new File(new File(dir, "lunarzh"), "fonts"));
            cfg = new Configuration(new File(dir, "lunarzh.cfg"));
            cfg.load();
            pEnabled = cfg.get("general", "enabled", true, "启用汉化；关闭后恢复 Lunar 原文");
            pWeb = cfg.get("general", "webI18n", true, "汉化网页 UI（重新打开页面后生效）");
            pPromo = cfg.get("general", "promoBanner", true, "汉化活动横幅（重新打开页面后生效）");
            pHud = cfg.get("general", "hudLabels", true, "翻译 HUD 短标签：No target / Sprinting");
            pLabels = cfg.get("general", "nativeLabels", true, "翻译回放、暂停菜单等原生英文标签");
            pKeep = cfg.get("general", "keepEnglishFont", true, "纯英文文本保留 Lunar 原版字体");
            pYk = cfg.get("general", "verticalOffset", 0.0, "垂直偏移补偿系数，0 为关闭", -3.0, 3.0);
            pDebug = cfg.get("general", "debugLog", false, "输出调试日志");
            pOpenKey = cfg.get("general", "openKey", 65, "打开设置界面的快捷键（LWJGL 键码，0 为关闭）");
            pCompatGui = cfg.get("general", "compatGui", false,
                    "快捷键直接打开兼容界面（原 MC 风格）；false 打开新版 Lunar 风格主界面。Shift+快捷键始终进兼容界面");
            pUpdateCheck = cfg.get("general", "updateCheck", true,
                    "启动后检查更新；只拉取版本清单，不上传任何数据");
            pUpdateBeta = cfg.get("general", "updateBeta", false,
                    "更新检查包含 Beta/Alpha 测试版本；关闭时只检查正式版");
            pIntro = cfg.get("general", "introAnimation", true,
                    "启动时播放汉化动画；关闭后直接进入主菜单");
            pFontMode = cfg.get("font", "mode", 0, "字体模式：0 默认，1 系统字体，2 字体文件");
            pFontValue = cfg.get("font", "value", "", "系统字体名或字体文件绝对路径");
            enabled = pEnabled.getBoolean();
            webI18n = pWeb.getBoolean();
            promo = pPromo.getBoolean();
            hudLabels = pHud.getBoolean();
            labels = pLabels.getBoolean();
            keepEnglish = pKeep.getBoolean();
            yk = (float) pYk.getDouble();
            debug = pDebug.getBoolean();
            openKey = pOpenKey.getInt();
            compatGui = pCompatGui.getBoolean();
            updateCheck = pUpdateCheck.getBoolean();
            updateBeta = pUpdateBeta.getBoolean();
            intro = pIntro.getBoolean();
            fontMode = pFontMode.getInt();
            fontValue = pFontValue.getString();
            if (cfg.hasChanged()) {
                cfg.save();
            }
        } catch (Throwable t) {
            LunarZhMod.log("config load failed: " + t);
        }
        LunarZhFont.configure(fontMode, fontValue);
        dirty = true;
    }

    public static void save() {
        try {
            if (cfg != null) {
                pEnabled.set(enabled);
                pWeb.set(webI18n);
                pPromo.set(promo);
                pHud.set(hudLabels);
                pLabels.set(labels);
                pKeep.set(keepEnglish);
                pYk.set((double) yk);
                pDebug.set(debug);
                pOpenKey.set(openKey);
                pCompatGui.set(compatGui);
                pUpdateCheck.set(updateCheck);
                pUpdateBeta.set(updateBeta);
                pIntro.set(intro);
                pFontMode.set(fontMode);
                pFontValue.set(fontValue);
                cfg.save();
            }
        } catch (Throwable t) {
            LunarZhMod.log("config save failed: " + t);
        }
        LunarZhFont.configure(fontMode, fontValue);
        dirty = true;
        pushToBridge();
    }

    public static void reset() {
        enabled = true;
        webI18n = true;
        promo = true;
        hudLabels = true;
        labels = true;
        keepEnglish = true;
        yk = 0.0f;
        debug = false;
        openKey = 65;
        compatGui = false;
        updateCheck = true;
        updateBeta = false;
        intro = true;
        fontMode = LunarZhFont.MODE_DEFAULT;
        fontValue = "";
        save();
    }

    /** 每 20 tick 调一次：agent 绑定完成或设置变化时推送到桥接类 */
    public static void tick() {
        if (dirty) {
            pushToBridge();
        }
    }

    public static void pushToBridge() {
        Method m = LunarZhMod.bridgeConfig;
        if (m == null) {
            return;
        }
        try {
            m.invoke(null, enabled, keepEnglish, labels, hudLabels, debug, (double) yk);
            dirty = false;
        } catch (Throwable t) {
            LunarZhMod.log("config push failed: " + t);
        }
    }
}
