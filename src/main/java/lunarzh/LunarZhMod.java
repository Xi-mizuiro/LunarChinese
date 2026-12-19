package lunarzh;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.RandomAccessFile;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.opengl.GL11;

/**
 * 把中文语言表直接写进 Lunar 语言管理器的 JsonObject（内存注入），
 * 不依赖 lunar-lang.jar，也不依赖写死的混淆类名——运行时扫描 lunar.jar 的常量池自动定位。
 */
@Mod(modid = "lunarzh", name = "Lunar Chinese", version = LunarZhMod.VERSION, clientSideOnly = true, acceptableRemoteVersions = "*", guiFactory = "lunarzh.LunarZhGuiFactory")
public class LunarZhMod {


    /** 模组版本，需与 build.ps1 里的 mcmod.info 保持一致 */
    public static final String VERSION = "3.3.6";
    private static final String LANG_TOKEN = "lang/lunar/";
    /** 旧 CJK 图集补丁（GL ERROR 1281 刷屏），agent 路线生效后关闭 */
    private static final boolean ENABLE_OLD_ATLAS = false;
    private static final String AGENT_PROP = "lunarzh.agent.active";

    private JsonObject chinese;
    private boolean injected;
    private int ticks;
    private int stableChecks;
    /** 本帧已处理过的屏幕，避免每 tick 重复反射扫按钮 */
    private Object buttonFixScreen;
    /** Minecraft 单例与 currentScreen 在运行期都是混淆名，按字段类型各定位一次 */
    private static Field mcInstanceField;
    private static Field mcScreenField;

    private volatile Object manager;
    private volatile List<Field> jsonFields = new ArrayList<Field>();
    /** 已定位的 Lunar 服务注册表（旧版没有，靠 findManagerInstance 兜底）；只在后台线程读写 */
    private ServiceRegistry serviceRegistry;
    private String managerName;
    private Class<?> managerClass;
    private long lastLegacyScanAt;
    private long lastDiscoverLogAt;
    private String lastDiscoverLogMsg;

    private static final String DIAG_JS =
            "(function(){try{var o=[];o.push('href='+location.href);o.push('ready='+document.readyState);"
            + "o.push('nodes='+(document.body?document.body.getElementsByTagName('*').length:-1));"
            + "o.push('fonts='+(document.fonts?document.fonts.size:'na'));"
            + "o.push('panel='+(document.body&&document.body.innerText&&document.body.innerText.indexOf('自定义准心')>=0?1:0));"
            + "o.push('text='+((document.body&&document.body.innerText||'').replace(/\\s+/g,' ').slice(0,50)));"
            + "o.push('probe='+(document.getElementById('lczh-probe')?1:0));return o.join('|')}"
            + "catch(e){return 'ERR '+e.message}})()";

    private static final String INJECT_JS =
            "(function(){try{"
            + "if(window.__lczh3)return 'already';"
            + "if(!document.body||!document.head)return 'notready';"
            + "var c='';"
            + "var fams=['Minecraft','Panton','DMSans','Roboto','Halloween','Raleway','Inter','Manrope','NotoSansSC','RobotoMono'];"
            + "var urls=[\"/assets/lunarzh-r-noto.ttf\",\"/assets/lunarzh-b-noto.ttf\"];"
            + "for(var i=0;i<fams.length;i++){for(var w=300;w<=800;w+=100){"
            + "c+=\"@font-face{font-family:'\"+fams[i]+\"';font-weight:\"+w+\";font-style:normal;src:url('\"+urls[w>=600?1:0]+\"')}\";}}"
            + "c+=\"@font-face{font-family:'LCZh';font-weight:400;src:url('/assets/lunarzh-r-noto.ttf')}\";"
            + "c+=\"@font-face{font-family:'LCZh';font-weight:700;src:url('/assets/lunarzh-b-noto.ttf')}\";"
            + "c+=\"html,body,*{font-family:'LCZh',sans-serif !important}\";"
            + "var st=document.getElementById('lczh-style')||document.createElement('style');st.id='lczh-style';"
            + "st.textContent=c;if(!st.parentNode)document.head.appendChild(st);"
            + "window.__lczh3=1;return 'ok'}catch(e){return 'ERR '+e.message}})()";

    private static final String CHECK_JS =
            "(function(){try{if(!document.fonts)return 'nofonts';var a=[];"
            + "document.fonts.forEach(function(f){if(f.family&&f.family.indexOf('LCZh')>=0)"
            + "a.push(f.family+':'+f.weight+':'+f.status)});"
            + "return a.join(',')||'none'}catch(e){return 'ERR '+e.message}})()";

    /** 深挖 DOM：CJK 文本是否真的在文档里、在哪个元素、宽度/字体/颜色、是否 iframe/canvas */
    private static final String DOM_JS =
            "(function(){try{"
            + "var o=[];o.push('hash='+location.hash);"
            + "var ifr=document.querySelectorAll('iframe');o.push('iframes='+ifr.length);"
            + "for(var i=0;i<ifr.length&&i<3;i++){try{o.push('iframe'+i+'='+ifr[i].src)}catch(e){}}"
            + "o.push('canvas='+document.querySelectorAll('canvas').length);"
            + "var cjk=0,shown=0,samples=[];"
            + "var all=document.querySelectorAll('*');"
            + "for(var j=0;j<all.length;j++){var el=all[j];"
            + "var t=el.childNodes.length?null:el.textContent;"
            + "if(!t)continue;if(!/[\\u4e00-\\u9fff]/.test(t))continue;cjk++;"
            + "var r=el.getBoundingClientRect(),cs=getComputedStyle(el);"
            + "if(r.width>0&&r.height>0)shown++;"
            + "if(samples.length<4)samples.push(el.tagName+'.'+(el.className&&el.className.toString?el.className.toString().slice(0,24):'')"
            + "+'{w='+Math.round(r.width)+',h='+Math.round(r.height)+',ff='+cs.fontFamily.slice(0,24)+',fs='+cs.fontSize+',col='+cs.color+',op='+cs.opacity+\",t=\"+t.slice(0,12)+'}');}"
            + "o.push('cjk='+cjk+' visible='+shown);"
            + "if(samples.length)o.push('s:'+samples.join(' || '));"
            + "var b=document.body?document.body.innerText:'';o.push('txt='+b.replace(/\\s+/g,' ').slice(0,120));"
            + "return o.join('|')}catch(e){return 'ERR '+e.message}})()";

    private boolean jsInjected;
    private boolean diagLogged;
    private int lastBrowserId;
    private String osrClassName;
    private String lastScreenLogged;
    private final java.util.Map<Integer, String> lastHash = new java.util.HashMap<Integer, String>();
    private int lastBrowserCount = -1;

    static {
        registerBrowserHook();
    }

    private static void registerBrowserHook() {
        try {
            Class<?> launch = Class.forName("net.minecraft.launchwrapper.Launch");
            Object loader = launch.getField("classLoader").get(null);
            java.lang.reflect.Method m = null;
            for (Class<?> c = loader.getClass(); c != null && m == null; c = c.getSuperclass()) {
                try {
                    m = c.getMethod("registerTransformer", String.class);
                } catch (NoSuchMethodException ignored) {
                }
            }
            if (m == null) {
                log("browser hook: registerTransformer not found");
                return;
            }
            m.invoke(loader, "lunarzh.BrowserHookTransformer");
            log("browser hook registered");
        } catch (Throwable t) {
            log("browser hook register failed: " + t);
        }
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        INSTANCE = this;
        LunarZhConfig.load();
        lastEnabled = LunarZhConfig.enabled;
        try (InputStream in = getClass().getResourceAsStream("/lunarzh/zh_CN.json")) {
            if (in == null) {
                log("resource missing");
                return;
            }
            chinese = new JsonParser().parse(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            log("loaded " + chinese.size() + " sections");
        } catch (Throwable t) {
            log("load failed: " + t);
            return;
        }
        MinecraftForge.EVENT_BUS.register(this);
        startWebThread();
        ensureAgentConfig();
        // 字体释放与语言管理器发现互不依赖：分开跑，避免发现流程阻塞字体安装
        Thread fonts = new Thread(new Runnable() {
            @Override
            public void run() {
                installFonts();
            }
        }, "lunarzh-fonts");
        fonts.setDaemon(true);
        fonts.start();
        Thread discovery = new Thread(new Runnable() {
            @Override
            public void run() {
                discoverLoop();
            }
        }, "lunarzh-discovery");
        discovery.setDaemon(true);
        discovery.start();
    }

    /**
     * agent 未生效时，把 -javaagent:<本模组 jar> 写进 Lunar 启动器的 settings.jvmArgs，
     * 用户重启一次启动器后即可零手动配置。
     */
    private void ensureAgentConfig() {
        boolean active = "1".equals(System.getProperty(AGENT_PROP));
        log("font agent: " + (active ? "active" : "inactive"));
        // 无论 agent 是否已生效都同步一次路径：模组升级成带版本号的文件名后，下次启动要指向当前 jar
        try {
            File self = new File(getClass().getProtectionDomain().getCodeSource().getLocation().toURI());
            String jarPath = self.getAbsolutePath();
            File cfg = LunarZhPlatform.launcherConfig();
            if (!cfg.isFile()) {
                log("launcher.json not found, add manually: -javaagent:" + jarPath);
                return;
            }
            String text = readText(cfg);
            String arg = jarPath.indexOf(' ') >= 0 ? "-javaagent:\"" + jarPath + "\"" : "-javaagent:" + jarPath;
            String jsonArg = arg.replace("\\", "\\\\").replace("\"", "\\\"");
            String out;
            int k = text.indexOf("\"jvmArgs\"");
            if (k >= 0) {
                int colon = text.indexOf(':', k);
                int q1 = text.indexOf('"', colon + 1);
                int q2 = text.indexOf('"', q1 + 1);
                if (q1 < 0 || q2 < 0) {
                    log("jvmArgs parse failed");
                    return;
                }
                String old = text.substring(q1 + 1, q2);
                // 用正则清掉旧版本 LunarChinese 的 -javaagent（文件名可能带版本号），再追加当前 jar 路径
                String pattern = "-javaagent:(?:\\\\\".*?LunarChinese.*?\\.jar\\\\\"|[^ ]*?LunarChinese[^ ]*?\\.jar)";
                String cleaned = old.replaceAll("(?i)" + pattern, "").trim();
                String val = cleaned.isEmpty() ? jsonArg : cleaned + " " + jsonArg;
                if (val.equals(old)) {
                    log("jvmArgs already configured, restart launcher once");
                    return;
                }
                out = text.substring(0, q1 + 1) + val + text.substring(q2);
            } else {
                int s = text.indexOf("\"settings\"");
                int b = s < 0 ? -1 : text.indexOf('{', s);
                if (b < 0) {
                    log("settings node not found");
                    return;
                }
                out = text.substring(0, b + 1) + "\n\t\t\"jvmArgs\": \"" + jsonArg + "\"," + text.substring(b + 1);
            }
            // 先校验改完的 JSON，避免把启动器配置写坏
            try {
                new JsonParser().parse(out);
            } catch (Throwable t) {
                log("launcher.json validation failed, not written: " + t);
                return;
            }
            writeText(cfg, out);
            log("jvmArgs written, restart Lunar launcher once: " + arg);
        } catch (Throwable t) {
            log("jvmArgs write failed: " + t);
        }
    }

    private static String readText(File f) throws Exception {
        byte[] buf = new byte[(int) f.length()];
        RandomAccessFile raf = new RandomAccessFile(f, "r");
        try {
            raf.readFully(buf);
        } finally {
            raf.close();
        }
        return new String(buf, StandardCharsets.UTF_8);
    }

    private static void writeText(File f, String s) throws Exception {
        File dir = f.getParentFile();
        File backup = new File(dir, f.getName() + ".lunarzh.bak");
        if (f.isFile() && !backup.isFile()) {
            java.nio.file.Files.copy(f.toPath(), backup.toPath());
        }
        File tmp = new File(dir, f.getName() + ".lunarzh.tmp");
        java.io.FileOutputStream out = new java.io.FileOutputStream(tmp);
        try {
            out.write(s.getBytes(StandardCharsets.UTF_8));
            out.getFD().sync();
        } finally {
            out.close();
        }
        try {
            try {
                java.nio.file.Files.move(tmp.toPath(), f.toPath(),
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                        java.nio.file.StandardCopyOption.ATOMIC_MOVE);
            } catch (Exception atomicFailed) {
                java.nio.file.Files.move(tmp.toPath(), f.toPath(),
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            if (tmp.isFile()) tmp.delete();
        }
    }

    /** 把带中文字形的字体写进每个 web UI bundle（文件名独立，启动器不会校验/覆盖） */
    private void installFonts() {
        try {
            File ui = new File(System.getProperty("user.home"), ".lunarclient/ui");
            if (!ui.isDirectory()) {
                log("ui dir missing");
                return;
            }
            byte[] reg = readResource("/lunarzh/fonts/r.ttf");
            byte[] bold = readResource("/lunarzh/fonts/b.ttf");
            if (reg == null || bold == null) {
                log("font resources missing");
                return;
            }
            int patched = 0;
            File[] dirs = ui.listFiles();
            if (dirs == null) return;
            for (File d : dirs) {
                File assets = new File(d, "assets");
                if (!assets.isDirectory()) continue;
                writeIfDifferent(new File(assets, "lunarzh-r-noto.ttf"), reg);
                writeIfDifferent(new File(assets, "lunarzh-b-noto.ttf"), bold);
                patched++;
            }
            log("fonts installed into " + patched + " bundle(s)");
        } catch (Throwable t) {
            log("installFonts failed: " + t);
        }
    }

    private static byte[] readResource(String name) throws Exception {
        InputStream in = LunarZhMod.class.getResourceAsStream(name);
        if (in == null) return null;
        return readAll(in);
    }

    private static void writeIfDifferent(File f, byte[] data) throws Exception {
        if (f.isFile() && f.length() == data.length) {
            byte[] old = java.nio.file.Files.readAllBytes(f.toPath());
            if (java.util.Arrays.equals(old, data)) return;
        }
        java.io.FileOutputStream out = new java.io.FileOutputStream(f);
        try {
            out.write(data);
        } finally {
            out.close();
        }
    }

    /** 在 web UI 里注入一个全新家族名 + 全新文件名的字体，绕开引擎字体缓存 */
    private String localizeJs() {
        if (i18nJs == null) {
            try {
                byte[] b = readResource("/lunarzh/i18n.js");
                if (b != null) i18nJs = new String(b, java.nio.charset.StandardCharsets.UTF_8);
            } catch (Throwable ignored) {
            }
        }
        return i18nJs;
    }

    private String i18nJs;

    private void injectFontIntoWebUi() {
        try {
            String screen = currentScreenName();
            List<Object> browsers = findBrowsersFast();
            if (browsers.isEmpty()) {
                if (!screen.equals(lastScreenLogged)) {
                    lastScreenLogged = screen;
                    log("screen=" + screen + " browsers=0");
                }
                return;
            }
            if (!screen.equals(lastScreenLogged) || browsers.size() != lastBrowserCount) {
                lastScreenLogged = screen;
                lastBrowserCount = browsers.size();
                log("screen=" + screen + " browsers=" + browsers.size());
            }
            boolean first = true;
            for (Object browser : browsers) {
                int bid = System.identityHashCode(browser);
                boolean isNew = bid != lastBrowserId;
                if (isNew) lastBrowserId = bid;
                String r = evalString(browser, INJECT_JS); boolean fresh = "ok".equals(r);
                evalString(browser, "window.__lczhOpts={web:" + LunarZhConfig.webI18n
                        + ",promo:" + LunarZhConfig.promo + "};");
                evalString(browser, "window.__lczhWebOverrides="
                        + LunarZhTextCatalog.webOverridesJson() + ";");
                String lz = localizeJs();
                if (lz != null && LunarZhConfig.webI18n && (fresh || !"1".equals(evalString(browser, "window.__lczhI18n?1:0")))) {
                    String zr = evalString(browser, lz);
                    if (zr != null && !zr.startsWith("already")) log("i18n " + bid + " => " + zr);
                }
                if (r != null && ("ok".equals(r) || "already".equals(r))) {
                    if (LunarZhConfig.debug && (isNew || "ok".equals(r))) {
                        log("browser " + bid + " screen=" + screen + " inject=" + r
                                + " diag=" + evalString(browser, DIAG_JS));
                    }
                    // 只在显式开启调试时 dump DOM，避免把界面文本/账号信息写进日志
                    if (LunarZhConfig.debug) {
                        try {
                            String dom = evalString(browser, DOM_JS);
                            String hash = dom != null && dom.startsWith("hash=") ? dom.substring(5, dom.indexOf('|')) : "";
                            String prev = lastHash.get(bid);
                            if (!hash.equals(prev)) {
                                lastHash.put(bid, hash);
                                log("dom " + bid + " " + dom);
                            }
                        } catch (Throwable ignored) {
                        }
                    }
                    jsInjected = true;
                } else if (isNew && LunarZhConfig.debug) {
                    log("browser " + bid + " screen=" + screen + " => " + r);
                }
                first = false;
            }
        } catch (Throwable t) {
            if (ticks < 40) log("inject deferred: " + t.getClass().getSimpleName());
        }
    }

    // ---------- Web 设置面板 ----------

    private String panelJs;

    private String panelJs() {
        if (panelJs == null) {
            try {
                byte[] b = readResource("/lunarzh/panel.js");
                if (b != null) {
                    panelJs = new String(b, java.nio.charset.StandardCharsets.UTF_8);
                }
            } catch (Throwable ignored) {
            }
        }
        return panelJs;
    }

    /**
     * 每 2 秒轮询：确保面板已注入、推送当前配置、取回用户操作。
     * 只用 BrowserRegistry，不扫静态字段，避免每秒一次的深扫描造成卡顿。
     */
    /** 已失效的 Browser，只尝试一次，避免每次轮询都等满超时 */
    private final java.util.Set<Object> deadBrowsers =
            java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<Object, Boolean>());
    /** findBrowsers 结果缓存，30 秒才重扫一次 */
    private List<Object> webBrowsers;
    private int webBrowserStamp = -10000;
    /** MC 界面里点「设置」时置位，由 pollWeb 在 CEF 侧执行 window.__lczhOpen() */
    public static volatile boolean requestWebPanel;
    /** 语言表注入成功；启动动画据此决定何时收尾 */
    public static volatile boolean translationReady;
    /** 由 web 线程投递、客户端线程执行的 GUI 打开请求 */
    private volatile String pendingGui;
    private Thread webThread;
    /** web 侧按需拉取的数据：文本分类、系统字体、操作反馈 */
    private volatile String pendingTextCat; private volatile int pendingTextPage; private volatile int pendingTextSize = 50; private volatile String pendingTextQuery = "";
    private volatile boolean pendingFontList;
    /** 字体文件浏览器：待列目录；系统字体：待推送（含中文标注） */
    private volatile String pendingFsDir;
    private volatile boolean pendingSysFonts;
    private volatile String webToast;

    /**
     * 每 2 秒轮询：一次 eval 内完成「检查面板 + 推状态 + 取命令」，
     * 避免每个窗口三次同步 eval 累积延迟。
     * Browser 来源用 findBrowsers()（它有多条兜底路径），结果缓存 30 秒，避免频繁深扫。
     */
    private void pollWeb() {
        try {
            if (webBrowsers == null || ticks - webBrowserStamp > 600) {
                webBrowsers = findBrowsers();
                webBrowserStamp = ticks;
                log("pollWeb: browsers=" + webBrowsers.size());
            }
            if (webBrowsers.isEmpty()) return;
            String state = webStateJson();
            StringBuilder sb = new StringBuilder(512);
            sb.append("(function(){try{")
                    .append("if(!window.__lczhPanel)return '{\"need\":1}';")
                    .append("window.__lczhState=").append(state).append(';');
            // 文本列表 / 字体列表按需推送，不做常规轮询
            String td = takeTextData();
            if (td != null) {
                sb.append("window.__lczhTextData=").append(td).append(';');
            }
            String fd = takeFontData();
            if (fd != null) {
                sb.append("window.__lczhFontData=").append(fd).append(';');
            }
            String fs = takeFsData();
            if (fs != null) {
                sb.append("window.__lczhFsData=").append(fs).append(';');
            }
            String sf = takeSysFonts();
            if (sf != null) {
                sb.append("window.__lczhSysFonts=").append(sf).append(';');
            }
            String toast = webToast;
            if (toast != null) {
                webToast = null;
                sb.append("window.__lczhToast=")
                        .append(new com.google.gson.JsonPrimitive(toast).toString()).append(';');
            }
            sb.append("if(window.__lczhApplyState)window.__lczhApplyState();")
                    .append("var c=window.__lczhCmd||[];window.__lczhCmd=[];")
                    .append("return JSON.stringify({cmds:c});")
                    .append("}catch(e){return 'ERR '+e.message}})()");
            String js = sb.toString();
            String pj = panelJs();
            boolean wantOpen = requestWebPanel;
            for (Object b : webBrowsers) {
                if (deadBrowsers.contains(b)) continue;
                String r = evalString(b, js);
                if (r == null || r.startsWith("evalFail")) {
                    deadBrowsers.add(b);
                    log("pollWeb: browser dead " + r);
                    continue;
                }
                if (r.startsWith("{\"need\":1}")) {
                    if (pj != null) {
                        // 包一层 try/catch：面板脚本抛错时能拿到具体信息，而不是只看到 null
                        int start = pj.indexOf("(function"); String script = start > 0 ? pj.substring(start) : pj; String ir = evalString(b, "(function(){try{return " + script
                                + "}catch(e){return 'INJERR ' + e.message + ' @' + (e.lineNumber || '?')}})()");
                        log("web panel inject => " + ir);
                    }
                } else {
                    handleWebReply(r);
                }
                if (wantOpen) {
                    evalString(b, "window.__lczhOpen&&window.__lczhOpen()");
                }
            }
            if (wantOpen) {
                requestWebPanel = false;
                log("web panel opened by request");
            }
        } catch (Throwable t) {
            log("pollWeb failed: " + t);
        }
    }

    /** 网页设置页用的分类列表与名称 */
    private String webCategoriesJson() {
        StringBuilder sb = new StringBuilder("[");
        List<String> cats = LunarZhTextCatalog.categories();
        for (int i = 0; i < cats.size(); i++) {
            String k = cats.get(i);
            if (i > 0) sb.append(',');
            sb.append("{k:'").append(k).append("',n:'")
                    .append(LunarZhTextCatalog.categoryName(k)).append("'}");
        }
        return sb.append(']').toString();
    }

    private String webStateJson() {
        StringBuilder sb = new StringBuilder(240);
        sb.append("{version:'").append(VERSION).append('\'')
                .append(",sha:'").append(LunarZhMeta.shortHash()).append('\'').append(",size:'").append(LunarZhMeta.sizeText()).append('\'').append(",cats:").append(webCategoriesJson()).append(",enabled:").append(LunarZhConfig.enabled)
                .append(",webI18n:").append(LunarZhConfig.webI18n)
                .append(",promo:").append(LunarZhConfig.promo)
                .append(",hudLabels:").append(LunarZhConfig.hudLabels)
                .append(",labels:").append(LunarZhConfig.labels)
                .append(",keepEnglish:").append(LunarZhConfig.keepEnglish)
                .append(",debug:").append(LunarZhConfig.debug).append(",compat:").append(LunarZhConfig.compatGui)
                .append(",yk:").append(LunarZhConfig.yk)
                .append(",openKey:").append(LunarZhConfig.openKey)
                .append(",fontMode:").append(LunarZhConfig.fontMode)
                .append(",fontValue:").append(jsonStr(LunarZhConfig.fontValue))
                .append(",fontError:").append(jsonStr(LunarZhFont.active() ? LunarZhFont.error() : ""))
                .append(",fontStatus:").append(jsonStr(LunarZhFont.active() ? LunarZhFont.status() : "Minecraft"))
                .append(",langCount:").append(LunarZhTextCatalog.languageEntryCount()).append(",langFileCount:").append(LunarZhTextCatalog.languageFileOverrideCount()).append(",webCount:").append(LunarZhTextCatalog.webEntryCount())
                .append('}');
        return sb.toString();
    }

    /** 字符串转 JSON 字面量（带引号、已转义），供拼进 JS 使用 */
    private static String jsonStr(String s) {
        return new com.google.gson.JsonPrimitive(s == null ? "" : s).toString();
    }

    /** 文本列表按需推送（分类可能几百条，不做常规轮询） */
    private String takeTextData() {
        String cat = pendingTextCat;
        if (cat == null) {
            return null;
        }
        int reqPage = pendingTextPage; int reqSize = pendingTextSize; String reqQ = pendingTextQuery; pendingTextCat = null; pendingTextPage = 0; pendingTextSize = 50; pendingTextQuery = "";
        try {
            com.google.gson.JsonArray arr = new com.google.gson.JsonArray();
            List<LunarZhTextCatalog.Entry> all = LunarZhTextCatalog.entries(cat); List<LunarZhTextCatalog.Entry> filtered = new ArrayList<LunarZhTextCatalog.Entry>(); String q = reqQ == null ? "" : reqQ.trim().toLowerCase(); for (LunarZhTextCatalog.Entry x : all) { if (q.length() == 0 || (x.en == null ? "" : x.en.toLowerCase()).contains(q) || (x.zh == null ? "" : x.zh.toLowerCase()).contains(q) || (x.path == null ? "" : x.path.toLowerCase()).contains(q)) filtered.add(x); } int total = filtered.size(); int size = reqSize <= 0 ? 50 : Math.min(200, reqSize); int page = reqPage < 0 ? 0 : reqPage; int from = Math.min(total, page * size); int to = Math.min(total, from + size); for (int i = from; i < to; i++) { LunarZhTextCatalog.Entry e = filtered.get(i);
                com.google.gson.JsonObject o = new com.google.gson.JsonObject();
                o.addProperty("p", e.path);
                o.addProperty("e", e.en);
                o.addProperty("z", e.zh);
                o.addProperty("o", e.overridden); o.addProperty("f", e.fileOverride); o.addProperty("r", e.reference);
                arr.add(o);
            }
            com.google.gson.JsonObject root = new com.google.gson.JsonObject();
            root.addProperty("cat", cat); root.addProperty("page", page); root.addProperty("size", size); root.addProperty("total", total); root.addProperty("q", q);
            root.add("items", arr);
            log("web texts: " + cat + " page=" + page + " x" + arr.size() + "/" + total);
            return root.toString();
        } catch (Throwable t) {
            log("takeTextData failed: " + t);
            return null;
        }
    }

    private String takeFontData() {
        if (!pendingFontList) {
            return null;
        }
        pendingFontList = false;
        try {
            com.google.gson.JsonObject root = new com.google.gson.JsonObject();
            root.addProperty("mode", LunarZhConfig.fontMode);
            root.addProperty("value", LunarZhConfig.fontValue);
            root.addProperty("current", LunarZhFont.active() ? LunarZhFont.status() : "Minecraft");
            com.google.gson.JsonArray arr = new com.google.gson.JsonArray();
            String[] fonts = LunarZhFont.systemFonts();
            if (fonts != null) {
                for (String f : fonts) {
                    arr.add(f);
                }
            }
            root.add("list", arr);
            return root.toString();
        } catch (Throwable t) {
            log("takeFontData failed: " + t);
            return null;
        }
    }

    /** 字体文件目录：子目录在前、字体文件在后，各按名称排序 */
    private String takeFsData() {
        String d = pendingFsDir;
        if (d == null) {
            return null;
        }
        pendingFsDir = null;
        try {
            File dir = new File(d);
            List<String> dirs = new ArrayList<String>();
            List<String> files = new ArrayList<String>();
            File[] fl = dir.listFiles();
            if (fl != null) {
                for (File f : fl) {
                    if (f.isDirectory()) {
                        dirs.add(f.getName());
                    } else if (LunarZhFont.isFontFile(f)) {
                        files.add(f.getName());
                    }
                }
            }
            java.util.Collections.sort(dirs, String.CASE_INSENSITIVE_ORDER);
            java.util.Collections.sort(files, String.CASE_INSENSITIVE_ORDER);
            com.google.gson.JsonArray arr = new com.google.gson.JsonArray();
            for (String s : dirs) {
                com.google.gson.JsonObject o = new com.google.gson.JsonObject();
                o.addProperty("n", s);
                o.addProperty("d", true);
                arr.add(o);
            }
            for (String s : files) {
                com.google.gson.JsonObject o = new com.google.gson.JsonObject();
                o.addProperty("n", s);
                o.addProperty("d", false);
                arr.add(o);
            }
            com.google.gson.JsonObject root = new com.google.gson.JsonObject();
            root.addProperty("dir", dir.getAbsolutePath());
            root.addProperty("parent", dir.getParent() == null ? "" : dir.getParent());
            root.add("items", arr);
            log("web fs: " + d + " x" + arr.size());
            return root.toString();
        } catch (Throwable t) {
            log("takeFsData failed: " + t);
            return null;
        }
    }

    /** 系统字体 + 是否含中文字形，一次推完 */
    private String takeSysFonts() {
        if (!pendingSysFonts) {
            return null;
        }
        pendingSysFonts = false;
        try {
            com.google.gson.JsonArray arr = new com.google.gson.JsonArray();
            String[] fs = LunarZhFont.systemFonts();
            if (fs != null) {
                for (String f : fs) {
                    com.google.gson.JsonObject o = new com.google.gson.JsonObject();
                    o.addProperty("n", f);
                    // 系统字体列表不再逐个加载判断中文字形，避免打开时卡顿
                    arr.add(o);
                }
            }
            log("web sys fonts x" + arr.size());
            return arr.toString();
        } catch (Throwable t) {
            log("takeSysFonts failed: " + t);
            return null;
        }
    }

    private void fsAction(JsonObject c) {
        String act = c.get("act").getAsString();
        if ("list".equals(act) && c.has("dir")) {
            pendingFsDir = c.get("dir").getAsString();
        } else if ("sys".equals(act)) {
            pendingSysFonts = true;
        } else if ("pick".equals(act) && c.has("path")) {
            String p = c.get("path").getAsString();
            LunarZhConfig.fontMode = LunarZhFont.MODE_FILE;
            LunarZhConfig.fontValue = p;
            LunarZhConfig.save();
            webToast = "字体文件已应用";
            log("web font file: " + p);
        }
    }

    private void fetchWebData(JsonObject c) {
        String what = c.get("what").getAsString();
        if ("texts".equals(what)) { pendingTextPage = c.has("page") ? c.get("page").getAsInt() : 0; pendingTextSize = c.has("size") ? c.get("size").getAsInt() : 50; pendingTextQuery = c.has("q") ? c.get("q").getAsString() : "";
            pendingTextCat = c.has("cat") ? c.get("cat").getAsString() : "web";
        } else if ("fonts".equals(what)) {
            pendingFontList = true;
        }
    }

    private void saveWebText(JsonObject c) {
        try {
            String p = c.get("p").getAsString();
            String v = c.has("v") ? c.get("v").getAsString() : ""; pendingTextPage = c.has("page") ? c.get("page").getAsInt() : 0; pendingTextSize = c.has("size") ? c.get("size").getAsInt() : 50; pendingTextQuery = c.has("q") ? c.get("q").getAsString() : "";
            if (v.length() == 0) {
                LunarZhTextCatalog.clearOverride(p);
                webToast = "已恢复原文";
            } else {
                LunarZhTextCatalog.setOverride(p, v);
                webToast = "已保存";
            }
            applyOverridesNow();
            webForceTicks = 1;
            pendingTextCat = c.has("cat") ? c.get("cat").getAsString() : "web";
        } catch (Throwable t) {
            webToast = "保存失败: " + t.getMessage();
        }
    }

    private void applyWebFont(JsonObject c) {
        try {
            int mode = c.has("mode") ? c.get("mode").getAsInt() : LunarZhFont.MODE_DEFAULT;
            String value = c.has("v") ? c.get("v").getAsString() : "";
            LunarZhConfig.fontMode = mode;
            LunarZhConfig.fontValue = value;
            LunarZhConfig.save();
            webToast = mode == LunarZhFont.MODE_DEFAULT ? "字体已恢复默认" : ("字体已设置: " + value);
            pendingFontList = true;
        } catch (Throwable t) {
            webToast = "字体设置失败: " + t.getMessage();
        }
    }

    private void webLangAction(String act) {
        try {
            if ("export".equals(act)) {
                boolean ok = LunarZhTextCatalog.exportLanguageFile(true);
                webToast = ok ? "已导出到 config/lunarzh.lang" : "导出失败";
            } else if ("reload".equals(act)) {
                int n = LunarZhTextCatalog.reloadLanguageFile();
                webToast = "已重载 " + n + " 条";
                webForceTicks = 1;
            } else if ("count".equals(act)) {
                webToast = "语言表 " + LunarZhTextCatalog.languageEntryCount()
                        + " 条，文件覆盖 " + LunarZhTextCatalog.languageFileOverrideCount() + " 条";
            }
        } catch (Throwable t) {
            webToast = "操作失败: " + t.getMessage();
        }
    }

    private void handleWebReply(String raw) {
        try {
            JsonElement root = new JsonParser().parse(raw);
            if (!root.isJsonObject()) return;
            JsonObject o = root.getAsJsonObject();
            if (!o.has("cmds")) return;
            for (JsonElement e : o.getAsJsonArray("cmds")) {
                if (!e.isJsonObject()) continue;
                JsonObject c = e.getAsJsonObject();
                if (!c.has("k")) continue;
                String k = c.get("k").getAsString();
                if ("toggle".equals(k) && c.has("key")) {
                    toggleWebKey(c.get("key").getAsString());
                } else if ("set".equals(k) && c.has("key") && c.has("v")) {
                    setWebKey(c.get("key").getAsString(), c.get("v"));
                } else if ("open".equals(k) && c.has("gui")) {
                    openWebTarget(c.get("gui").getAsString());
                } else if ("fetch".equals(k) && c.has("what")) {
                    fetchWebData(c);
                } else if ("text".equals(k) && c.has("p")) {
                    saveWebText(c);
                } else if ("font".equals(k)) {
                    applyWebFont(c);
                } else if ("lang".equals(k) && c.has("act")) {
                    webLangAction(c.get("act").getAsString());
                } else if ("fs".equals(k) && c.has("act")) {
                    fsAction(c);
                }
            }
        } catch (Throwable t) {
            log("web cmd parse failed: " + t);
        }
    }

    /**
     * 把所有 web 交互搬到后台线程。
     * evalString 内部是 future.get(800ms) 同步等待，放在客户端线程里会周期性卡顿。
     */
    private void startWebThread() {
        if (webThread != null) {
            return;
        }
        webThread = new Thread(new Runnable() {
            @Override
            public void run() {
                int n = 0;
                while (true) {
                    try {
                        Thread.sleep(600L);
                        // 关闭翻译时也要保持 web 面板可操作
                        pollWeb();
                        if (pendingTextCat != null || pendingFontList || pendingFsDir != null || pendingSysFonts) { Thread.sleep(100L); pollWeb(); } if (++n % 8 == 0 || webForceTicks > 0) {
                            webForceTicks = 0;
                            injectFontIntoWebUi();
                        }
                    } catch (InterruptedException e) {
                        return;
                    } catch (Throwable t) {
                        log("web thread: " + t);
                    }
                }
            }
        }, "lunarzh-web");
        webThread.setDaemon(true);
        webThread.start();
        log("web thread started");
        if (LunarZhConfig.updateCheck) {
            LunarZhUpdate.checkAsync();
        }
    }

    /** web 线程投递过来的 GUI 请求，回到客户端线程执行 */
    private void drainPendingGui() {
        String g = pendingGui;
        if (g == null) {
            return;
        }
        pendingGui = null;
        try {
            Object cs = mcCurrentScreen();
            GuiScreen parent = cs instanceof GuiScreen ? (GuiScreen) cs : null;
            GuiScreen target = null;
            if ("text".equals(g)) {
                target = new LunarZhTextGui(parent);
            } else if ("font".equals(g)) {
                target = new LunarZhFontGui(parent);
            } else if ("lang".equals(g)) {
                target = new LunarZhLangFileGui(parent);
            }
            if (target != null) {
                Minecraft.func_71410_x().func_147108_a(target);
                log("pending gui opened: " + g);
            }
        } catch (Throwable t) {
            log("pending gui failed: " + t);
        }
    }

    private void toggleWebKey(String key) {
        if ("enabled".equals(key)) {
            LunarZhConfig.enabled = !LunarZhConfig.enabled;
        } else if ("webI18n".equals(key)) {
            LunarZhConfig.webI18n = !LunarZhConfig.webI18n;
        } else if ("promo".equals(key)) {
            LunarZhConfig.promo = !LunarZhConfig.promo;
        } else if ("hudLabels".equals(key)) {
            LunarZhConfig.hudLabels = !LunarZhConfig.hudLabels;
        } else if ("labels".equals(key)) {
            LunarZhConfig.labels = !LunarZhConfig.labels;
        } else if ("keepEnglish".equals(key)) {
            LunarZhConfig.keepEnglish = !LunarZhConfig.keepEnglish;
        } else if ("compat".equals(key)) { LunarZhConfig.compatGui = !LunarZhConfig.compatGui; } else if ("reset".equals(key)) { LunarZhConfig.reset(); } else if ("debug".equals(key)) {
            LunarZhConfig.debug = !LunarZhConfig.debug;
        } else {
            return;
        }
        LunarZhConfig.save();
        log("web toggle " + key + " -> " + webKeyValue(key));
    }

    private void setWebKey(String key, JsonElement v) {
        if ("yk".equals(key)) {
            LunarZhConfig.yk = (float) v.getAsDouble();
        } else if ("openKey".equals(key)) {
            LunarZhConfig.openKey = v.getAsInt();
        } else {
            return;
        }
        LunarZhConfig.save();
        log("web set " + key + " = " + v.getAsString());
    }

    private boolean webKeyValue(String key) {
        if ("enabled".equals(key)) return LunarZhConfig.enabled;
        if ("webI18n".equals(key)) return LunarZhConfig.webI18n;
        if ("promo".equals(key)) return LunarZhConfig.promo;
        if ("hudLabels".equals(key)) return LunarZhConfig.hudLabels;
        if ("labels".equals(key)) return LunarZhConfig.labels;
        if ("keepEnglish".equals(key)) return LunarZhConfig.keepEnglish;
        if ("debug".equals(key)) return LunarZhConfig.debug; if ("compat".equals(key)) return LunarZhConfig.compatGui;
        return false;
    }

    /** web 面板的「打开」动作：MC 子界面必须在客户端线程切换，链接走浏览器 */
    private void openWebTarget(String what) {
        if ("repo".equals(what)) {
            LunarZhMeta.openUrl(LunarZhMeta.URL_REPO);
            return;
        }
        if ("a1".equals(what)) {
            LunarZhMeta.openUrl(LunarZhMeta.URL_AUTHOR1);
            return;
        }
        if ("a2".equals(what)) {
            LunarZhMeta.openUrl(LunarZhMeta.URL_AUTHOR2);
            return;
        }
        // MC 子界面必须回客户端线程打开：这里只投递，由 drainPendingGui 执行
        if ("text".equals(what) || "font".equals(what) || "lang".equals(what)) {
            pendingGui = what;
            log("pending gui queued: " + what);
        }
    }

    private String currentScreenName() {
        try {
            Object screen = mcCurrentScreen();
            return screen == null ? "null" : screen.getClass().getName();
        } catch (Throwable t) {
            return "err:" + t.getClass().getSimpleName();
        }
    }

    /** 当前 GuiScreen：按字段类型定位，绕开混淆后的 currentScreen 字段名 */
    private Object mcCurrentScreen() {
        try {
            Class<?> mcClass = Class.forName("net.minecraft.client.Minecraft", false, getClass().getClassLoader());
            if (mcInstanceField == null) {
                for (Field f : mcClass.getDeclaredFields()) {
                    if (java.lang.reflect.Modifier.isStatic(f.getModifiers()) && f.getType() == mcClass) {
                        f.setAccessible(true);
                        mcInstanceField = f;
                        break;
                    }
                }
            }
            if (mcInstanceField == null) return null;
            Object mc = mcInstanceField.get(null);
            if (mc == null) return null;
            if (mcScreenField == null) {
                for (Field f : mcClass.getDeclaredFields()) {
                    if (f.getType().getName().equals("net.minecraft.client.gui.GuiScreen")) {
                        f.setAccessible(true);
                        mcScreenField = f;
                        break;
                    }
                }
            }
            if (mcScreenField == null) return null;
            return mcScreenField.get(mc);
        } catch (Throwable t) {
            return null;
        }
    }

    /**
     * 暂停菜单的「Lunar Options...」是 Lunar 写死在 GuiButton 标题里的，语言表和字体桥接都碰不到。
     * 这里在当前屏幕的按钮列表里只替换标题完全等于该英文的按钮，不碰任何其它控件。
     */
    /** 在暂停菜单加一个“LunarChinese 设置”按钮，方便直接打开配置界面 */
    private void tickConfigButton() {
        Object screen = mcCurrentScreen();
        if (screen == null) {
            configButtonScreen = null;
            return;
        }
        if (screen == configButtonScreen) {
            return;
        }
        configButtonScreen = screen;
        String screenClass = screen.getClass().getName();
        if (screenClass.startsWith("lunarzh.")) {
            return;
        }
        try {
            java.util.List list = findButtonList(screen);
            if (list == null) {
                return;
            }
            boolean pause = false;
            boolean hasConfig = false;
            for (Object button : list) {
                if (button == null) continue;
                if (readInt(button, "field_146127_k") == CONFIG_BUTTON_ID) hasConfig = true;
                String text = readString(button);
                if (text != null && (text.contains("保存并退回") || text.contains("Save and Quit")
                        || text.contains("Back to Game") || text.contains("回到游戏"))) {
                    pause = true;
                }
            }
            boolean options = screenClass.contains("GuiOptions");
            if ((!pause && !options) || hasConfig) {
                return;
            }
            int height = readInt(screen, "field_146295_m");
            if (height < 40) height = 240;
            Class<?> btn = Class.forName("net.minecraft.client.gui.GuiButton", false, getClass().getClassLoader());
            Object b = btn.getConstructor(int.class, int.class, int.class, int.class, int.class, String.class)
                    .newInstance(CONFIG_BUTTON_ID, 10, height - 30, 160, 20, "LunarChinese 设置");
            list.add(b);
            log("config button added");
        } catch (Throwable t) {
            log("config button failed: " + t);
        }
    }

    @SubscribeEvent
    public void onGuiAction(GuiScreenEvent.ActionPerformedEvent.Pre event) {
        try {
            Object button = event.getClass().getField("button").get(event);
            if (button == null || readInt(button, "field_146127_k") != CONFIG_BUTTON_ID) {
                return;
            }
            Object screen = event.getClass().getField("gui").get(event);
            GuiScreen from = (GuiScreen) screen;
            if (LunarZhConfig.compatGui) {
                Minecraft.func_71410_x().func_147108_a(new LunarZhConfigGui(from));
            } else {
                Minecraft.func_71410_x().func_147108_a(new LunarZhHomeGui(from));
            }
        } catch (Throwable t) {
            log("open config failed: " + t);
        }
    }

    private static java.util.List findButtonList(Object screen) {
        Class<?> k = screen.getClass();
        while (k != null && k != Object.class) {
            for (Field f : k.getDeclaredFields()) {
                if (!java.util.List.class.isAssignableFrom(f.getType())) continue;
                try {
                    f.setAccessible(true);
                    Object v = f.get(screen);
                    if (v instanceof java.util.List) return (java.util.List) v;
                } catch (Throwable ignored) {
                }
            }
            k = k.getSuperclass();
        }
        return null;
    }

    private static int readInt(Object o, String name) {
        Class<?> k = o.getClass();
        while (k != null && k != Object.class) {
            try {
                Field f = k.getDeclaredField(name);
                f.setAccessible(true);
                return f.getInt(o);
            } catch (Throwable ignored) {
            }
            k = k.getSuperclass();
        }
        return -1;
    }

    private static String readString(Object button) {
        Class<?> k = button.getClass();
        while (k != null && k != Object.class) {
            for (Field f : k.getDeclaredFields()) {
                if (f.getType() != String.class) continue;
                try {
                    f.setAccessible(true);
                    return (String) f.get(button);
                } catch (Throwable ignored) {
                }
            }
            k = k.getSuperclass();
        }
        return null;
    }

    private void fixLunarOptionsButton() {
        if (!LunarZhConfig.enabled) return;
        Object screen = mcCurrentScreen();
        if (screen == null || screen == buttonFixScreen) return;
        buttonFixScreen = screen;
        try {
            Class<?> guiScreen = Class.forName("net.minecraft.client.gui.GuiScreen", false, getClass().getClassLoader());
            List<Field> listFields = new ArrayList<Field>();
            try {
                listFields.add(guiScreen.getDeclaredField("buttonList"));
            } catch (Throwable ignored) {
            }
            // 运行期字段名可能被混淆，兜底把所有 List 字段都扫一遍；只认标题完全匹配的按钮
            for (Field f : guiScreen.getDeclaredFields()) {
                if (List.class.isAssignableFrom(f.getType()) && !listFields.contains(f)) {
                    listFields.add(f);
                }
            }
            for (Field listField : listFields) {
                try {
                    listField.setAccessible(true);
                    Object value = listField.get(screen);
                    if (!(value instanceof List)) continue;
                    for (Object button : (List<?>) value) {
                        if (button == null) continue;
                        Class<?> buttonClass = button.getClass();
                        while (buttonClass != null && buttonClass != Object.class) {
                            for (Field f : buttonClass.getDeclaredFields()) {
                                if (f.getType() != String.class) continue;
                                try {
                                    f.setAccessible(true);
                                } catch (Throwable ignored) {
                                }
                                Object text = f.get(button);
                                if (text instanceof String) {
                                    String translated = translateNative((String) text);
                                    if (translated != null && !translated.equals(text)) {
                                        f.set(button, translated);
                                    }
                                }
                            }
                            buttonClass = buttonClass.getSuperclass();
                        }
                    }
                } catch (Throwable ignored) {
                }
            }
        } catch (Throwable ignored) {
        }
    }

    /** MC GuiButton 的文字不走 Lunar CFont，只能在这里直接替换 */
    private static String translateNative(String text) {
        if (text == null || text.isEmpty()) {
            return null;
        }
        Method m = bridgeTranslate;
        if (m != null) {
            try {
                Object r = m.invoke(null, text);
                // 桥接里的 translate() 查不到时会原样返回，不能把它当成"已翻译"直接 return，
                // 否则下面的兜底表永远走不到。
                if (r instanceof String && !text.equals(r)) {
                    return (String) r;
                }
            } catch (Throwable ignored) {
            }
        }
        if ("Lunar Options...".equals(text)) return "Lunar 选项...";
        if ("Lunar Options".equals(text)) return "Lunar 选项";
        if ("Lunar Options\u2026".equals(text)) return "Lunar 选项\u2026";
        if ("Replay Viewer".equals(text)) return "回放查看";
        if ("Start Recording".equals(text)) return "开始录制";
        if ("Stop Recording".equals(text)) return "停止录制";
        if ("Replay Settings".equals(text)) return "回放设置";
        if ("Replay Mod".equals(text)) return "游戏回放";
        if ("Exit Replay".equals(text)) return "退出回放";
        return null;
    }

    /** 收集当前可见屏幕持有的 Browser：当前 Screen 的字段图 + OSR 单例（类名按常量池 token 动态定位） */
    /** 优先使用 Browser 构造器登记的实例，避免每 6 秒深扫全部类 */
    private List<Object> findBrowsersFast() {
        List<Object> out = new ArrayList<Object>();
        try {
            ClassLoader cl = getClass().getClassLoader();
            Class<?> browserClass = Class.forName("com.moonsworth.webosr.wrappers.Browser", false, cl);
            for (Object o : lunarzh.BrowserRegistry.ALL) {
                if (browserClass.isInstance(o) && !out.contains(o)) out.add(o);
            }
        } catch (Throwable ignored) {
        }
        if (out.isEmpty()) {
            return findBrowsers();
        }
        return out;
    }

    private List<Object> findBrowsers() {
        List<Object> out = new ArrayList<Object>();
        try {
            ClassLoader cl = getClass().getClassLoader();
            Class<?> browserClass = Class.forName("com.moonsworth.webosr.wrappers.Browser", false, cl);

            // 0) 由 Browser 构造器 hook 登记的全部实例（最可靠，任何窗口都逃不掉）
            try {
                for (Object o : lunarzh.BrowserRegistry.ALL) {
                    if (browserClass.isInstance(o) && !out.contains(o)) out.add(o);
                }
            } catch (Throwable ignored) {
            }

            // 1) 当前 Screen 的字段图
            Object screen = mcCurrentScreen();
            if (screen != null) walkForBrowsers(out, screen, browserClass, 6, 0);

            // 2) OSR 单例（类名每次 canary 都会变，用 token 扫出来）
            try {
                if (osrClassName == null) osrClassName = scanForToken(locateLunarJar(), "lunar.webosr.url");
                if (osrClassName != null) {
                    Class<?> osr = Class.forName(osrClassName, false, cl);
                    for (Method m : osr.getDeclaredMethods()) {
                        if (Modifier.isStatic(m.getModifiers()) && m.getParameterTypes().length == 0
                                && m.getReturnType() == osr) {
                            m.setAccessible(true);
                            Object inst = m.invoke(null);
                            // 深度 8：OSR screen -> UI root -> WindowManager -> windows -> wrapper -> Browser
                            if (inst != null) walkForBrowsers(out, inst, browserClass, 8, 0);
                            break;
                        }
                    }
                }
            } catch (Throwable ignored) {
            }

            // 3) 所有已加载类的静态字段：直接是 Browser 的收下；是 ui.osr 里的对象（UI 根/窗口管理器/窗口）的往下走
            try {
                java.util.Set<Object> seen = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<Object, Boolean>());
                int[] budget = new int[]{2500};
                for (Class<?> c : loadedClasses()) {
                    if (c.getName().startsWith("java.") || c.getName().startsWith("net.minecraft")) continue;
                    for (Field f : c.getDeclaredFields()) {
                        if (!Modifier.isStatic(f.getModifiers())) continue;
                        Class<?> ft = f.getType();
                        if (ft.isPrimitive() || ft == String.class) continue;
                        try {
                            f.setAccessible(true);
                            Object v = f.get(null);
                            if (v == null) continue;
                            if (browserClass.isInstance(v)) {
                                if (!out.contains(v)) out.add(v);
                            } else if (v.getClass().getName().indexOf(".ui.osr.") >= 0) {
                                // WindowManager -> map -> window -> display -> OSR screen -> LBrowser -> Browser ≈ 6~7 层
                                walk(out, v, browserClass, 8, 0, seen, budget);
                            }
                        } catch (Throwable ignored) {
                        }
                    }
                }
            } catch (Throwable ignored) {
            }
        } catch (Throwable ignored) {
        }
        return out;
    }

    private static List<Class<?>> loadedClasses() {
        List<Class<?>> out = new ArrayList<Class<?>>();
        java.util.Set<Class<?>> loaders = new java.util.HashSet<Class<?>>();
        try {
            Class<?> launch = Class.forName("net.minecraft.launchwrapper.Launch");
            Object lcl = launch.getField("classLoader").get(null);
            if (lcl != null) loaders.add(lcl.getClass());
        } catch (Throwable ignored) {
        }
        if (cjkBase != null) {
            for (ClassLoader cl = cjkBase.getClassLoader(); cl != null; cl = cl.getParent()) loaders.add(cl.getClass());
        }
        for (Class<?> lc : loaders) {
            for (Class<?> c = lc; c != null; c = c.getSuperclass()) {
                for (Field f : c.getDeclaredFields()) {
                    try {
                        f.setAccessible(true);
                        if (!java.lang.reflect.Modifier.isStatic(f.getModifiers())) continue;
                        Object v = f.get(null);
                        addClassesFrom(v, out);
                    } catch (Throwable ignored) {
                    }
                }
            }
        }
        // Launch.classLoader is an instance; read its cachedClasses explicitly
        try {
            Class<?> launch = Class.forName("net.minecraft.launchwrapper.Launch");
            Object lcl = launch.getField("classLoader").get(null);
            for (Class<?> c = lcl.getClass(); c != null; c = c.getSuperclass()) {
                for (Field f : c.getDeclaredFields()) {
                    try {
                        f.setAccessible(true);
                        addClassesFrom(f.get(lcl), out);
                    } catch (Throwable ignored) {
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return out;
    }

    private static void addClassesFrom(Object v, List<Class<?>> out) {
        if (v instanceof java.util.Collection) {
            for (Object o : (java.util.Collection<?>) v) if (o instanceof Class) out.add((Class<?>) o);
        } else if (v instanceof java.util.Map) {
            for (Object o : ((java.util.Map<?, ?>) v).values()) if (o instanceof Class) out.add((Class<?>) o);
            for (Object o : ((java.util.Map<?, ?>) v).keySet()) if (o instanceof Class) out.add((Class<?>) o);
        }
    }

    private static void addBrowser(List<Object> out, Object wrapper, Class<?> browserClass, int depth) {
        for (Class<?> c = wrapper.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            try {
                Field f = c.getDeclaredField("fzk");
                f.setAccessible(true);
                Object b = f.get(wrapper);
                if (b != null && browserClass.isInstance(b) && !out.contains(b)) out.add(b);
                return;
            } catch (NoSuchFieldException ignored) {
            } catch (Throwable ignored) {
                return;
            }
        }
    }

    private static void walkForBrowsers(List<Object> out, Object root, Class<?> browserClass, int depth, int level) {
        java.util.Set<Object> seen = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<Object, Boolean>());
        walk(out, root, browserClass, depth, level, seen, new int[]{0});
    }

    private static void walk(List<Object> out, Object root, Class<?> browserClass, int depth, int level,
                             java.util.Set<Object> seen, int[] nodes) {
        if (root == null || level > depth || out.size() > 8 || nodes[0] > 400) return;
        nodes[0]++;
        if (!seen.add(root)) return;
        if (browserClass.isInstance(root)) {
            if (!out.contains(root)) out.add(root);
            return;
        }
        Class<?> c = root.getClass();
        if (c.isArray() || c.isPrimitive()) return;
        if (c.getName().startsWith("java.")) return;
        for (; c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field f : c.getDeclaredFields()) {
                if (Modifier.isStatic(f.getModifiers())) continue;
                Class<?> t = f.getType();
                if (t.isPrimitive() || t == String.class) continue;
                try {
                    f.setAccessible(true);
                    Object v = f.get(root);
                    if (v == null) continue;
                    if (browserClass.isInstance(v)) {
                        if (!out.contains(v)) out.add(v);
                    } else if (level < depth) {
                        walk(out, v, browserClass, depth, level + 1, seen, nodes);
                    }
                } catch (Throwable ignored) {
                }
            }
        }
    }

    private Object findBrowser() {
        try {
            ClassLoader cl = getClass().getClassLoader();
            Class<?> osr = Class.forName("com.moonsworth.lunar.client.ui.osr.b", false, cl);
            Object screen = osr.getMethod("cjx").invoke(null);
            if (screen == null) return null;
            Object wrapper = osr.getMethod("cjB").invoke(screen);
            if (wrapper == null) return null;
            return wrapper.getClass().getMethod("ckW").invoke(wrapper);
        } catch (Throwable t) {
            return null;
        }
    }

    private String evalString(Object browser, String js) {
        try {
            Object future = browser.getClass().getMethod("eval", String.class).invoke(browser, js);
            return (String) future.getClass()
                    .getMethod("get", long.class, java.util.concurrent.TimeUnit.class)
                    .invoke(future, 800L, java.util.concurrent.TimeUnit.MILLISECONDS);
        } catch (Throwable t) {
            return "evalFail:" + t.getClass().getSimpleName();
        }
    }

    /** 验证：MC 自带 FontRenderer（unicode 页）能不能直接画中文 */
    private void tryDrawTest() { }

    private boolean mcFontLogged;

    /** 供 ASM 注入的静态入口：Lunar 的 b.a(d,String,double,double,int,boolean) 直接转到这里 */
    private static LunarZhMod INSTANCE;
    /** 由 agent 绑定到 LunarZhBridge.setConfig，用于把设置推给注入到 Lunar 类加载器的桥接类 */
    public static volatile Method bridgeConfig;
    /** 由 agent 绑定到 LunarZhBridge.translate，用于翻译 MC GuiButton 的原生标签 */
    public static volatile Method bridgeTranslate;
    /** 由 agent 绑定到 LunarZhBridge.reference，用于设置界面的参考分类 */
    public static volatile Method bridgeReference;
    /** 暂停菜单里的设置按钮 id，避开原版按钮 */
    private static final int CONFIG_BUTTON_ID = 0x4C5A;
    private Object configButtonScreen;
    /** 每个 JsonObject 的中文注入前快照，关闭总开关时恢复英文 */
    private final Map<Field, JsonObject> englishSnapshots =
            new java.util.IdentityHashMap<Field, JsonObject>();
    private boolean lastEnabled = true;
    private boolean openKeyDown;
    /** 自定义译文保存后，短时间内高频尝试重新注入网页 UI */
    private static volatile int webForceTicks;

    private Object mcFrCache;
    private java.lang.reflect.Method mcDrawMethod;
    private java.lang.reflect.Method mcWidthMethod;
    private java.lang.reflect.Method mcUniSetMethod;
    private java.lang.reflect.Method mcUniGetMethod;
    private java.lang.reflect.Field mcUnicodeField;
    private boolean mcUniLogged;

    public static float fontDraw(String s, double x, double y, int color, boolean shadow) {
        LunarZhMod inst = INSTANCE;
        if (inst == null) return 0f;
        return inst.drawViaMc(s, x, y, color, shadow);
    }

    /** 供 agent 注入 nP(String) 的宽度入口：让 Lunar 的排版/居中用 MC 字体实际宽度 */
    public static float textWidth(String s) {
        LunarZhMod inst = INSTANCE;
        if (inst == null) return s == null ? 0f : s.length() * 6f;
        return inst.measureText(s);
    }

    private float measureText(String s) {
        Object fr = null;
        boolean base = false;
        try {
            if (s == null || s.isEmpty()) return 0f;
            String text = normalizeTracked(s);
            if (text.isEmpty()) return 0f;
            if (LunarZhFont.active() && LunarZhFont.canRender(text)) {
                return LunarZhFont.width(text);
            }
            fr = mcFontRenderer();
            if (fr == null) return text.length() * 6f;
            base = getUnicode(fr);
            float w = measureMixed(fr, text, base);
            setUnicode(fr, base);
            return w;
        } catch (Throwable t) {
            if (fr != null) setUnicode(fr, base);
            mcFrCache = null;
            mcDrawMethod = null;
            mcWidthMethod = null;
            mcUniSetMethod = null;
            mcUniGetMethod = null;
            mcUnicodeField = null;
            return s.length() * 6f;
        }
    }

    private float drawViaMc(String s, double x, double y, int color, boolean shadow) {
        Object fr = null;
        boolean baseUni = false;
        try {
            if (s == null || s.isEmpty()) return 0f;
            int alpha = (color >>> 24) & 0xFF;
            if (alpha == 0) alpha = 0xFF;
            if (alpha < 24) return 0f;                 // 几乎透明的元素（背景占位）不画
            String text = normalizeTracked(s);
            if (text.isEmpty()) return 0f;
            if (LunarZhFont.active() && LunarZhFont.canRender(text)) {
                return LunarZhFont.draw(text, x, y, color, shadow);
            }
            fr = mcFontRenderer();
            if (fr == null) return 0f;
            baseUni = getUnicode(fr);
            if (!mcUniLogged) {
                mcUniLogged = true;
                log("font base unicode=" + baseUni + " setter=" + mcUniSetMethod + " getter=" + mcUniGetMethod);
            }
            int rgb = color & 0xFFFFFF;
            int px = (int) Math.round(x);
            int py = (int) Math.round(y);
            if (shadow) drawMixed(fr, text, px + 1, py + 1, (rgb & 0xFEFEFE) >>> 1, baseUni);
            float w = drawMixed(fr, text, px, py, rgb, baseUni);
            setUnicode(fr, baseUni);                    // 恢复游戏原本的 unicode 状态，避免和材质包字体来回切换
            if (!mcFontLogged) { mcFontLogged = true; log("mcfont draw ok: " + text); }
            return w;
        } catch (Throwable t) {
            if (fr != null) setUnicode(fr, baseUni);
            mcFrCache = null;
            mcDrawMethod = null;
            mcWidthMethod = null;
            mcUniSetMethod = null;
            mcUniGetMethod = null;
            mcUnicodeField = null;
            if (!mcFontLogged) { mcFontLogged = true; log("mcfont draw err " + t); }
            return 0f;
        }
    }

    /**
     * Lunar 的 UI 文本构建器会在每个字符之间插入一个空格做字距（"D e f a u l t "）。
     * 它的 CFont 里空格宽度为 0，所以看起来正常；MC 字体空格有 4px，直接画就会把字撑开，
     * 并且比 nP() 算出的排版宽度宽，导致不居中、溢出框。
     * 这里识别这种“逐字符插空格”的字符串并还原：单空格删除，连续空格压成一个。
     */
    private static String normalizeTracked(String s) {
        int spaces = 0;
        int chars = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == ' ') {
                spaces++;
            } else if (c != '\u00a7') {
                chars++;
            }
        }
        if (chars == 0 || spaces * 2 < chars) {
            return s;
        }
        StringBuilder out = new StringBuilder(s.length());
        int i = 0;
        while (i < s.length()) {
            char c = s.charAt(i);
            if (c != ' ') {
                out.append(c);
                i++;
                continue;
            }
            int j = i;
            while (j < s.length() && s.charAt(j) == ' ') {
                j++;
            }
            if (j - i >= 2) {
                out.append(' ');                       // 原来的词间空格（被插值放大成多个）
            }
            i = j;
        }
        int end = out.length();
        while (end > 0 && out.charAt(end - 1) == ' ') {
            end--;
        }
        out.setLength(end);
        return out.toString();
    }

    /**
     * 混合段绘制：ASCII 段用原版 ASCII 字体（字母间距正常），
     * 只有 >=0x100 的字符（中文等）才切到 unicode 页。
     * 同时保留 § 格式化码，跨段续接。
     */
    private float drawMixed(Object fr, String s, int x, int y, int color, boolean baseUni) throws Exception {
        int cursor = x;
        float total = 0f;
        StringBuilder fmt = new StringBuilder();
        int i = 0;
        while (i < s.length()) {
            char c = s.charAt(i);
            if (c == '\u00a7' && i + 1 < s.length()) {
                char code = Character.toLowerCase(s.charAt(i + 1));
                if (code == 'r') {
                    fmt.setLength(0);
                } else {
                    fmt.append('\u00a7').append(code);
                }
                i += 2;
                continue;
            }
            boolean uni = baseUni || c >= 0x100;
            int j = i;
            StringBuilder seg = new StringBuilder();
            while (j < s.length()) {
                char d = s.charAt(j);
                if (d == '\u00a7') break;
                if ((baseUni || d >= 0x100) != uni) break;
                seg.append(d);
                j++;
            }
            if (seg.length() == 0) {
                i = j;
                continue;
            }
            String text = fmt.length() == 0 ? seg.toString() : fmt.toString() + seg;
            setUnicode(fr, uni);
            int w = measureMc(fr, text);
            drawMc(fr, text, cursor, y, color);
            cursor += w;
            total += w;
            i = j;
        }
        return total;
    }

    private float measureMixed(Object fr, String s, boolean baseUni) {
        float total = 0f;
        StringBuilder fmt = new StringBuilder();
        int i = 0;
        while (i < s.length()) {
            char c = s.charAt(i);
            if (c == '\u00a7' && i + 1 < s.length()) {
                char code = Character.toLowerCase(s.charAt(i + 1));
                if (code == 'r') {
                    fmt.setLength(0);
                } else {
                    fmt.append('\u00a7').append(code);
                }
                i += 2;
                continue;
            }
            boolean uni = baseUni || c >= 0x100;
            int j = i;
            StringBuilder seg = new StringBuilder();
            while (j < s.length()) {
                char d = s.charAt(j);
                if (d == '\u00a7') break;
                if ((baseUni || d >= 0x100) != uni) break;
                seg.append(d);
                j++;
            }
            if (seg.length() == 0) {
                i = j;
                continue;
            }
            String text = fmt.length() == 0 ? seg.toString() : fmt.toString() + seg;
            setUnicode(fr, uni);
            total += measureMc(fr, text);
            i = j;
        }
        return total;
    }

    private boolean getUnicode(Object fr) {
        try {
            java.lang.reflect.Field f = mcUnicodeField;
            if (f == null) {
                f = discoverUnicodeField(fr);
                mcUnicodeField = f;
            }
            if (f != null) return f.getBoolean(fr);
        } catch (Throwable ignored) { }
        try {
            java.lang.reflect.Method m = mcUniGetMethod;
            if (m == null) {
                for (String n : new String[]{"getUnicodeFlag", "func_78263_b"}) {
                    try {
                        java.lang.reflect.Method cand = fr.getClass().getMethod(n);
                        if (cand.getReturnType() == boolean.class) { m = cand; break; }
                    } catch (Throwable ignored) { }
                }
                mcUniGetMethod = m;
            }
            if (m != null) {
                Object r = m.invoke(fr);
                if (r instanceof Boolean) return ((Boolean) r).booleanValue();
            }
        } catch (Throwable ignored) { }
        return false;
    }

    /**
     * 缓存字段名在不同版本/混淆下不可靠，直接通过 setter 对比找出哪个 boolean 字段是 unicode 开关。
     * 这样读到的 base 值才是真实值，才不会把游戏/材质包设置的 unicode 状态冲掉。
     */
    private java.lang.reflect.Field discoverUnicodeField(Object fr) {
        try {
            java.util.List<java.lang.reflect.Field> bools = new java.util.ArrayList<java.lang.reflect.Field>();
            for (Class<?> c = fr.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
                for (java.lang.reflect.Field f : c.getDeclaredFields()) {
                    if (f.getType() != boolean.class) continue;
                    try {
                        f.setAccessible(true);
                        f.getBoolean(fr);
                        bools.add(f);
                    } catch (Throwable ignored) { }
                }
            }
            if (bools.isEmpty()) return null;
            boolean[] before = new boolean[bools.size()];
            for (int i = 0; i < bools.size(); i++) before[i] = bools.get(i).getBoolean(fr);
            java.lang.reflect.Field found = null;
            for (int pass = 0; pass < 2 && found == null; pass++) {
                boolean value = pass == 0;
                if (!setUnicodeViaMethod(fr, value)) break;
                for (int i = 0; i < bools.size(); i++) {
                    if (bools.get(i).getBoolean(fr) != before[i]) {
                        found = bools.get(i);
                        break;
                    }
                }
            }
            for (int i = 0; i < bools.size(); i++) {
                try { bools.get(i).setBoolean(fr, before[i]); } catch (Throwable ignored) { }
            }
            if (found != null) log("unicode field=" + found.getName());
            return found;
        } catch (Throwable t) {
            return null;
        }
    }

    private boolean setUnicodeViaMethod(Object fr, boolean value) {
        try {
            java.lang.reflect.Method m = mcUniSetMethod;
            if (m == null) {
                for (String n : new String[]{"setUnicodeFlag", "func_78264_a", "a"}) {
                    try {
                        java.lang.reflect.Method cand = fr.getClass().getMethod(n, boolean.class);
                        if (cand.getReturnType() == void.class) { m = cand; break; }
                    } catch (Throwable ignored) { }
                }
                mcUniSetMethod = m;
            }
            if (m != null) { m.invoke(fr, value); return true; }
        } catch (Throwable ignored) { }
        return false;
    }

    private int measureMc(Object fr, String text) {
        try {
            java.lang.reflect.Method m = mcWidthMethod;
            if (m == null) {
                for (String n : new String[]{"getStringWidth", "func_78256_a", "a"}) {
                    try {
                        java.lang.reflect.Method cand = fr.getClass().getMethod(n, String.class);
                        if (cand.getReturnType() == int.class) { m = cand; break; }
                    } catch (Throwable ignored) { }
                }
                mcWidthMethod = m;
            }
            if (m != null) {
                Object r = m.invoke(fr, text);
                if (r instanceof Number) return ((Number) r).intValue();
            }
        } catch (Throwable ignored) { }
        return text.length() * 6;
    }

    private Object mcFontRenderer() throws Exception {
        Object cached = mcFrCache;
        if (cached != null) return cached;
        Object mc = mcInstance;
        if (mc == null) {
            Class<?> mcc = Class.forName("net.minecraft.client.Minecraft");
            for (String mn : new String[]{"getMinecraft", "func_71410_x"}) {
                try {
                    java.lang.reflect.Method m = mcc.getMethod(mn);
                    if (java.lang.reflect.Modifier.isStatic(m.getModifiers())) { mc = m.invoke(null); break; }
                } catch (Throwable ignored) { }
            }
            if (mc == null) {
                for (Field f : mcc.getDeclaredFields()) {
                    if (!java.lang.reflect.Modifier.isStatic(f.getModifiers())) continue;
                    if (!f.getType().getName().equals("net.minecraft.client.Minecraft")) continue;
                    f.setAccessible(true);
                    mc = f.get(null);
                    if (mc != null) break;
                }
            }
        }
        if (mc == null) return null;
        Field fallback = null;
        Object fallbackFr = null;
        for (Class<?> c = mc.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field f : c.getDeclaredFields()) {
                if (!f.getType().getName().endsWith("FontRenderer")) continue;
                f.setAccessible(true);
                Object fr = f.get(mc);
                if (fr == null) continue;
                String n = f.getName();
                if (n.equals("fontRendererObj") || n.equals("field_71466_p")) {
                    mcFrCache = fr;
                    log("font field=" + n);
                    return fr;
                }
                if (fallbackFr == null) {
                    fallback = f;
                    fallbackFr = fr;
                }
            }
        }
        if (fallbackFr != null) {
            mcFrCache = fallbackFr;
            log("font field(fallback)=" + fallback.getName());
            return fallbackFr;
        }
        return null;
    }

    private void setUnicode(Object fr, boolean value) {
        try {
            java.lang.reflect.Field f = mcUnicodeField;
            if (f == null) {
                f = discoverUnicodeField(fr);
                mcUnicodeField = f;
            }
            if (f != null) {
                f.setBoolean(fr, value);
                return;
            }
        } catch (Throwable ignored) { }
        setUnicodeViaMethod(fr, value);
    }

    private void drawMc(Object fr, String s, int x, int y, int color) throws Exception {
        java.lang.reflect.Method m = mcDrawMethod;
        if (m == null) {
            for (java.lang.reflect.Method cand : fr.getClass().getMethods()) {
                String n = cand.getName();
                if (!n.equals("drawString") && !n.equals("drawStringWithShadow")
                        && !n.equals("func_78261_a") && !n.equals("func_78257_a")) continue;
                Class<?>[] p = cand.getParameterTypes();
                if (p.length == 4 && p[0] == String.class && p[1] == int.class && p[2] == int.class && p[3] == int.class) { m = cand; break; }
            }
            if (m == null) {
                for (java.lang.reflect.Method cand : fr.getClass().getMethods()) {
                    Class<?>[] p = cand.getParameterTypes();
                    if (p.length == 4 && p[0] == String.class && p[1] == int.class && p[2] == int.class && p[3] == int.class) { m = cand; break; }
                }
            }
            mcDrawMethod = m;
        }
        if (m == null) throw new NoSuchMethodException("drawString");
        m.invoke(fr, s, x, y, color);
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        fixLunarOptionsButton();
        tickConfigButton();
        handleOpenKey();
        ticks++;
        checkIntro();
        tickIntroExit();
        drainPendingGui();
        if (ticks % 20 == 0) LunarZhConfig.tick();
        if (LunarZhConfig.enabled != lastEnabled) {
            lastEnabled = LunarZhConfig.enabled;
            if (!lastEnabled) {
                restoreEnglish();
            } else {
                injected = false;
                stableChecks = 0;
                log("translation enabled");
            }
        }
        if (!LunarZhConfig.enabled) return;
        Object mgr = manager;
        if (mgr == null) return; // 语言管理器由后台线程发现并重试，主线程不扫 jar
        try {
            if (!injected) {
                // 管理器一就绪就立刻注入，不再等 20 tick 的节拍
                if (apply()) {
                    log("injected (" + mgr.getClass().getName() + ")");
                    injected = true;
                    translationReady = true;
                    stableChecks = 0;
                }
                return;
            }
            if (ticks % 20 != 0) return;
            if (ENABLE_OLD_ATLAS) tickCjk();
            // Lunar 切换语言/重载语言表时会换掉 JsonObject，这里持续盯着，掉了就补回中文
            if (!stillChinese() && apply()) {
                log("re-injected (language table reloaded)");
                stableChecks = 0;
            }
        } catch (Throwable t) {
            if (ticks % 200 == 0) log((injected ? "apply failed: " : "retry: ") + t);
        }
    }

    /** 主菜单/任意界面按快捷键打开设置 */
    // ---------- 启动汉化动画 ----------

    /** 主菜单需要稳定这么多 tick 才算「加载真正结束」，避免加载界面一闪而过时误触发 */
    private static final int INTRO_STABLE_TICKS = 20;
    private boolean introDone;
    private boolean introPending;
    private Object introCandidate;
    private int introStableTicks;

    /**
     * 检测主菜单出现，用一个独立 GuiScreen 播放动画。
     * 不在主菜单上叠画：Lunar 用 mixin 改写了主菜单渲染，Forge 的 DrawScreenEvent 收不到。
     */
    private void checkIntro() {
        if (introDone || introPending) {
            return;
        }
        if (!LunarZhConfig.intro) {
            introDone = true;
            log("intro: disabled");
            return;
        }
        try {
            Object cs = mcCurrentScreen();
            if (cs instanceof LunarZhIntroGui) {
                return;
            }
            if (cs == null) {
                introCandidate = null;
                introStableTicks = 0;
                return;
            }
            String n = cs.getClass().getName();
            if (isIntroExcluded(n)) {
                introCandidate = null;
                introStableTicks = 0;
                return;
            }
            if (cs != introCandidate) {
                introCandidate = cs;
                introStableTicks = 0;
                return;
            }
            introStableTicks++;
            if (introStableTicks < INTRO_STABLE_TICKS) {
                return;
            }
            introPending = true;
            GuiScreen parent = cs instanceof GuiScreen ? (GuiScreen) cs : null;
            log("intro: play over " + n);
            Minecraft.func_71410_x().func_147108_a(new LunarZhIntroGui(parent));
        } catch (Throwable t) {
            introDone = true;
            log("intro failed: " + t);
        }
    }

    /** 播放结束（或被打断）时收尾，保证只播一次 */
    private void tickIntroExit() {
        if (!introPending || introDone) {
            return;
        }
        try {
            Object cs = mcCurrentScreen();
            if (!(cs instanceof LunarZhIntroGui)) {
                if (cs != null) {
                    introDone = true;
                    log("intro: interrupted");
                }
                return;
            }
            LunarZhIntroGui g = (LunarZhIntroGui) cs;
            g.update();
            if (g.expired()) {
                introDone = true;
                log("intro: done");
                Minecraft.func_71410_x().func_147108_a(g.parent());
            }
        } catch (Throwable t) {
            introDone = true;
            log("intro exit failed: " + t);
        }
    }

    private static boolean isIntroExcluded(String n) {
        return n.contains("Loading") || n.contains("Splash") || n.contains("Progress")
                || n.contains("Connecting") || n.contains("Login") || n.contains("LunarZh")
                || n.contains("Resource") || n.contains("Error") || n.contains("Fatal");
    }

    private void handleOpenKey() {
        int key = LunarZhConfig.openKey;
        if (key <= 0) {
            openKeyDown = false;
            return;
        }
        boolean down;
        boolean shift;
        try {
            down = org.lwjgl.input.Keyboard.isKeyDown(key);
            shift = org.lwjgl.input.Keyboard.isKeyDown(org.lwjgl.input.Keyboard.KEY_LSHIFT)
                    || org.lwjgl.input.Keyboard.isKeyDown(org.lwjgl.input.Keyboard.KEY_RSHIFT);
        } catch (Throwable t) {
            return;
        }
        if (down && !openKeyDown) {
            openKeyDown = true;
            Object screen = mcCurrentScreen();
            if (screen != null && screen.getClass().getName().startsWith("lunarzh.")) {
                return;
            }
            GuiScreen parent = (GuiScreen) screen;
            // 菜单里（无世界）按快捷键 -> web 全屏设置；Shift 或 compatGui -> MC 兼容界面；游戏内 -> HomeGui
            boolean inMenu = screen != null && (screen.getClass().getName().startsWith("com.moonsworth.lunar.legacy.wrapper") || screen.getClass().getName().contains("MainMenu"));
            if (!shift && !LunarZhConfig.compatGui && inMenu) {
                log("open compat gui (menu, web beta disabled)");
                Minecraft.func_71410_x().func_147108_a(new LunarZhConfigGui(parent));
            } else if (shift || LunarZhConfig.compatGui) {
                log("open compat gui (shift=" + shift + ")");
                Minecraft.func_71410_x().func_147108_a(new LunarZhConfigGui(parent));
            } else {
                log("open home gui");
                Minecraft.func_71410_x().func_147108_a(new LunarZhHomeGui(parent));
            }
        } else if (!down) {
            openKeyDown = false;
        }
    }

    // ---------- 运行时发现 ----------

    /**
     * 后台线程：反复尝试定位语言管理器，直到成功。
     * 前 5 秒快速重试（Lunar 的服务表此时可能还没建好），之后 3 秒一次，最终 30 秒一次，永不放弃。
     */
    private void discoverLoop() {
        int attempts = 0;
        while (manager == null) {
            boolean ok = discover();
            if (ok) return;
            attempts++;
            long wait = attempts <= 10 ? 500L : (attempts <= 30 ? 3000L : 30000L);
            try {
                Thread.sleep(wait);
            } catch (InterruptedException e) {
                return;
            }
        }
    }

    private synchronized boolean discover() {
        try {
            if (manager != null) return true;
            File jar = locateLunarJar();
            if (jar == null) {
                discoverLog("lunar.jar not found");
                return false;
            }
            if (managerClass == null) {
                String name = scanForToken(jar, LANG_TOKEN);
                if (name == null) {
                    discoverLog("no class with " + LANG_TOKEN);
                    return false;
                }
                managerName = name;
                managerClass = Class.forName(name, false, getClass().getClassLoader());
                log("manager class=" + name);
            }
            // 新版 Lunar：语言管理器等组件由服务注册表（静态 Map<Class, 组件>）统一管理
            Object found = findViaServiceRegistry(jar);
            if (found == null && serviceRegistry == null) {
                // 旧版 Lunar：客户端单例持有语言管理器；jar 里没有服务注册表时才走这条耗时路径
                long now = System.currentTimeMillis();
                if (now - lastLegacyScanAt >= 2000L) {
                    lastLegacyScanAt = now;
                    found = findManagerInstance(jar, managerName, managerClass);
                }
            }
            if (found == null) {
                discoverLog("manager instance not ready");
                return false;
            }
            List<Field> fields = new ArrayList<Field>();
            for (Field f : managerClass.getDeclaredFields()) {
                if (f.getType() == JsonObject.class && !Modifier.isStatic(f.getModifiers())) {
                    f.setAccessible(true);
                    fields.add(f);
                }
            }
            jsonFields = fields;
            manager = found; // volatile 写，主线程读到后能看见上面的 jsonFields
            log("manager=" + managerName + " jsonFields=" + fields.size());
            return true;
        } catch (Throwable t) {
            discoverLog("discover failed: " + t);
            return false;
        }
    }

    /** 发现阶段的日志限频，避免每 0.5 秒刷一行 */
    private void discoverLog(String msg) {
        long now = System.currentTimeMillis();
        if (msg.equals(lastDiscoverLogMsg) && now - lastDiscoverLogAt < 30000L) return;
        lastDiscoverLogMsg = msg;
        lastDiscoverLogAt = now;
        log(msg);
    }

    /** 从服务注册表取语言管理器实例 */
    private Object findViaServiceRegistry(File jar) {
        try {
            if (serviceRegistry == null) {
                serviceRegistry = locateServiceRegistry(jar);
                if (serviceRegistry != null) log("service registry=" + serviceRegistry.describe());
            }
            if (serviceRegistry == null) return null;
            Object v = serviceRegistry.lookup(managerClass);
            if (managerClass.isInstance(v)) {
                log("instance via " + serviceRegistry.describe());
                return v;
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    /**
     * 在管理器类所在包及其上两级包里找服务注册表：
     * 带静态 Map<Class<?>, ?> 字段（或静态 (Class) -> Optional 查询方法）的类。
     */
    private ServiceRegistry locateServiceRegistry(File jar) {
        String pkg = managerClass.getName();
        int dot = pkg.lastIndexOf('.');
        if (dot > 0) pkg = pkg.substring(0, dot);
        ClassLoader cl = managerClass.getClassLoader() != null ? managerClass.getClassLoader() : getClass().getClassLoader();
        for (int depth = 0; depth < 3 && pkg != null && pkg.length() > 0; depth++) {
            String prefix = pkg.replace('.', '/') + "/";
            ServiceRegistry r = scanRegistryInPackage(jar, prefix, cl);
            if (r != null) return r;
            int k = pkg.lastIndexOf('.');
            pkg = k > 0 ? pkg.substring(0, k) : null;
        }
        return null;
    }

    private ServiceRegistry scanRegistryInPackage(File jar, String prefix, ClassLoader cl) {
        ZipFile zip = null;
        try {
            zip = new ZipFile(jar);
            java.util.Enumeration<? extends ZipEntry> en = zip.entries();
            while (en.hasMoreElements()) {
                ZipEntry e = en.nextElement();
                String n = e.getName();
                if (!n.startsWith(prefix) || !n.endsWith(".class")) continue;
                String rest = n.substring(prefix.length());
                if (rest.indexOf('/') >= 0 || rest.indexOf('$') >= 0) continue;
                byte[] bytes = readAll(zip, e);
                final String[] fieldName = {null};
                final String[] methodName = {null};
                try {
                    new org.objectweb.asm.ClassReader(bytes).accept(new org.objectweb.asm.ClassVisitor(org.objectweb.asm.Opcodes.ASM9) {
                        @Override
                        public org.objectweb.asm.FieldVisitor visitField(int access, String name, String desc, String sig, Object value) {
                            if ((access & org.objectweb.asm.Opcodes.ACC_STATIC) != 0
                                    && "Ljava/util/Map;".equals(desc) && sig != null && sig.contains("Ljava/lang/Class<")) {
                                fieldName[0] = name;
                            }
                            return null;
                        }

                        @Override
                        public org.objectweb.asm.MethodVisitor visitMethod(int access, String name, String desc, String sig, String[] ex) {
                            if ((access & org.objectweb.asm.Opcodes.ACC_STATIC) != 0
                                    && "(Ljava/lang/Class;)Ljava/util/Optional;".equals(desc)) {
                                methodName[0] = name;
                            }
                            return null;
                        }
                    }, org.objectweb.asm.ClassReader.SKIP_CODE | org.objectweb.asm.ClassReader.SKIP_DEBUG | org.objectweb.asm.ClassReader.SKIP_FRAMES);
                } catch (Throwable ignored) {
                    continue;
                }
                if (fieldName[0] == null) continue; // 只认带 Map<Class<?>, ?> 注册表的类，避免误选同名签名的普通工具方法
                try {
                    String cn = n.substring(0, n.length() - 6).replace('/', '.');
                    Class<?> c = Class.forName(cn, false, cl);
                    Field field = c.getDeclaredField(fieldName[0]);
                    field.setAccessible(true);
                    Method method = null;
                    if (methodName[0] != null) {
                        try {
                            method = c.getDeclaredMethod(methodName[0], Class.class);
                            method.setAccessible(true);
                        } catch (Throwable ignored) {
                        }
                    }
                    return new ServiceRegistry(field, method);
                } catch (Throwable ignored) {
                }
            }
        } catch (Throwable ignored) {
        } finally {
            if (zip != null) try { zip.close(); } catch (Throwable ignored) {}
        }
        return null;
    }

    /** Lunar 服务注册表：静态 Map<Class<?>, 组件>，新版本用它按类型取语言管理器 */
    private static final class ServiceRegistry {
        private final Field mapField;
        private final Method optionalLookup;

        ServiceRegistry(Field mapField, Method optionalLookup) {
            this.mapField = mapField;
            this.optionalLookup = optionalLookup;
        }

        Object lookup(Class<?> type) {
            if (mapField != null) {
                try {
                    Object map = mapField.get(null);
                    if (map instanceof Map) return ((Map<?, ?>) map).get(type);
                } catch (Throwable ignored) {
                }
            }
            if (optionalLookup != null) {
                try {
                    Object r = optionalLookup.invoke(null, type);
                    if (r instanceof java.util.Optional) return ((java.util.Optional<?>) r).orElse(null);
                } catch (Throwable ignored) {
                }
            }
            return null;
        }

        String describe() {
            if (mapField != null) return mapField.getDeclaringClass().getName() + "." + mapField.getName();
            return optionalLookup.getDeclaringClass().getName() + "." + optionalLookup.getName();
        }
    }

    static File locateLunarJar() {
        String cp = System.getProperty("java.class.path");
        if (cp != null) {
            for (String part : cp.split(File.pathSeparator)) {
                if (part.endsWith("lunar.jar") && new File(part).isFile()) {
                    return new File(part);
                }
            }
        }
        File home = new File(System.getProperty("user.home"), ".lunarclient/offline/multiver/lunar.jar");
        return home.isFile() ? home : null;
    }

    private static String scanForToken(File jar, String token) throws Exception {
        byte[] needle = token.getBytes(StandardCharsets.UTF_8);
        ZipFile zip = new ZipFile(jar);
        try {
            java.util.Enumeration<? extends ZipEntry> en = zip.entries();
            while (en.hasMoreElements()) {
                ZipEntry e = en.nextElement();
                String n = e.getName();
                if (!n.endsWith(".class")) continue;
                if (contains(readAll(zip, e), needle)) {
                    return n.substring(0, n.length() - 6).replace('/', '.');
                }
            }
        } finally {
            zip.close();
        }
        return null;
    }

    private static java.util.List<String> scanPackage(File jar, String prefix) throws Exception {
        java.util.List<String> out = new ArrayList<String>();
        ZipFile zip = new ZipFile(jar);
        try {
            java.util.Enumeration<? extends ZipEntry> en = zip.entries();
            while (en.hasMoreElements()) {
                ZipEntry e = en.nextElement();
                String n = e.getName();
                if (!n.endsWith(".class") || !n.startsWith(prefix) || n.contains("$")) continue;
                out.add(n.substring(0, n.length() - 6).replace('/', '.'));
            }
        } finally {
            zip.close();
        }
        return out;
    }

    private static java.util.List<String> scanAllForToken(File jar, String token, int limit) throws Exception {
        java.util.List<String> out = new ArrayList<String>();
        byte[] needle = token.getBytes(StandardCharsets.UTF_8);
        ZipFile zip = new ZipFile(jar);
        try {
            java.util.Enumeration<? extends ZipEntry> en = zip.entries();
            while (en.hasMoreElements() && out.size() < limit) {
                ZipEntry e = en.nextElement();
                String n = e.getName();
                if (!n.endsWith(".class") || n.contains("$")) continue;
                if (contains(readAll(zip, e), needle)) out.add(n.substring(0, n.length() - 6).replace('/', '.'));
            }
        } finally {
            zip.close();
        }
        return out;
    }

    private static Object findManagerInstance(File jar, String managerName, Class<?> managerClass) throws Exception {
        byte[] needle = managerName.replace('.', '/').getBytes(StandardCharsets.UTF_8);
        List<String> candidates = new ArrayList<String>();
        ZipFile zip = new ZipFile(jar);
        try {
            java.util.Enumeration<? extends ZipEntry> en = zip.entries();
            while (en.hasMoreElements()) {
                ZipEntry e = en.nextElement();
                String n = e.getName();
                if (!n.endsWith(".class") || n.contains("$")) continue;
                if (contains(readAll(zip, e), needle)) {
                    candidates.add(n.substring(0, n.length() - 6).replace('/', '.'));
                }
            }
        } finally {
            zip.close();
        }

        ClassLoader cl = LunarZhMod.class.getClassLoader();
        for (String cn : candidates) {
            if (cn.equals(managerName)) continue;
            try {
                Class<?> c = Class.forName(cn, false, cl);
                Method getMgr = null;
                for (Method m : c.getDeclaredMethods()) {
                    if (!Modifier.isStatic(m.getModifiers()) && m.getParameterTypes().length == 0
                            && m.getReturnType() == managerClass) {
                        getMgr = m;
                        break;
                    }
                }
                if (getMgr == null) continue;
                Method instanceGetter = null;
                for (Method m : c.getDeclaredMethods()) {
                    if (Modifier.isStatic(m.getModifiers()) && m.getParameterTypes().length == 0
                            && m.getReturnType() == c) {
                        instanceGetter = m;
                        break;
                    }
                }
                if (instanceGetter == null) continue;
                instanceGetter.setAccessible(true);
                Object client = instanceGetter.invoke(null);
                if (client == null) continue;
                getMgr.setAccessible(true);
                Object mgr = getMgr.invoke(client);
                if (mgr != null) {
                    log("instance via " + cn + "." + instanceGetter.getName() + " -> " + getMgr.getName());
                    return mgr;
                }
            } catch (Throwable ignored) {
                // 某些类在反射解析签名时会失败，跳过
            }
        }
        return null;
    }

    // ---------- 注入 ----------

    private boolean apply() throws Exception {
        boolean touched = false;
        for (Field f : jsonFields) {
            JsonObject obj = (JsonObject) f.get(manager);
            if (obj == null) continue;
            if (!isChinese(obj) && !englishSnapshots.containsKey(f)) {
                // 注入前先保存英文原文，关闭总开关时能原样恢复
                englishSnapshots.put(f, obj.deepCopy());
                LunarZhTextCatalog.setEnglishSnapshot(obj);
            }
            if (!isChinese(obj)) {
                merge(obj, new JsonParser().parse(chinese.toString()).getAsJsonObject());
                touched = true;
            }
            LunarZhTextCatalog.applyOverrides(obj);
        }
        return touched || allChinese();
    }

    /** 总开关关闭：把英文原文写回语言管理器，保留对象引用，界面下帧即恢复 */
    private void restoreEnglish() {
        if (manager != null) {
            for (Map.Entry<Field, JsonObject> e : englishSnapshots.entrySet()) {
                try {
                    JsonObject cur = (JsonObject) e.getKey().get(manager);
                    if (cur != null) {
                        copyStrings(cur, e.getValue());
                    }
                } catch (Throwable ignored) {
                }
            }
        }
        injected = false;
        stableChecks = 0;
        log("translation disabled, English restored");
    }

    private static void copyStrings(JsonObject dst, JsonObject src) {
        for (Map.Entry<String, JsonElement> e : src.entrySet()) {
            JsonElement v = e.getValue();
            if (v.isJsonObject()) {
                JsonElement d = dst.get(e.getKey());
                if (d != null && d.isJsonObject()) {
                    copyStrings(d.getAsJsonObject(), v.getAsJsonObject());
                }
            } else if (v.isJsonPrimitive()) {
                dst.add(e.getKey(), v);
            }
        }
    }

    /** 自定义文本修改后立即写回语言表 */
    public static void applyOverridesNow() {
        LunarZhMod inst = INSTANCE;
        if (inst == null || inst.manager == null || !LunarZhConfig.enabled) {
            return;
        }
        for (Field f : inst.jsonFields) {
            try {
                JsonObject obj = (JsonObject) f.get(inst.manager);
                if (obj != null) {
                    LunarZhTextCatalog.applyOverrides(obj);
                }
            } catch (Throwable ignored) {
            }
        }
        log("text overrides applied");
    }

    /** 网页 UI 译文覆盖：把最新的覆盖表推给已经打开的浏览器 */
    public static void refreshWebOverrides() {
        LunarZhMod inst = INSTANCE;
        if (inst == null || !LunarZhConfig.enabled) {
            return;
        }
        try {
            String json = LunarZhTextCatalog.webOverridesJson();
            for (Object browser : inst.findBrowsers()) {
                inst.evalString(browser, "window.__lczhWebOverrides=" + json
                        + ";if(window.__lczhApplyOverrides)window.__lczhApplyOverrides();if(window.__lczhRescan)window.__lczhRescan();");
            }
        } catch (Throwable ignored) {
        }
    }

    /**
     * 自定义译文保存后让网页 UI 立即重新加载：
     * 页面会重新从语言管理器读取最新译文，随后注入循环会重新跑 i18n.js 和覆盖表。
     * 游戏内的 CFont 界面在下一次打开对应界面时生效。
     */
    public static void refreshLanguageUi() {
        LunarZhMod inst = INSTANCE;
        if (inst == null || !LunarZhConfig.enabled) {
            return;
        }
        int reloaded = 0;
        try {
            for (Object browser : inst.findBrowsers()) {
                try {
                    browser.getClass().getMethod("reload").invoke(browser);
                    reloaded++;
                } catch (Throwable t) {
                    log("browser reload failed: " + t);
                }
            }
            if (reloaded > 0) {
                inst.jsInjected = false;
                inst.lastBrowserId = 0;
                inst.lastScreenLogged = null;
                webForceTicks = 60;
                log("language ui reloaded (" + reloaded + " browser)");
            }
        } catch (Throwable t) {
            log("language ui reload failed: " + t);
        }
    }

    public static String[] referenceLines() {
        Method m = bridgeReference;
        if (m == null) {
            return new String[0];
        }
        try {
            Object r = m.invoke(null);
            return r instanceof String[] ? (String[]) r : new String[0];
        } catch (Throwable t) {
            return new String[0];
        }
    }

    private boolean stillChinese() {
        try {
            return allChinese();
        } catch (Throwable t) {
            return false;
        }
    }

    private boolean allChinese() {
        for (Field f : jsonFields) {
            try {
                JsonObject obj = (JsonObject) f.get(manager);
                if (obj == null || obj.size() == 0) continue;
                if (!isChinese(obj)) return false;
            } catch (Throwable t) {
                return false;
            }
        }
        return true;
    }

    private static boolean isChinese(JsonObject obj) {
        JsonElement lang = obj.get("language");
        return lang != null && "简体中文".equals(lang.getAsString());
    }

    private void pushIfPossible() {
        // 老版本有一个显式的“刷新到 web GUI”的方法；新版本靠 osr 状态对象持有同一引用，不需要。
        // 这里尽量找一下：public、无参、返回 void、且不是 init/load 之类（名字未知，只尝试一次）
        try {
            for (Method m : manager.getClass().getMethods()) {
                if (m.getParameterTypes().length != 0 || m.getReturnType() != void.class) continue;
                String n = m.getName();
                if (n.length() <= 3 && n.equals(n.toUpperCase())) continue;
                // 跳过明显的加载方法
                if (n.equalsIgnoreCase("init")) continue;
                m.invoke(manager);
            }
        } catch (Throwable ignored) {
        }
    }

    private static void merge(JsonObject target, JsonObject src) {
        for (Map.Entry<String, JsonElement> e : src.entrySet()) {
            JsonElement cur = target.get(e.getKey());
            if (cur != null && cur.isJsonObject() && e.getValue().isJsonObject()) {
                merge(cur.getAsJsonObject(), e.getValue().getAsJsonObject());
            } else {
                target.add(e.getKey(), e.getValue());
            }
        }
    }

    private static byte[] readAll(ZipFile zip, ZipEntry e) throws Exception {
        return readAll(zip.getInputStream(e));
    }

    private static byte[] readAll(InputStream in) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream(4096);
        byte[] buf = new byte[4096];
        int n;
        while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
        in.close();
        return out.toByteArray();
    }

    private static boolean contains(byte[] hay, byte[] needle) {
        outer:
        for (int i = 0; i + needle.length <= hay.length; i++) {
            for (int j = 0; j < needle.length; j++) {
                if (hay[i + j] != needle[j]) continue outer;
            }
            return true;
        }
        return false;
    }

    static void log(String msg) {
        System.out.println("[LunarZh] " + msg);
    }

    // ===================== CJK CFont patch (legacy Java mod menu) =====================
    private boolean cjkStarted, cjkFinished;
    private java.util.List<Object> cjkQueue;
    private java.util.Set<Object> cjkSeen;
    private int cjkDone;
    private static Class<?> cjkBase;
    private Class<?> cjkGlyph, cjkAtlasCls, cjkScaled, cjkLocCls, fontRegistryCls;
    private Object cjkAtlas;
    private java.lang.reflect.Method cjkUpload, cjkUv;
    private java.util.TreeSet<Integer> cjkChars;
    private java.lang.reflect.Field cjkX, cjkY;
    private Object cjkBlank;
    private java.awt.image.BufferedImage cjkCanvas;
    private Object mcInstance, texManager;
    private Class<?> textureUtilCls;
    /** 已打过补丁的字体：{inst, glyphFields, locEntries, pixels, height, big} */
    private final java.util.List<Object[]> cjkPatched = new ArrayList<Object[]>();

    private boolean hasBridgeTexture(Object tm) {
        try {
            for (Method t : tm.getClass().getMethods())
                if (t.getName().equals("bridge$getTexture") && t.getParameterTypes().length == 1) return true;
        } catch (Throwable ignored) { }
        return false;
    }

    /** 优先拿 Lunar 自己的纹理管理器：只有它认得 Lunar 的 Loc，MC 的 TextureManager 拿到的不是同一张纹理 */
    private void tryLunarTextureManager() {
        try {
            Class<?> aP = null;
            for (Class<?> c : loadedClasses()) {
                if (c.getName().equals("com.moonsworth.lunar.client.util.aP")) { aP = c; break; }
            }
            if (aP == null) {
                try { aP = Class.forName("com.moonsworth.lunar.client.util.aP"); } catch (Throwable ignored) { }
            }
            if (aP == null) return;
            Object loader = null;
            for (String mn : new String[]{"cri", "getInstance"}) {
                try { loader = aP.getMethod(mn).invoke(null); if (loader != null) break; } catch (Throwable ignored) { }
            }
            if (loader == null) return;
            for (Method m : loader.getClass().getMethods()) {
                if (m.getParameterTypes().length != 0 || !m.getName().equals("bridge$getTextureManager")) continue;
                Object tm = m.invoke(loader);
                if (tm == null) continue;
                boolean ok = false;
                for (Method t : tm.getClass().getMethods()) {
                    if (t.getName().equals("bridge$getTexture") && t.getParameterTypes().length == 1) { ok = true; break; }
                }
                if (!ok) continue;
                if (tm != texManager) {
                    texManager = tm;
                    log("cjk tm: lunar " + tm.getClass().getName());
                }
                return;
            }
        } catch (Throwable t) {
            if ((ticks % 600) == 0) log("cjk tm lunar err: " + t);
        }
    }

    /** TM 没找到时的兜底：从已加载类里抓 net.minecraft.client.Minecraft，直接取纹理管理器 */
    private void tryDirectTextureManager() {
        Class<?> mcCls = null;
        int mcn = 0;
        for (Class<?> c : loadedClasses()) {
            String n = c.getName();
            if (n.startsWith("net.minecraft.")) mcn++;
            if (mcCls == null && (n.equals("net.minecraft.client.Minecraft") || n.endsWith(".Minecraft"))) mcCls = c;
        }
        if (mcCls == null) {
            for (ClassLoader cl : new ClassLoader[]{Thread.currentThread().getContextClassLoader(), getClass().getClassLoader(), ClassLoader.getSystemClassLoader()}) {
                if (cl == null) continue;
                try { mcCls = Class.forName("net.minecraft.client.Minecraft", false, cl); break; } catch (Throwable ignored) { }
            }
        }
        if ((ticks % 600) == 0) log("cjk mc probe: loaded=" + mcn + " mcCls=" + (mcCls == null ? "null" : mcCls.getName()));
        if (mcCls == null) return;
        Object mc = null;
        for (String mn : new String[]{"getMinecraft", "func_71410_x"}) {
            try {
                mc = mcCls.getMethod(mn).invoke(null);
                if (mc != null) break;
            } catch (Throwable ignored) { }
        }
        if (mc == null) {
            for (Field f : mcCls.getDeclaredFields()) {
                if (!Modifier.isStatic(f.getModifiers()) || f.getType() != mcCls) continue;
                try {
                    f.setAccessible(true);
                    Object v = f.get(null);
                    if (v != null) { mc = v; break; }
                } catch (Throwable ignored) { }
            }
        }
        if (mc == null) return;
        mcInstance = mc;
        for (String n : new String[]{"getTextureManager", "func_110434_K"}) {
            try {
                Object tm = mcCls.getMethod(n).invoke(mc);
                if (tm != null && tm.getClass().getName().contains("TextureManager")) {
                    texManager = tm;
                    log("cjk mc: direct tm=" + tm.getClass().getName());
                    return;
                }
            } catch (Throwable ignored) { }
        }
        // 再兜一层：MC 里类型名带 TextureManager 的实例字段
        for (Field f : mcCls.getDeclaredFields()) {
            String t = f.getType().getName();
            if (!t.contains("TextureManager") && !t.endsWith(".T")) continue;
            try {
                f.setAccessible(true);
                Object v = f.get(mc);
                if (v != null && v.getClass().getName().contains("TextureManager")) {
                    texManager = v;
                    log("cjk mc: direct tm field=" + v.getClass().getName());
                    return;
                }
            } catch (Throwable ignored) { }
        }
    }

    private void tickCjk() {
        if (!cjkStarted) {
            cjkStarted = true;
            try {
                initCjk();
            } catch (Throwable t) {
                log("cjk init failed: " + t);
                t.printStackTrace(System.out);
                cjkFinished = true;
                return;
            }
        }
        if ((ticks % (cjkQueue.isEmpty() ? 100 : 20)) == 0) discoverFonts();
        if ((ticks % 100) == 0 && (texManager == null || !hasBridgeTexture(texManager))) tryLunarTextureManager();
        if (texManager == null && (ticks % 100) == 0) tryDirectTextureManager();
        Object scr = mcCurrentScreen();
        String sn = scr == null ? null : scr.getClass().getName();
        if (sn != null && !sn.equals(lastRefreshScreen)) { lastRefreshScreen = sn; forceRefresh = true; }
        if ((ticks % 20) == 0) revalidateCjk();
        if (cjkQueue.isEmpty()) return;
        Object inst = cjkQueue.remove(0);
        try {
            if (patchCjkInstance(inst)) {
                cjkDone++;
            } else {
                // 字体纹理还没建好，下个 tick 再试
                cjkQueue.add(inst);
                if ((ticks % 400) == 0) log("cjk wait: pending=" + cjkQueue.size() + " done=" + cjkDone + " tm=" + (texManager == null ? "null" : "ok"));
            }
        } catch (Throwable t) {
            log("cjk patch err: " + t);
            t.printStackTrace(System.out);
            cjkQueue.add(inst);
        }
    }

    /** CFont 实例是懒加载的，菜单打开后才会创建，需要持续扫描 */
    private void discoverFonts() {
        if (cjkQueue == null || cjkSeen == null) return;
        int found = 0;
        if (fontRegistryCls != null) {
            for (java.lang.reflect.Field f : loadedClassesFields(fontRegistryCls)) {
                if (!java.lang.reflect.Modifier.isStatic(f.getModifiers())) continue;
                if (!cjkBase.isAssignableFrom(f.getType())) continue;
                try {
                    f.setAccessible(true);
                    Object v = f.get(null);
                    if (addFont(v)) {
                        found++;
                        log("cjk discovered font " + System.identityHashCode(v) + " via " + f.getName());
                    }
                } catch (Throwable ignored) {
                }
            }
        }
        if ((ticks % 600) == 0) log("cjk scan: registry=" + (fontRegistryCls == null ? "null" : "ok") + " found=" + found + " pending=" + cjkQueue.size() + " done=" + cjkDone);
    }

    private boolean addFont(Object v) {
        if (v == null || !cjkSeen.add(v)) return false;
        cjkQueue.add(v);
        return true;
    }

    private java.util.List<java.lang.reflect.Field> loadedClassesFields(Class<?> t) {
        java.util.List<java.lang.reflect.Field> fs = new ArrayList<java.lang.reflect.Field>();
        for (Class<?> c = t; c != null && c != Object.class; c = c.getSuperclass())
            for (java.lang.reflect.Field f : c.getDeclaredFields()) fs.add(f);
        return fs;
    }

    private boolean tryTextureManager(Object mc) {
        try {
            java.lang.reflect.Method m = mc.getClass().getMethod("bridge$getTextureManager");
            m.setAccessible(true);
            Object tm = m.invoke(mc);
            if (tm == null) return false;
            if (!hasLoadTexture(tm.getClass())) {
                log("cjk mc: reject tm " + tm.getClass().getName());
                int n = 0;
                for (java.lang.reflect.Method mm : tm.getClass().getDeclaredMethods()) {
                    if (n >= 18) break;
                    Class<?>[] pp = mm.getParameterTypes();
                    if (mm.getName().startsWith("bridge$") || pp.length == 2) {
                        StringBuilder sb = new StringBuilder("cjk tm sig: " + mm.getName() + "(");
                        for (int i = 0; i < pp.length; i++) sb.append(i > 0 ? "," : "").append(pp[i].getSimpleName());
                        sb.append(") -> ").append(mm.getReturnType().getSimpleName());
                        log(sb.toString());
                        n++;
                    }
                }
                return false;
            }
            texManager = tm;
            log("cjk mc: " + mc.getClass().getName() + " tm=" + tm.getClass().getName());
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private boolean hasLoadTexture(Class<?> t) {
        if (t == null || t == void.class) return false;
        for (java.lang.reflect.Method m : t.getMethods()) {
            Class<?>[] p = m.getParameterTypes();
            if (p.length == 2 && (cjkLocCls != null ? p[0] == cjkLocCls : p[1].getSimpleName().startsWith("OHHHHOC"))) return true;
        }
        return false;
    }

    private void initCjk() throws Exception {
        ClassLoader cl = getClass().getClassLoader();
        File jar = locateLunarJar();
        cjkBase = Class.forName(scanForToken(jar, "-cfont_default-"), false, cl);
        log("cjk stage: base=" + cjkBase.getName());
        for (Class<?> inner : cjkBase.getDeclaredClasses()) {
            try {
                java.lang.reflect.Field w = inner.getField("width");
                if (w.getType() == int.class) cjkGlyph = inner;
            } catch (NoSuchFieldException ignored) {
            }
            for (java.lang.reflect.Field f : inner.getDeclaredFields()) {
                if (f.getType() == boolean.class && f.getName().equals("uploaded")) cjkScaled = inner;
            }
        }
        cjkAtlasCls = Class.forName(scanForToken(jar, "Failed to load font"), false, cl);
        String regName = scanForToken(jar, "fonts/roboto-bold.ttf");
        if (regName != null) {
            fontRegistryCls = Class.forName(regName, false, cl);
            log("cjk stage: registry=" + fontRegistryCls.getName());
        }
        for (java.lang.reflect.Method m : cjkAtlasCls.getDeclaredMethods()) {
            if (java.lang.reflect.Modifier.isStatic(m.getModifiers()) && m.getParameterTypes().length == 0
                    && m.getReturnType() == cjkAtlasCls) {
                m.setAccessible(true);
                cjkAtlas = m.invoke(null);
            }
        }
        for (java.lang.reflect.Method m : cjkAtlasCls.getDeclaredMethods()) {
            Class<?>[] p = m.getParameterTypes();
            if (p.length == 1 && p[0] == java.lang.reflect.Array.newInstance(cjkGlyph, 0).getClass()) {
                m.setAccessible(true);
                cjkUv = m;
            }
        }
        if (cjkGlyph == null || cjkAtlas == null || cjkUv == null)
            throw new IllegalStateException("font structure not resolved glyph=" + cjkGlyph + " atlas=" + cjkAtlas + " uv=" + cjkUv);
        // 资源路径类型（ResourceLocation）：找带 bridge$getPath 的字段
        for (Class<?> t = cjkBase; t != null && t != Object.class; t = t.getSuperclass()) {
            for (java.lang.reflect.Field f : t.getDeclaredFields()) {
                if (hasPath(f.getType())) { cjkLocCls = f.getType(); break; }
            }
            if (cjkLocCls != null) break;
        }
        resolveXY();
        log("cjk stage: xy resolved");
        // Minecraft 单例 / 纹理管理器：找“有 bridge$getTextureManager 的类型”，再从静态字段/静态方法取实例
        java.util.List<Class<?>> mcTypes = new ArrayList<Class<?>>();
        for (Class<?> c : loadedClasses()) {
            if (c.getName().startsWith("java.") || c.getName().startsWith("javax.")) continue;
            try {
                c.getMethod("bridge$getTextureManager");
                mcTypes.add(c);
            } catch (Throwable ignored) {
            }
        }
        log("cjk mc: types=" + mcTypes.size());
        for (Class<?> mt : mcTypes) {
            for (java.lang.reflect.Field f : loadedClassesFields(mt)) {
                if (!java.lang.reflect.Modifier.isStatic(f.getModifiers()) || f.getType() != mt) continue;
                try {
                    f.setAccessible(true);
                    Object v = f.get(null);
                    if (v != null && tryTextureManager(v)) { mcInstance = v; break; }
                } catch (Throwable ignored) {
                }
            }
            if (texManager != null) break;
            for (java.lang.reflect.Method m : mt.getDeclaredMethods()) {
                if (!java.lang.reflect.Modifier.isStatic(m.getModifiers())) continue;
                if (m.getParameterTypes().length != 0 || m.getReturnType() != mt) continue;
                try {
                    m.setAccessible(true);
                    Object v = m.invoke(null);
                    if (v != null && tryTextureManager(v)) { mcInstance = v; break; }
                } catch (Throwable ignored) {
                }
            }
            if (texManager != null) break;
        }
        if (texManager == null) {
            // 回退：Forge 的 FMLClientHandler.getClient() 拿 Minecraft 实例，再按返回类型找 TextureManager
            try {
                Object fmc = Class.forName("cpw.mods.fml.client.FMLClientHandler").getMethod("getClient").invoke(null);
                if (fmc != null) {
                    mcInstance = fmc;
                    log("cjk mc: fml client=" + fmc.getClass().getName());
                    for (java.lang.reflect.Method m : fmc.getClass().getMethods()) {
                        if (m.getParameterTypes().length != 0) continue;
                        if (!hasLoadTexture(m.getReturnType())) continue;
                        try {
                            m.setAccessible(true);
                            Object tm = m.invoke(fmc);
                            if (tm != null) { texManager = tm; break; }
                        } catch (Throwable ignored) {
                        }
                    }
                }
            } catch (Throwable t) {
                log("cjk mc: fml fallback err " + t);
            }
        }
        if (texManager == null) {
            // 回退 1.5：Lunar 的 Minecraft 类在 client/util 下，按“访问方法名”精确调用
            try {
                java.util.List<String> utils = scanPackage(jar, "com/moonsworth/lunar/client/util/");
                log("cjk mc: util classes=" + utils.size());
                for (String cn : utils) {
                    Class<?> c;
                    try {
                        c = Class.forName(cn, false, cl);
                    } catch (Throwable skip) {
                        continue;
                    }
                    java.lang.reflect.Method[] methods;
                    try {
                        methods = c.getDeclaredMethods();
                    } catch (Throwable skip) {
                        continue;
                    }
                    for (java.lang.reflect.Method m : methods) {
                        if (!m.getName().equals("IHOCOCHRIIOHHRHHIIOOHORCOOHOII")) continue;
                        if (!java.lang.reflect.Modifier.isStatic(m.getModifiers()) || m.getParameterTypes().length != 0) continue;
                        try {
                            m.setAccessible(true);
                            Object mc = m.invoke(null);
                            if (mc != null && tryTextureManager(mc)) break;
                        } catch (Throwable ignored) {
                        }
                    }
                    if (texManager != null) break;
                }
            } catch (Throwable t) {
                log("cjk mc: util scan err " + t);
            }
        }
        if (texManager == null) {
            // 回退 2：按“Minecraft 单例访问方法名”的常量池字符串扫类，再反射过滤
            try {
                java.util.List<String> cand = scanAllForToken(jar, "IHOCOCHRIIOHHRHHIIOOHORCOOHOII", 600);
                java.util.List<String> ordered = new ArrayList<String>();
                for (String cn : cand) if (cn.contains(".util.")) ordered.add(cn);
                for (String cn : cand) if (!cn.contains(".util.") && !cn.startsWith("net.minecraft.")) ordered.add(cn);
                log("cjk mc: token candidates=" + ordered.size());
                for (String cn : ordered) {
                    Class<?> c = Class.forName(cn, false, cl);
                    for (java.lang.reflect.Method m : c.getDeclaredMethods()) {
                        if (!java.lang.reflect.Modifier.isStatic(m.getModifiers())) continue;
                        if (m.getParameterTypes().length != 0) continue;
                        Class<?> rt = m.getReturnType();
                        if (rt == void.class || rt.isPrimitive()) continue;
                        try { rt.getMethod("bridge$getTextureManager"); } catch (Throwable t) { continue; }
                        try {
                            m.setAccessible(true);
                            Object mc = m.invoke(null);
                            if (mc != null && tryTextureManager(mc)) break;
                        } catch (Throwable ignored) {
                        }
                    }
                    if (texManager != null) break;
                }
            } catch (Throwable t) {
                log("cjk mc: token scan err " + t);
            }
        }
        if (texManager == null) log("cjk mc unavailable");
        else {
            log("cjk mc: tm=" + texManager.getClass().getName());
            int shown = 0;
            for (java.lang.reflect.Method m : texManager.getClass().getDeclaredMethods()) {
                Class<?>[] p = m.getParameterTypes();
                if (p.length == 2 && p[0] == cjkLocCls && shown < 12) {
                    log("cjk tm method: " + m.getName() + "(" + p[0].getSimpleName() + "," + p[1].getSimpleName() + ") -> " + m.getReturnType().getSimpleName());
                    shown++;
                }
            }
        }
        log("cjk stage: loc=" + (cjkLocCls == null ? "null" : cjkLocCls.getName()));
        // CJK 字符集
        cjkChars = new java.util.TreeSet<Integer>();
        scanChars(chinese);
        cjkBlank = newGlyph(8, 0, 0, 0);
        // 收集已存在的 CFont 实例
        cjkQueue = new ArrayList<Object>();
        cjkSeen = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<Object, Boolean>());
        discoverFonts();
        log("cjk stage: queue=" + cjkQueue.size());
        log("cjk init: glyphs=" + cjkChars.size() + " fonts=" + cjkQueue.size() + " loaded=" + loadedClasses().size());
    }

    private void scanChars(com.google.gson.JsonElement el) {
        if (el == null) return;
        if (el.isJsonObject()) {
            for (java.util.Map.Entry<String, com.google.gson.JsonElement> e : el.getAsJsonObject().entrySet())
                scanChars(e.getValue());
        } else if (el.isJsonArray()) {
            for (com.google.gson.JsonElement e : el.getAsJsonArray()) scanChars(e);
        } else if (el.isJsonPrimitive()) {
            String s = el.getAsString();
            for (int i = 0; i < s.length(); i++) {
                char c = s.charAt(i);
                if (c >= 256) cjkChars.add((int) c);
            }
        }
    }

    private Object newGlyph(int w, int h, int x, int y) throws Exception {
        Object g = cjkGlyph.getDeclaredConstructor().newInstance();
        cjkGlyph.getField("width").setInt(g, w);
        cjkGlyph.getField("height").setInt(g, h);
        cjkX.setInt(g, x);
        cjkY.setInt(g, y);
        return g;
    }

    private void resolveXY() throws Exception {
        java.lang.reflect.Field[] ints = new java.lang.reflect.Field[2];
        int k = 0;
        for (java.lang.reflect.Field f : cjkGlyph.getDeclaredFields()) {
            if (f.getType() == int.class && !f.getName().equals("width") && !f.getName().equals("height")) {
                f.setAccessible(true);
                if (k < 2) ints[k++] = f;
            }
        }
        if (k < 2) throw new IllegalStateException("glyph x/y fields not found");
        Object probe = cjkGlyph.getDeclaredConstructor().newInstance();
        cjkGlyph.getField("width").setInt(probe, 10);
        cjkGlyph.getField("height").setInt(probe, 10);
        ints[0].setInt(probe, 100);
        ints[1].setInt(probe, 200);
        Object arr = java.lang.reflect.Array.newInstance(cjkGlyph, 1);
        java.lang.reflect.Array.set(arr, 0, probe);
        cjkUv.invoke(cjkAtlas, arr);
        float target = 100f / 1048f;
        boolean firstIsX = false;
        for (java.lang.reflect.Field f : cjkGlyph.getDeclaredFields()) {
            if (f.getType() != float.class) continue;
            f.setAccessible(true);
            if (Math.abs(f.getFloat(probe) - target) < 1e-4) firstIsX = true;
        }
        if (!firstIsX) {
            ints[0].setInt(probe, 200);
            ints[1].setInt(probe, 100);
            cjkUv.invoke(cjkAtlas, arr);
            float target2 = 200f / 1048f;
            for (java.lang.reflect.Field f : cjkGlyph.getDeclaredFields()) {
                if (f.getType() != float.class) continue;
                f.setAccessible(true);
                if (Math.abs(f.getFloat(probe) - target2) < 1e-4) firstIsX = true;
            }
        }
        cjkX = firstIsX ? ints[0] : ints[1];
        cjkY = firstIsX ? ints[1] : ints[0];
    }

    private boolean patchCjkInstance(Object inst) throws Exception {
        Class<?> c = inst.getClass();
        java.awt.Font font = null;
        for (Class<?> t = c; t != null && t != Object.class; t = t.getSuperclass()) {
            for (java.lang.reflect.Field f : t.getDeclaredFields()) {
                if (f.getType() == java.awt.Font.class) {
                    f.setAccessible(true);
                    font = (java.awt.Font) f.get(inst);
                    if (font != null) break;
                }
            }
            if (font != null) break;
        }
        if (font == null) {
            // 触发字体懒加载
            for (java.lang.reflect.Method m : cjkBase.getDeclaredMethods()) {
                if (m.getParameterTypes().length == 0 && m.getReturnType() == boolean.class) {
                    try { m.setAccessible(true); m.invoke(inst); } catch (Throwable ignored) { }
                }
            }
            for (Class<?> t = c; t != null && t != Object.class; t = t.getSuperclass()) {
                for (java.lang.reflect.Field f : t.getDeclaredFields()) {
                    if (f.getType() == java.awt.Font.class) {
                        f.setAccessible(true);
                        font = (java.awt.Font) f.get(inst);
                        if (font != null) break;
                    }
                }
                if (font != null) break;
            }
        }
        if (font == null) return false;
        Class<?> glyphArr = java.lang.reflect.Array.newInstance(cjkGlyph, 0).getClass();
        java.util.List<java.lang.reflect.Field> locFields = new ArrayList<java.lang.reflect.Field>();
        java.util.List<java.lang.reflect.Field> glyphFields = new ArrayList<java.lang.reflect.Field>();
        for (Class<?> t = c; t != null && t != Object.class; t = t.getSuperclass()) {
            for (java.lang.reflect.Field f : t.getDeclaredFields()) {
                if (f.getType() == glyphArr) glyphFields.add(f);
                else if (hasPath(f.getType())) locFields.add(f);
            }
        }
        if (glyphFields.isEmpty() || locFields.isEmpty()) return false;
        scaledFontPrep(inst, font);
        // 先确认这个字体已经有可写的纹理对象，否则不要白烘焙图集（会刷屏且卡顿）
        java.util.List<Object[]> pendingLocs = new ArrayList<Object[]>();
        int haveTex = 0;
        for (java.lang.reflect.Field lf : locFields) {
            lf.setAccessible(true);
            Object loc = lf.get(inst);
            if (loc == null) continue;
            String path;
            try { path = (String) loc.getClass().getMethod("bridge$getPath").invoke(loc); } catch (Throwable t) { continue; }
            if (path == null || !path.contains("-cfont_")) continue;
            Object tex = textureOf(loc);
            if (tex != null) haveTex++;
            pendingLocs.add(new Object[]{loc, path});
        }
        if (pendingLocs.isEmpty()) return false;
        // 四个变体（regular/bold/italic/italic_bold）必须都有纹理再换字形表：
        // 只要有一个还没建好就等，否则 A 的 UV 配 B 的纹理，那个样式会整片空白（卡片标题就是粗体）
        for (Object[] pe : pendingLocs) if (textureOf(pe[0]) == null) return false;
        String key = font.getFontName() + "|" + font.getStyle() + "|" + String.format(java.util.Locale.ROOT, "%.1f", font.getSize2D());
        Object[] atlas = atlasCache.get(key);
        if (atlas == null) {
            atlas = buildAtlas(font);
            atlasCache.put(key, atlas);
        }
        int[] pixels = (int[]) atlas[0];
        int height = (Integer) atlas[1];
        Object big = atlas[2];
        int ok = 0, fail = 0;
        java.util.List<Object[]> locEntries = new ArrayList<Object[]>();
        for (Object[] pe : pendingLocs) {
            Object loc = pe[0];
            boolean uploaded = uploadPixels(loc, (int[]) pixels, height);
            if (!uploaded) { fail++; continue; }
            locEntries.add(new Object[]{loc, glIdOf(textureOf(loc)), pe[1], ticks});
            ok++;
        }
        if (fail > 0) {
            if ((ticks % 400) == 0) log("cjk upload pending: " + fail + " locs tex=" + (texManager == null ? "no-tm" : "wait"));
            return false;
        }
        for (java.lang.reflect.Field gf : glyphFields) {
            gf.setAccessible(true);
            gf.set(inst, big);
        }
        if (ok > 0) {
            synchronized (cjkPatched) {
                for (int i = 0; i < cjkPatched.size(); i++) {
                    if (cjkPatched.get(i)[0] == inst) { cjkPatched.remove(i); break; }
                }
                cjkPatched.add(new Object[]{inst, glyphFields, locEntries, pixels, height, big});
            }
            log("cjk font " + System.identityHashCode(inst) + " variants=" + ok + " key=" + key);
        }
        return ok > 0;
    }

    private boolean scaledFontLogged;

    /**
     * v2.23.22-2648 起，字体在 GUI scale>=2 时会用同一份字形表另烘一张 -x2/-x3/-x4 放大图集。
     * 放大烘焙取的是 eqs 里登记的 AWT 字体；不换成带 CJK 的字体，放大页里中文就全是空白。
     * 只换 eqs 里每个 -cfont_ 位置对应的字体，不动 eqv（动了会短路 bBk，纹理根本不建）。
     */
    private void scaledFontPrep(Object inst, java.awt.Font orig) {
        try {
            Class<?> c = inst.getClass();
            Field eqsF = null;
            for (Class<?> t = c; t != null && t != Object.class; t = t.getSuperclass()) {
                for (Field f : t.getDeclaredFields()) {
                    if (java.util.Map.class.isAssignableFrom(f.getType())) { eqsF = f; break; }
                }
                if (eqsF != null) break;
            }
            if (eqsF == null) return;
            java.awt.Font cjf = cjkAwt(orig);
            if (cjf == orig) return;
            eqsF.setAccessible(true);
            Object om = eqsF.get(inst);
            if (!(om instanceof java.util.Map)) return;
            java.util.Map m = (java.util.Map) om;
            int n = 0;
            for (Object k : new ArrayList<Object>(m.keySet())) {
                try {
                    String p = (String) k.getClass().getMethod("bridge$getPath").invoke(k);
                    if (p != null && p.contains("-cfont_")) { m.put(k, cjf); n++; }
                } catch (Throwable ignored) { }
            }
            if (!scaledFontLogged) {
                scaledFontLogged = true;
                log("cjk scaled font: " + cjf.getFontName() + " -> " + orig.getFontName() + " sz=" + orig.getSize2D() + " locs=" + n + " map=" + m.size());
            }
        } catch (Throwable t) {
            if (!scaledFontLogged) { scaledFontLogged = true; log("cjk scaled font err: " + t); }
        }
    }

    /** bBk 是懒加载：等它把 eqv 填好之后，再把这套放大页要用的字体换掉 */
    private void refreshScaledFont(Object inst) {
        for (Class<?> t = inst.getClass(); t != null && t != Object.class; t = t.getSuperclass()) {
            for (Field f : t.getDeclaredFields()) {
                if (f.getType() != java.awt.Font.class) continue;
                try {
                    f.setAccessible(true);
                    Object v = f.get(inst);
                    if (v instanceof java.awt.Font) { scaledFontPrep(inst, (java.awt.Font) v); return; }
                } catch (Throwable ignored) { }
            }
        }
    }

    /** 字体图集/字形表被引擎重建时自动补回去（异步烘焙、资源重载都会导致回退） */
    private void revalidateCjk() {
        boolean refresh = forceRefresh || ((ticks % 200) == 0 && mcCurrentScreen() != null);
        forceRefresh = false;
        int refreshed = 0;
        java.util.List<Object[]> snapshot;
        synchronized (cjkPatched) { snapshot = new ArrayList<Object[]>(cjkPatched); }
        for (Object[] e : snapshot) {
            Object inst = e[0];
            try { refreshScaledFont(inst); } catch (Throwable ignored) { }
            @SuppressWarnings("unchecked")
            java.util.List<java.lang.reflect.Field> gfs = (java.util.List<java.lang.reflect.Field>) e[1];
            @SuppressWarnings("unchecked")
            java.util.List<Object[]> locs = (java.util.List<Object[]>) e[2];
            int[] pixels = (int[]) e[3];
            int height = (Integer) e[4];
            Object big = e[5];
            boolean rearm = false;
            for (java.lang.reflect.Field gf : gfs) {
                try {
                    gf.setAccessible(true);
                    Object arr = gf.get(inst);
                    if (arr == null || java.lang.reflect.Array.getLength(arr) != 65536) { rearm = true; break; }
                } catch (Throwable ignored) { }
            }
            if (rearm) {
                for (java.lang.reflect.Field gf : gfs) {
                    try { gf.setAccessible(true); gf.set(inst, big); } catch (Throwable ignored) { }
                }
                log("cjk re-arm glyphs " + System.identityHashCode(inst));
            }
            for (Object[] le : locs) {
                Object loc = le[0];
                Integer old = (Integer) le[1];
                Object tex = textureOf(loc);
                Integer now = tex == null ? null : glIdOf(tex);
                if (now == null) continue;
                int last = le.length > 3 ? (Integer) le[3] : -9999;
                boolean changed = !now.equals(old) && (ticks - last) > 200;
                if (changed && now > 0) {
                    if (uploadPixels(loc, pixels, height)) {
                        le[1] = now;
                        le[3] = ticks;
                        log("cjk re-upload " + le[2] + " gl=" + now);
                    }
                } else if (refresh && now > 0 && height <= 900) {
                    if (uploadPixels(loc, pixels, height)) { le[1] = now; le[3] = ticks; refreshed++; }
                }
            }
        }
        if (refresh && refreshed > 0) log("cjk refresh " + refreshed + " locs");
    }

    /** 直接问 GL 这张纹理现在多高，用来判定引擎有没有把图集换回去 */
    private int glTexHeight(int glId) {
        try {
            Class<?> gl11 = Class.forName("org.lwjgl.opengl.GL11");
            gsBind(0);
            gsBind(glId);
            java.lang.reflect.Method q = null;
            for (java.lang.reflect.Method m : gl11.getMethods()) {
                if (!m.getName().equals("glGetTexLevelParameteri")) continue;
                if (m.getParameterTypes().length == 3 && m.getReturnType() == int.class) { q = m; break; }
            }
            if (q == null) { gsBind(0); return -1; }
            int h = (Integer) q.invoke(null, 3553, 0, 0x1001);
            gsBind(0);
            return h;
        } catch (Throwable t) {
            gsBind(0);
            return -1;
        }
    }

    /** 通过 GlStateManager 绑定，保证它的纹理缓存和真实 GL 状态一致（直接 glBind 会让文字整片消失） */
    private void gsBind(int id) {
        try {
            Class<?> gs = Class.forName("net.minecraft.client.renderer.GlStateManager");
            gs.getMethod("bindTexture", int.class).invoke(null, id);
        } catch (Throwable t) {
            try {
                Class<?> gl11 = Class.forName("org.lwjgl.opengl.GL11");
                gl11.getMethod("glBindTexture", int.class, int.class).invoke(null, 3553, id);
            } catch (Throwable ignored) { }
        }
    }

    private Integer glIdOf(Object tex) {
        if (tex == null) return null;
        try {
            for (java.lang.reflect.Method m : tex.getClass().getMethods()) {
                if (m.getParameterTypes().length != 0 || m.getReturnType() != int.class) continue;
                m.setAccessible(true);
                return (Integer) m.invoke(tex);
            }
        } catch (Throwable ignored) { }
        return null;
    }

    private Object textureOf(Object loc) {
        if (texManager == null) return null;
        try {
            for (java.lang.reflect.Method m : texManager.getClass().getMethods()) {
                Class<?>[] p = m.getParameterTypes();
                if (p.length != 1 || !p[0].isInstance(loc)) continue;
                if (m.getReturnType() == void.class || m.getReturnType() == int.class) continue;
                return m.invoke(texManager, loc);
            }
        } catch (Throwable ignored) { }
        return null;
    }

    private boolean lunarUpLogged;

    /** 2648 的纹理是 Lunar 自己的包装（多纹理/动态纹理），必须走它自己的 upload，裸 GL 上传写不到绘制用的那张 */
    private boolean lunarUpload(Object tex, int[] pixels, int height) {
        try {
            for (Method m : tex.getClass().getMethods()) {
                if (!m.getName().equals("bridge$upload")) continue;
                Class<?>[] p = m.getParameterTypes();
                if (p.length != 5 || p[4] != int[].class) continue;
                m.setAccessible(true);
                m.invoke(tex, 0, 0, 1048, height, pixels);
                if (!lunarUpLogged) {
                    lunarUpLogged = true;
                    log("cjk tex upload via bridge$upload " + tex.getClass().getName());
                }
                return true;
            }
        } catch (Throwable t) {
            if (!lunarUpLogged) { lunarUpLogged = true; log("cjk bridge$upload err: " + t); }
        }
        return false;
    }

    private boolean uploadPixels(Object loc, int[] pixels, int height) {
        if (texManager == null) return false;
        try {
            java.lang.reflect.Method getTexture = null;
            java.lang.reflect.Method bind = null;
            for (java.lang.reflect.Method m : texManager.getClass().getMethods()) {
                Class<?>[] p = m.getParameterTypes();
                if (p.length != 1 || !p[0].isInstance(loc)) continue;
                if (m.getReturnType() != void.class && m.getReturnType() != int.class) getTexture = m;
                else if (m.getReturnType() == void.class) bind = m;
            }
            if (getTexture == null) {
                if ((ticks % 400) == 0) log("cjk tex: getTexture not found on " + texManager.getClass().getName());
                return false;
            }
            Object tex = getTexture.invoke(texManager, loc);
            if (tex == null) {
                // 字体纹理还没创建，先 bind 触发一次
                if (bind != null) {
                    try { bind.invoke(texManager, loc); } catch (Throwable ignored) { }
                    tex = getTexture.invoke(texManager, loc);
                }
                if (tex == null) return false;
            }
            if (lunarUpload(tex, pixels, height)) return true;
            int glId = -1;
            String glSrc = null;
            for (String gn : new String[]{"getGlTextureId", "func_110552_b", "bridge$getGlTextureId", "bridge$getGlId", "bridge$getId"}) {
                try {
                    java.lang.reflect.Method m = tex.getClass().getMethod(gn);
                    if (m.getReturnType() == int.class && m.getParameterTypes().length == 0) {
                        m.setAccessible(true);
                        glId = (Integer) m.invoke(tex);
                        glSrc = gn;
                        if (glId > 0) break;
                    }
                } catch (Throwable ignored) { }
            }
            if (glId <= 0) {
                // 只认名字里带 gl 的 int 方法，避免把 getWidth() 当纹理 id
                for (java.lang.reflect.Method m : tex.getClass().getMethods()) {
                    if (m.getParameterTypes().length != 0 || m.getReturnType() != int.class) continue;
                    String n = m.getName().toLowerCase(java.util.Locale.ROOT);
                    if (!n.contains("gl") && !n.contains("texture")) continue;
                    m.setAccessible(true);
                    glId = (Integer) m.invoke(tex);
                    glSrc = m.getName();
                    if (glId > 0) break;
                }
            }
            if (glId <= 0 && bind != null) {
                bind.invoke(texManager, loc);
                for (java.lang.reflect.Method m : tex.getClass().getMethods()) {
                    if (m.getParameterTypes().length != 0 || m.getReturnType() != int.class) continue;
                    String n = m.getName().toLowerCase(java.util.Locale.ROOT);
                    if (!n.contains("gl") && !n.contains("texture")) continue;
                    m.setAccessible(true);
                    glId = (Integer) m.invoke(tex);
                    glSrc = m.getName();
                    if (glId > 0) break;
                }
            }
            if (glId <= 0) {
                if ((ticks % 400) == 0) log("cjk tex: glId<=0 for " + tex.getClass().getName());
                return false;
            }
            if (!glSrcLogged) {
                glSrcLogged = true;
                log("cjk tex: " + tex.getClass().getName() + " glId=" + glId + " via " + glSrc);
            }
            return glUpload(glId, pixels, 1048, height);
        } catch (Throwable t) {
            log("cjk upload err: " + t);
            return false;
        }
    }
    private boolean glSrcLogged;

    /** 自建 ITextureObject：首次 loadTexture 时把 int[] 像素直接塞进 GL 纹理 */
    private Object makeTexture(Class<?> texIface, final int[] pixels, final int w, final int h) {
        try {
            final int[] glId = new int[]{0};
            java.lang.reflect.InvocationHandler handler = new java.lang.reflect.InvocationHandler() {
                public Object invoke(Object proxy, java.lang.reflect.Method method, Object[] args) {
                    Class<?>[] p = method.getParameterTypes();
                    Class<?> r = method.getReturnType();
                    String name = method.getName();
                    if (name.equals("toString")) return "lunarzh-cjk";
                    if (name.equals("hashCode")) return System.identityHashCode(proxy);
                    if (name.equals("equals")) return proxy == args[0];
                    if (p.length == 1 && p[0] == int.class) {
                        glId[0] = (Integer) args[0];
                        return null;
                    }
                    if (r == int.class && p.length == 0) return glId[0];
                    if (r == void.class) {
                        try {
                            if (glId[0] == 0) glId[0] = genTexture();
                            glUpload(glId[0], pixels, w, h);
                        } catch (Throwable t) {
                            log("cjk tex upload err: " + t);
                        }
                        return null;
                    }
                    if (r == boolean.class) return Boolean.FALSE;
                    if (r == float.class) return 0f;
                    if (r == long.class) return 0L;
                    return null;
                }
            };
            return java.lang.reflect.Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{texIface}, handler);
        } catch (Throwable t) {
            log("cjk proxy err: " + t);
            return null;
        }
    }

    private int genTexture() throws Exception {
        Class<?> gl11 = Class.forName("org.lwjgl.opengl.GL11");
        return (Integer) gl11.getMethod("glGenTextures").invoke(null);
    }

    private boolean glUpload(int glId, int[] pixels, int w, int h) {
        try {
            Class<?> gl11 = Class.forName("org.lwjgl.opengl.GL11");
            Class<?> gl12 = Class.forName("org.lwjgl.opengl.GL12");
            java.nio.IntBuffer buf = java.nio.ByteBuffer.allocateDirect(pixels.length * 4)
                    .order(java.nio.ByteOrder.nativeOrder()).asIntBuffer();
            buf.put(pixels, 0, Math.min(pixels.length, w * h));
            buf.flip();
            gl11.getMethod("glBindTexture", int.class, int.class).invoke(null, 3553, glId);
            java.lang.reflect.Method tex = null;
            for (java.lang.reflect.Method m : gl11.getMethods()) {
                if (!m.getName().equals("glTexImage2D")) continue;
                Class<?>[] p = m.getParameterTypes();
                if (p.length == 9 && p[8] == java.nio.IntBuffer.class) tex = m;
            }
            if (tex == null) return false;
            tex.invoke(null, 3553, 0, 6408, w, h, 0, gl12.getField("GL_BGRA").getInt(null),
                    gl12.getField("GL_UNSIGNED_INT_8_8_8_8_REV").getInt(null), buf);
            gl11.getMethod("glTexParameteri", int.class, int.class, int.class).invoke(null, 3553, 10241, 9729);
            gl11.getMethod("glTexParameteri", int.class, int.class, int.class).invoke(null, 3553, 10240, 9729);
            gl11.getMethod("glBindTexture", int.class, int.class).invoke(null, 3553, 0);
            try {
                Class<?> gs = Class.forName("net.minecraft.client.renderer.GlStateManager");
                gs.getMethod("bindTexture", int.class).invoke(null, 0);
            } catch (Throwable ignored) { }
            return true;
        } catch (Throwable t) {
            log("cjk gl upload err: " + t);
            return false;
        }
    }

    private static boolean hasPath(Class<?> t) {
        try {
            t.getMethod("bridge$getPath");
            return true;
        } catch (NoSuchMethodException e) {
            return false;
        }
    }

    private java.awt.Font cjkAwtRegular, cjkAwtBold;

    /** 用带中文字形的 TTF 替换原 CFont 用的 Roboto（Roboto 没有 CJK，画出来就是方框） */
    private java.awt.Font cjkAwt(java.awt.Font base) {
        try {
            if (cjkAwtRegular == null) {
                byte[] b = readResource("/lunarzh/fonts/r.ttf");
                if (b != null) cjkAwtRegular = java.awt.Font.createFont(java.awt.Font.TRUETYPE_FONT, new java.io.ByteArrayInputStream(b));
            }
            if (cjkAwtBold == null) {
                byte[] b = readResource("/lunarzh/fonts/b.ttf");
                if (b != null) cjkAwtBold = java.awt.Font.createFont(java.awt.Font.TRUETYPE_FONT, new java.io.ByteArrayInputStream(b));
            }
            java.awt.Font src = null;
            if ((base.getStyle() & java.awt.Font.BOLD) != 0) src = cjkAwtBold;
            if (src == null) src = cjkAwtRegular;
            if (src == null) return base;
            float size = base.getSize2D();
            if (size < 6f) size = 6f;
            return src.deriveFont(java.awt.Font.PLAIN, size);
        } catch (Throwable t) {
            log("cjk awt font err: " + t);
            return base;
        }
    }

    private Object[] buildAtlas(java.awt.Font baseFont) throws Exception {
        java.awt.Font font = cjkAwt(baseFont);
        java.util.List<Integer> codes = new ArrayList<Integer>();
        for (int i = 0; i < 256; i++) codes.add(i);
        codes.addAll(cjkChars);

        // 第一遍：只量尺寸，算出图集真实高度（不再固定 8192，省 30+ MB）
        int[] widths = new int[codes.size()];
        int[] heights = new int[codes.size()];
        int[] gx = new int[codes.size()];
        int[] gy = new int[codes.size()];
        java.awt.image.BufferedImage probeImg = new java.awt.image.BufferedImage(8, 8, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        java.awt.Graphics2D pg = probeImg.createGraphics();
        pg.setFont(font);
        pg.setRenderingHint(java.awt.RenderingHints.KEY_FRACTIONALMETRICS, java.awt.RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        java.awt.FontMetrics fm = pg.getFontMetrics();
        int ascent = fm.getAscent();
        int x = 0, y = 1, rowH = 0, maxH = 0;
        for (int i = 0; i < codes.size(); i++) {
            String ch = String.valueOf((char) (int) codes.get(i));
            java.awt.geom.Rectangle2D r = fm.getStringBounds(ch, pg);
            int w = r.getBounds().width + 8;
            int h = r.getBounds().height;
            if (x + w >= 1048) { x = 0; y += rowH; rowH = 0; }
            if (h > rowH) rowH = h;
            if (h > maxH) maxH = h;
            widths[i] = w; heights[i] = h; gx[i] = x; gy[i] = y;
            x += w;
        }
        pg.dispose();
        int total = y + rowH + 1;
        if (total < 1) total = 1;

        // 第二遍：按实际高度画
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(1048, total, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        java.awt.Graphics2D g = img.createGraphics();
        g.setComposite(java.awt.AlphaComposite.Src);
        g.setColor(new java.awt.Color(255, 255, 255, 0));
        g.fillRect(0, 0, 1048, total);
        g.setComposite(java.awt.AlphaComposite.SrcOver);
        g.setColor(java.awt.Color.WHITE);
        g.setRenderingHint(java.awt.RenderingHints.KEY_TEXT_ANTIALIASING, java.awt.RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(java.awt.RenderingHints.KEY_FRACTIONALMETRICS, java.awt.RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.setFont(font);
        java.util.List<Object> compact = new ArrayList<Object>();
        java.util.Map<Integer, Object> byChar = new java.util.HashMap<Integer, Object>();
        for (int i = 0; i < codes.size(); i++) {
            String ch = String.valueOf((char) (int) codes.get(i));
            Object glyph = newGlyph(widths[i], heights[i], gx[i], gy[i]);
            g.drawString(ch, gx[i] + 2, gy[i] + ascent);
            compact.add(glyph);
            byChar.put((Integer) codes.get(i), glyph);
        }
        g.dispose();

        int[] src = ((java.awt.image.DataBufferInt) img.getRaster().getDataBuffer()).getData();

        java.util.Collections.sort(compact, new java.util.Comparator<Object>() {
            public int compare(Object a, Object b) {
                try {
                    int ya = cjkY.getInt(a) + cjkGlyph.getField("height").getInt(a);
                    int yb = cjkY.getInt(b) + cjkGlyph.getField("height").getInt(b);
                    return ya - yb;
                } catch (Exception e) {
                    return 0;
                }
            }
        });
        Object compactArr = java.lang.reflect.Array.newInstance(cjkGlyph, compact.size());
        for (int i = 0; i < compact.size(); i++) java.lang.reflect.Array.set(compactArr, i, compact.get(i));
        cjkUv.invoke(cjkAtlas, compactArr);
        Object last = compact.get(compact.size() - 1);
        int bottom = cjkY.getInt(last) + cjkGlyph.getField("height").getInt(last);
        if (bottom > total) bottom = total;
        if (bottom < 1) bottom = 1;
        Object big = java.lang.reflect.Array.newInstance(cjkGlyph, 65536);
        for (int i = 0; i < 65536; i++) java.lang.reflect.Array.set(big, i, cjkBlank);
        for (java.util.Map.Entry<Integer, Object> e : byChar.entrySet())
            java.lang.reflect.Array.set(big, e.getKey(), e.getValue());
        // UV 分母取决于数组最后一个字形，保证它是“最底部”的哨兵
        for (int i = 65535; i >= 0; i--) {
            Object gl = java.lang.reflect.Array.get(big, i);
            if (gl == null || gl == cjkBlank) continue;
            java.lang.reflect.Array.set(big, 65535, gl);
            break;
        }
        if (java.lang.reflect.Array.get(big, 65535) == cjkBlank) {
            Object sentinel = newGlyph(1, 1, 0, bottom - 1);
            java.lang.reflect.Array.set(big, 65535, sentinel);
        }
        cjkUv.invoke(cjkAtlas, big);
        fixUv(big, bottom);
        int[] pixels = new int[1048 * bottom];
        System.arraycopy(src, 0, pixels, 0, pixels.length);

        // 自检：抽样看 CJK 区域到底有没有画出笔画（全空说明这台机器的 AWT 画不出这个字体）
        int ink = 0, samples = 0;
        for (int i = 0; i < codes.size(); i++) {
            if ((int) codes.get(i) < 0x4E00) continue;
            if (samples >= 240) break;
            samples++;
            int cx = gx[i] + widths[i] / 2, cy = gy[i] + heights[i] / 2;
            if (cx >= 0 && cx < 1048 && cy >= 0 && cy < bottom && (src[cy * 1048 + cx] >>> 24) != 0) ink++;
        }
        log("cjk atlas: size=" + bottom + " rows ink=" + ink + "/" + samples + " awt=" + font.getFontName() + " sz=" + font.getSize2D());
        if (samples > 0 && ink == 0) log("cjk atlas EMPTY — this JVM cannot rasterize the bundled CJK font");

        return new Object[]{pixels, bottom, big, maxH};
    }

    /** 校验/纠正字形 UV：引擎的算 UV 方法在不同 build 里可能只写部分 float，写不全就是“看不见的四边形” */
    private boolean uvChecked;
    private boolean forceRefresh;
    private String lastRefreshScreen;
    private final java.util.Map<String, Object[]> atlasCache = new java.util.HashMap<String, Object[]>();
    private final java.util.Set<String> cjkAtlasLogged = new java.util.HashSet<String>();
    private void fixUv(Object arr, int bottom) {
        try {
            int len = java.lang.reflect.Array.getLength(arr);
            int idx = (0x4E2D < len && java.lang.reflect.Array.get(arr, 0x4E2D) != null
                    && java.lang.reflect.Array.get(arr, 0x4E2D) != cjkBlank) ? 0x4E2D : 1;
            Object g = java.lang.reflect.Array.get(arr, idx);
            if (g == null || g == cjkBlank) return;
            int w = cjkGlyph.getField("width").getInt(g);
            int h = cjkGlyph.getField("height").getInt(g);
            int x = cjkX.getInt(g), y = cjkY.getInt(g);
            if (w <= 0 || h <= 0) return;
            float W = 1048f, H = (float) bottom;
            float[] exp = {x / W, y / H, (x + w) / W, (y + h) / H};
            java.util.List<java.lang.reflect.Field> fl = new ArrayList<java.lang.reflect.Field>();
            for (java.lang.reflect.Field f : cjkGlyph.getDeclaredFields()) {
                if (f.getType() == float.class) { f.setAccessible(true); fl.add(f); }
            }
            if (fl.size() < 4) {
                if (!uvChecked) { uvChecked = true; log("cjk uv: floats=" + fl.size() + " (不足 4 个，交给引擎) bottom=" + bottom); }
                return;
            }
            float[] cur = new float[4];
            for (int i = 0; i < 4; i++) cur[i] = fl.get(i).getFloat(g);
            boolean ok = true;
            for (int i = 0; i < 4; i++) if (Math.abs(cur[i] - exp[i]) > 0.01f) ok = false;
            if (!ok) {
                int[] map = {-1, -1, -1, -1};
                boolean[] used = new boolean[4];
                boolean mapped = true;
                for (int i = 0; i < 4; i++) {
                    int best = -1; float bd = 1e9f;
                    for (int j = 0; j < 4; j++) {
                        if (used[j]) continue;
                        float d = Math.abs(cur[i] - exp[j]);
                        if (d < bd) { bd = d; best = j; }
                    }
                    if (best < 0 || bd > 0.05f) { mapped = false; break; }
                    map[i] = best; used[best] = true;
                }
                if (mapped) {
                    for (int i = 0; i < 4; i++) fl.get(map[i]).setFloat(g, exp[i]);
                } else {
                    for (int i = 0; i < 4; i++) fl.get(i).setFloat(g, exp[i]);
                }
                if (!uvChecked) {
                    uvChecked = true;
                    log("cjk uv fixed(" + (mapped ? "map" : "order") + "): u0=" + exp[0] + " v0=" + exp[1] + " u1=" + exp[2] + " v1=" + exp[3] + " was=" + cur[0] + "," + cur[1] + "," + cur[2] + "," + cur[3]);
                }
            } else if (!uvChecked) {
                uvChecked = true;
                log("cjk uv ok: u0=" + exp[0] + " v0=" + exp[1] + " u1=" + exp[2] + " v1=" + exp[3]);
            }
        } catch (Throwable t) {
            if (!uvChecked) { uvChecked = true; log("cjk uv err: " + t); }
        }
    }

    private void neutralizeScaling(Object inst, Object b) throws Exception {
        if (cjkScaled == null) return;
        java.lang.reflect.Field mapF = null;
        for (java.lang.reflect.Field f : cjkBase.getDeclaredFields()) {
            if (java.util.Map.class.isAssignableFrom(f.getType()) && f.getGenericType().toString().contains("[]")) {
                mapF = f;
                break;
            }
        }
        if (mapF == null) return;
        mapF.setAccessible(true);
        @SuppressWarnings("unchecked")
        java.util.Map<Object, Object> map = (java.util.Map<Object, Object>) mapF.get(inst);
        Object arr = java.lang.reflect.Array.newInstance(cjkScaled, 5);
        java.lang.reflect.Field upF = cjkScaled.getDeclaredField("uploaded");
        upF.setAccessible(true);
        java.lang.reflect.Field eqF = null;
        for (java.lang.reflect.Field f : cjkScaled.getDeclaredFields())
            if (hasPath(f.getType())) eqF = f;
        if (eqF == null) return;
        eqF.setAccessible(true);
        java.lang.reflect.Constructor<?> ctor = null;
        int extra = 0;
        for (java.lang.reflect.Constructor<?> cc : cjkScaled.getDeclaredConstructors()) {
            Class<?>[] pp = cc.getParameterTypes();
            if (pp.length >= 1 && pp[pp.length - 1] == b.getClass()) {
                ctor = cc;
                extra = pp.length - 1;
                break;
            }
        }
        if (ctor == null) return;
        ctor.setAccessible(true);
        for (int n = 2; n <= 4; n++) {
            Object[] args = new Object[extra + 1];
            args[extra] = b;
            Object o = ctor.newInstance(args);
            upF.setBoolean(o, true);
            eqF.set(o, b);
            java.lang.reflect.Array.set(arr, n, o);
        }
        map.put(b, arr);
    }
}
