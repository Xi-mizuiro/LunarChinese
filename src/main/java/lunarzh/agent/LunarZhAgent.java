package lunarzh.agent;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.lang.instrument.Instrumentation;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;

/**
 * 通过 attach 进入游戏进程后：
 * 1. 按方法描述符（而不是类名）找 Lunar CFont 的唯一绘制入口所在类；
 * 2. 用 ASM 在方法头插入 Bridge.tryDraw(...)；
 * 3. 用反射把模组 LunarZhMod.fontDraw 绑定到 Bridge.DRAW。
 */
public final class LunarZhAgent {

    public static final String DESC =
            "(Lcom/moonsworth/lunar/client/l/f/c/d;Ljava/lang/String;DDIZ)F";

    private static final String BRIDGE = "com.moonsworth.lunar.client.l.f.c.LunarZhBridge";
    private static final String MOD = "lunarzh.LunarZhMod";

    private LunarZhAgent() {
    }

    public static void log(String msg) {
        String line = "[LunarZhAgent] " + msg;
        System.out.println(line);
        System.out.flush();
        try {
            java.io.FileWriter w = new java.io.FileWriter(
                    System.getProperty("user.home") + "/.lunarclient/lunarzh-agent.log", true);
            try {
                w.write(new java.text.SimpleDateFormat("HH:mm:ss.SSS").format(new java.util.Date())
                        + " " + line + System.lineSeparator());
            } finally {
                w.close();
            }
        } catch (Throwable ignored) {
        }
    }

    public static void premain(String args, Instrumentation inst) {
        log("premain");
        start(inst);
    }

    public static void agentmain(String args, Instrumentation inst) {
        log("agentmain");
        start(inst);
    }

    private static void start(final Instrumentation inst) {
        System.setProperty("lunarzh.agent.active", "1");
        log("attached, loaded classes=" + inst.getAllLoadedClasses().length);
        if (!inst.isRetransformClassesSupported()) {
            log("retransform not supported, abort");
            return;
        }
        inst.addTransformer(new LegacyLabelTransformer(), false);
        inst.addTransformer(new FontTransformer(), true);
        if (findFontDraw(inst) != null && !findTargets(inst).isEmpty()) {
            hook(inst);
            return;
        }
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                long deadline = System.currentTimeMillis() + 300000L;
                while (System.currentTimeMillis() < deadline) {
                    try {
                        if (findFontDraw(inst) != null && !findTargets(inst).isEmpty()) {
                            hook(inst);
                            return;
                        }
                    } catch (Throwable t2) {
                        log("poll error: " + t2);
                    }
                    try {
                        Thread.sleep(500L);
                    } catch (InterruptedException e) {
                        return;
                    }
                }
                log("wait timeout, giving up");
            }
        }, "lunarzh-agent");
        t.setDaemon(true);
        t.start();
    }

    private static void hook(Instrumentation inst) {
        Method fontDraw = findFontDraw(inst);
        if (fontDraw == null) {
            log(MOD + ".fontDraw not found, abort");
            return;
        }
        log("mod entry: " + fontDraw);

        List<Class<?>> targets = findTargets(inst);
        if (targets.isEmpty()) {
            log("CFont entry " + DESC + " not found, abort");
            return;
        }

        int hooked = 0;
        for (Class<?> target : targets) {
            Class<?> bridge = ensureBridge(target);
            if (bridge == null) {
                log("bridge unavailable for " + target.getName() + " loader=" + target.getClassLoader());
                continue;
            }
            try {
                bridge.getField("DRAW").set(null, fontDraw);
                bridge.getField("WIDTH").set(null,
                        fontDraw.getDeclaringClass().getMethod("textWidth", String.class));
            } catch (Throwable t) {
                log("bind DRAW/WIDTH failed: " + t);
                continue;
            }
            try {
                Method setConfig = bridge.getMethod("setConfig", boolean.class, boolean.class,
                        boolean.class, boolean.class, boolean.class, double.class);
                fontDraw.getDeclaringClass().getField("bridgeConfig").set(null, setConfig);
                log("config method bound");
            } catch (Throwable t) {
                log("bind config failed: " + t);
            }
            try {
                Method translate = bridge.getMethod("translate", String.class);
                fontDraw.getDeclaringClass().getField("bridgeTranslate").set(null, translate);
                Method reference = bridge.getMethod("reference");
                fontDraw.getDeclaringClass().getField("bridgeReference").set(null, reference);
                log("translate/reference bound");
            } catch (Throwable t) {
                log("bind translate failed: " + t);
            }
            try {
                inst.retransformClasses(target);
                hooked++;
                log("retransformed " + target.getName() + " (bridge in " + bridge.getClassLoader() + ")");
            } catch (Throwable t) {
                log("retransform failed for " + target.getName() + ": " + t);
                t.printStackTrace();
            }
        }
        log("done, hooked=" + hooked);
    }

    private static Method findFontDraw(Instrumentation inst) {
        ClassLoader sys = ClassLoader.getSystemClassLoader();
        for (Class<?> c : inst.getAllLoadedClasses()) {
            if (!MOD.equals(c.getName())) {
                continue;
            }
            // 模组 jar 同时是 agent，system loader 里可能存在同名副本（没有 Forge 注入的静态状态）
            if (c.getClassLoader() == sys) {
                continue;
            }
            try {
                Method m = c.getMethod("fontDraw", String.class, double.class, double.class,
                        int.class, boolean.class);
                if (Modifier.isStatic(m.getModifiers()) && m.getReturnType() == float.class) {
                    return m;
                }
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    private static List<Class<?>> findTargets(Instrumentation inst) {
        List<Class<?>> out = new ArrayList<Class<?>>();
        for (Class<?> c : inst.getAllLoadedClasses()) {
            String n = c.getName();
            if (!n.startsWith("com.moonsworth.lunar")) {
                continue;
            }
            if (!inst.isModifiableClass(c)) {
                continue;
            }
            try {
                for (Method m : c.getDeclaredMethods()) {
                    if (m.getReturnType() != float.class) {
                        continue;
                    }
                    Class<?>[] p = m.getParameterTypes();
                    if (p.length != 6) {
                        continue;
                    }
                    if (!p[0].getName().equals("com.moonsworth.lunar.client.l.f.c.d")) {
                        continue;
                    }
                    if (p[1] != String.class || p[2] != double.class || p[3] != double.class
                            || p[4] != int.class || p[5] != boolean.class) {
                        continue;
                    }
                    log("candidate " + n + "#" + m.getName());
                    out.add(c);
                    break;
                }
            } catch (Throwable ignored) {
            }
        }
        return out;
    }

    /** 让目标类的加载器能解析到 Bridge；解析不到就把 Bridge 定义进该加载器。 */
    private static Class<?> ensureBridge(Class<?> target) {
        ClassLoader cl = target.getClassLoader();
        try {
            return Class.forName(BRIDGE, true, cl);
        } catch (Throwable ignored) {
        }
        try {
            byte[] bytes = readBridgeBytes();
            // Java 9+ API 用反射调用，保证 agent 本身是 Java 8 字节码（FML 1.8.9 的 ASM 不认识 61）
            Method pli = MethodHandles.class.getMethod("privateLookupIn", Class.class, MethodHandles.Lookup.class);
            Object lookup = pli.invoke(null, target, MethodHandles.lookup());
            Method define = lookup.getClass().getMethod("defineClass", byte[].class);
            Class<?> defined = (Class<?>) define.invoke(lookup, (Object) bytes);
            log("bridge defined inside loader " + cl);
            return defined;
        } catch (Throwable t) {
            log("define bridge failed: " + t);
            return null;
        }
    }

    private static byte[] readBridgeBytes() throws Exception {
        InputStream in = LunarZhAgent.class.getResourceAsStream(
                "/com/moonsworth/lunar/client/l/f/c/LunarZhBridge.class");
        if (in == null) {
            throw new IllegalStateException("Bridge.class resource missing");
        }
        try {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) {
                bos.write(buf, 0, n);
            }
            return bos.toByteArray();
        } finally {
            in.close();
        }
    }
}
