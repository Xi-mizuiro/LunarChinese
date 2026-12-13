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

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;

/**
 * 通过 attach 进入游戏进程后：
 * 1. 按方法描述符（而不是类名）找 Lunar CFont 的唯一绘制入口所在类；
 * 2. 用 ASM 在方法头插入 Bridge.tryDraw(...)；
 * 3. 用反射把模组 LunarZhMod.fontDraw 绑定到 Bridge.DRAW。
 */
public final class LunarZhAgent {

    /** 旧版 CFont 入口，仅用于日志提示；实际匹配按方法形状，不再依赖混淆类名 */
    public static final String DESC =
            "(L<pose>;Ljava/lang/String;DDIZ)F";

    /** Bridge 编译产物的原始路径（打包在 jar 里，运行期按目标类包名重命名后再定义） */
    private static final String BRIDGE_RESOURCE =
            "/com/moonsworth/lunar/client/l/f/c/LunarZhBridge.class";
    private static final String BRIDGE_OLD_INTERNAL =
            "com/moonsworth/lunar/client/l/f/c/LunarZhBridge";
    private static final String MOD = "lunarzh.LunarZhMod";

    /** 运行期按方法形状找到的 CFont 类（内部名），供 FontTransformer 精确限定目标 */
    private static final java.util.Set<String> TARGETS =
            java.util.Collections.newSetFromMap(new java.util.concurrent.ConcurrentHashMap<String, Boolean>());

    public static boolean isFontTarget(String internalName) {
        return TARGETS.contains(internalName);
    }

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
        // 必须在游戏读设置之前：只修 FreeLook 的 mode；任何异常都不能影响启动
        try {
            SettingsNormalizer.run();
        } catch (Throwable t) {
            log("normalize skipped: " + t);
        }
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
        inst.addTransformer(new LegacyLabelTransformer(), true);
        inst.addTransformer(new FontTransformer(), true);
        boolean hasMod = findFontDraw(inst) != null;
        List<Class<?>> targets = findTargets(inst);
        log("probe: mod=" + hasMod + " targets=" + targets.size());
        if (hasMod && !targets.isEmpty()) {
            hook(inst);
            return;
        }
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                long deadline = System.currentTimeMillis() + 300000L;
                int n = 0;
                while (System.currentTimeMillis() < deadline) {
                    try {
                        boolean hasMod = findFontDraw(inst) != null;
                        List<Class<?>> targets = findTargets(inst);
                        if (hasMod && !targets.isEmpty()) {
                            hook(inst);
                            return;
                        }
                        // 失败时每 10 秒留一条状态：mod= 说明模组入口是否找到，targets= 说明 CFont 形状是否命中
                        if (n++ % 20 == 0) {
                            log("poll: mod=" + hasMod + " targets=" + targets.size());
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
                    // Lunar 每次大更新都会整体重排混淆名（旧版是 ...l.f.c.d），
                    // 这里只要求首个参数是 Lunar 自己的 pose/矩阵类型，避免把 JDK/Forge 类扫进来。
                    if (!p[0].getName().startsWith("com.moonsworth.lunar")) {
                        continue;
                    }
                    if (p[1] != String.class || p[2] != double.class || p[3] != double.class
                            || p[4] != int.class || p[5] != boolean.class) {
                        continue;
                    }
                    TARGETS.add(n.replace('.', '/'));
                    log("candidate " + n + "#" + m.getName());
                    out.add(c);
                    break;
                }
            } catch (Throwable ignored) {
            }
        }
        return out;
    }

    /**
     * 让目标类的加载器能解析到 Bridge；解析不到就把 Bridge 定义进该加载器。
     * 注意：Lookup.defineClass 要求新类与目标类同包，而 Lunar 的混淆包名每次更新都会变，
     * 所以这里把编译好的 Bridge 字节重命名到目标类所在包后再定义。
     */
    private static Class<?> ensureBridge(Class<?> target) {
        ClassLoader cl = target.getClassLoader();
        String targetName = target.getName();
        int dot = targetName.lastIndexOf('.');
        String pkg = dot < 0 ? "" : targetName.substring(0, dot + 1);
        String bridgeName = pkg + "LunarZhBridge";
        String bridgeInternal = bridgeName.replace('.', '/');
        try {
            return Class.forName(bridgeName, true, cl);
        } catch (Throwable ignored) {
        }
        try {
            byte[] bytes = repackageBridge(readBridgeBytes(), BRIDGE_OLD_INTERNAL, bridgeInternal);
            // Java 9+ API 用反射调用，保证 agent 本身是 Java 8 字节码（FML 1.8.9 的 ASM 不认识 61）
            Method pli = MethodHandles.class.getMethod("privateLookupIn", Class.class, MethodHandles.Lookup.class);
            Object lookup = pli.invoke(null, target, MethodHandles.lookup());
            Method define = lookup.getClass().getMethod("defineClass", byte[].class);
            Class<?> defined = (Class<?>) define.invoke(lookup, (Object) bytes);
            log("bridge defined inside loader " + cl + " as " + bridgeName);
            return defined;
        } catch (Throwable t) {
            log("define bridge failed: " + t);
            return null;
        }
    }

    /** 把 Bridge 的 this_class 以及所有自引用改到新的包名（只用 ASM core，不依赖 asm-commons） */
    private static byte[] repackageBridge(byte[] bytes, final String oldName, final String newName) {
        ClassReader cr = new ClassReader(bytes);
        ClassWriter cw = new ClassWriter(0);
        ClassVisitor cv = new ClassVisitor(Opcodes.ASM9, cw) {
            @Override
            public void visit(int version, int access, String name, String signature,
                              String superName, String[] interfaces) {
                super.visit(version, access, newName, signature, superName, interfaces);
            }

            @Override
            public MethodVisitor visitMethod(int access, String name, String desc,
                                             String signature, String[] exceptions) {
                MethodVisitor mv = super.visitMethod(access, name, desc, signature, exceptions);
                return new MethodVisitor(Opcodes.ASM9, mv) {
                    @Override
                    public void visitMethodInsn(int opcode, String owner, String n, String d, boolean itf) {
                        if (oldName.equals(owner)) {
                            owner = newName;
                        }
                        super.visitMethodInsn(opcode, owner, n, d, itf);
                    }

                    @Override
                    public void visitFieldInsn(int opcode, String owner, String n, String d) {
                        if (oldName.equals(owner)) {
                            owner = newName;
                        }
                        super.visitFieldInsn(opcode, owner, n, d);
                    }

                    @Override
                    public void visitTypeInsn(int opcode, String type) {
                        if (oldName.equals(type)) {
                            type = newName;
                        }
                        super.visitTypeInsn(opcode, type);
                    }

                    @Override
                    public void visitLdcInsn(Object value) {
                        if (value instanceof Type) {
                            Type t = (Type) value;
                            if (t.getSort() == Type.OBJECT && oldName.equals(t.getInternalName())) {
                                value = Type.getObjectType(newName);
                            }
                        }
                        super.visitLdcInsn(value);
                    }

                    @Override
                    public void visitFrame(int type, int nLocal, Object[] local, int nStack, Object[] stack) {
                        super.visitFrame(type, nLocal, remapFrame(local, oldName, newName),
                                nStack, remapFrame(stack, oldName, newName));
                    }
                };
            }
        };
        cr.accept(cv, 0);
        return cw.toByteArray();
    }

    private static Object[] remapFrame(Object[] frame, String oldName, String newName) {
        if (frame == null) {
            return null;
        }
        Object[] out = null;
        for (int i = 0; i < frame.length; i++) {
            if (oldName.equals(frame[i])) {
                if (out == null) {
                    out = frame.clone();
                }
                out[i] = newName;
            }
        }
        return out == null ? frame : out;
    }

    private static byte[] readBridgeBytes() throws Exception {
        InputStream in = LunarZhAgent.class.getResourceAsStream(BRIDGE_RESOURCE);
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
