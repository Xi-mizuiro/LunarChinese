package lunarzh.agent;

import java.lang.instrument.ClassFileTransformer;
import java.security.ProtectionDomain;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;

/**
 * 匹配 agent 在运行期按方法形状找到的 Lunar CFont 类里的文本入口
 * （Lunar 每次更新都会重排混淆类名，所以这里不再写死包名）：
 *
 * 1) 凡是带 String 参数的绘制/量宽/换行方法，入口先把字符串过一遍 Bridge.translate()，
 *    这样"下拉框、按钮、标题"走的其它重载也能换成中文（Lunar 原生 UI 固定 en_US，
 *    语言资源改不动，只能在绘制层替换）。
 * 2) (pose,String,DDIZ)F -> 中文文本整段交给模组的 CJK 渲染（Bridge.tryDraw），
 *    并顺带做字号补偿。
 * 3) (String)F（量宽） -> 中文用模组 textWidth，保证居中/换行按中文宽度算。
 *
 * 必须用 COMPUTE_FRAMES：JDK 17 在 retransform 时重新校验 StackMapTable。
 */
public final class FontTransformer implements ClassFileTransformer {

    /** 只允许改 Lunar 运行期按方法形状找到的字体实现类；否则注入会落到 java.io.* 等系统类，桥接类在那边不存在，直接 NoClassDefFoundError */
    private static final String BRIDGE_SIMPLE = "LunarZhBridge";
    private static final String WIDTH_DESC = "(Ljava/lang/String;)F";
    /** 所有 (字体, String, double, double, int, boolean) 形态的绘制重载：统一交给模组的 CJK 渲染，避免原生字体在 9px 下糊成重影 */
    private static final java.util.regex.Pattern DRAW_SHADOW =
            java.util.regex.Pattern.compile("^\\(L[^;]+;Ljava/lang/String;DDIZ\\)F$");
    /** 无 shadow 参数的两种重载，按 shadow=false 处理 */
    private static final java.util.regex.Pattern DRAW_INT_INT =
            java.util.regex.Pattern.compile("^\\(L[^;]+;Ljava/lang/String;DDII\\)F$");
    private static final java.util.regex.Pattern DRAW_INT =
            java.util.regex.Pattern.compile("^\\(L[^;]+;Ljava/lang/String;DDI\\)F$");

    @Override
    public byte[] transform(ClassLoader loader, String className, Class<?> classBeingRedefined,
                            ProtectionDomain pd, byte[] classfileBuffer) {
        if (classfileBuffer == null) {
            return null;
        }
        // 只在 retransform（类已加载）时注入；加载期跳过，避免在 Ichor 加载器里递归解析类。
        if (classBeingRedefined == null) {
            return null;
        }
        // 硬性限定目标类：只改 agent 在运行期按方法形状确认过的 Lunar 字体类
        if (!LunarZhAgent.isFontTarget(className)) {
            return null;
        }
        // Bridge 必须与目标类同包（Lookup.defineClass 的限制），包名随 Lunar 混淆版本变化，这里按目标类现算
        final String bridge = className.substring(0, className.lastIndexOf('/') + 1) + BRIDGE_SIMPLE;
        try {
            ClassReader cr = new ClassReader(classfileBuffer);
            final boolean[] hit = new boolean[1];
            final ClassLoader targetLoader = loader;
            ClassWriter cw = new ClassWriter(cr, ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS) {
                @Override
                protected String getCommonSuperClass(String type1, String type2) {
                    ClassLoader cl = targetLoader != null ? targetLoader : LunarZhAgent.class.getClassLoader();
                    try {
                        Class<?> c1 = Class.forName(type1.replace('/', '.'), false, cl);
                        Class<?> c2 = Class.forName(type2.replace('/', '.'), false, cl);
                        if (c1.isAssignableFrom(c2)) {
                            return type1;
                        }
                        if (c2.isAssignableFrom(c1)) {
                            return type2;
                        }
                        if (c1.isInterface() || c2.isInterface()) {
                            return "java/lang/Object";
                        }
                        do {
                            c1 = c1.getSuperclass();
                        } while (!c1.isAssignableFrom(c2));
                        return c1.getName().replace('.', '/');
                    } catch (Throwable t) {
                        return "java/lang/Object";
                    }
                }
            };
            ClassVisitor cv = new ClassVisitor(Opcodes.ASM9, cw) {
                @Override
                public MethodVisitor visitMethod(int access, String name, String desc,
                                                 String signature, String[] exceptions) {
                    MethodVisitor mv = super.visitMethod(access, name, desc, signature, exceptions);
                    if ((access & (Opcodes.ACC_ABSTRACT | Opcodes.ACC_NATIVE)) != 0) {
                        return mv;
                    }
                    if (name.startsWith("<")) {
                        return mv;
                    }
                    final int stringSlot = firstStringSlot(access, desc);
                    final boolean drawShadow = DRAW_SHADOW.matcher(desc).matches();
                    final boolean drawIntInt = DRAW_INT_INT.matcher(desc).matches();
                    final boolean drawInt = DRAW_INT.matcher(desc).matches();
                    final boolean draw = drawShadow || drawIntInt || drawInt;
                    final boolean width = WIDTH_DESC.equals(desc);
                    if (stringSlot < 0 && !draw) {
                        return mv;
                    }
                    hit[0] = true;
                    if (width) {
                        LunarZhAgent.log("width method found: " + name + desc);
                    }
                    return new MethodVisitor(Opcodes.ASM9, mv) {
                        @Override
                        public void visitCode() {
                            super.visitCode();
                            // 先翻译字符串参数（所有带 String 的重载都覆盖）
                            if (stringSlot >= 0) {
                                super.visitVarInsn(Opcodes.ALOAD, stringSlot);
                                super.visitMethodInsn(Opcodes.INVOKESTATIC, bridge,
                                        "translate", "(Ljava/lang/String;)Ljava/lang/String;", false);
                                super.visitVarInsn(Opcodes.ASTORE, stringSlot);
                            }
                            if (draw) {
                                org.objectweb.asm.Label orig = new org.objectweb.asm.Label();
                                // 把当前 CFont 实例交给桥接类，用来读字号做垂直居中补偿
                                super.visitVarInsn(Opcodes.ALOAD, 0);
                                super.visitMethodInsn(Opcodes.INVOKESTATIC, bridge,
                                        "setFont", "(Ljava/lang/Object;)V", false);
                                super.visitVarInsn(Opcodes.ALOAD, 2);
                                super.visitMethodInsn(Opcodes.INVOKESTATIC, bridge,
                                        "hasCjk", "(Ljava/lang/String;)Z", false);
                                super.visitJumpInsn(Opcodes.IFEQ, orig);
                                super.visitVarInsn(Opcodes.ALOAD, 2);
                                super.visitVarInsn(Opcodes.DLOAD, 3);
                                super.visitVarInsn(Opcodes.DLOAD, 5);
                                super.visitVarInsn(Opcodes.ILOAD, 7);
                                if (drawShadow) {
                                    super.visitVarInsn(Opcodes.ILOAD, 8);
                                } else {
                                    super.visitInsn(Opcodes.ICONST_0);
                                }
                                super.visitMethodInsn(Opcodes.INVOKESTATIC, bridge,
                                        "tryDraw", "(Ljava/lang/String;DDIZ)F", false);
                                super.visitInsn(Opcodes.FRETURN);
                                super.visitLabel(orig);
                            }
                            if (width) {
                                org.objectweb.asm.Label orig = new org.objectweb.asm.Label();
                                super.visitVarInsn(Opcodes.ALOAD, 1);
                                super.visitMethodInsn(Opcodes.INVOKESTATIC, bridge,
                                        "hasCjk", "(Ljava/lang/String;)Z", false);
                                super.visitJumpInsn(Opcodes.IFEQ, orig);
                                super.visitVarInsn(Opcodes.ALOAD, 1);
                                super.visitMethodInsn(Opcodes.INVOKESTATIC, bridge,
                                        "width", "(Ljava/lang/String;)F", false);
                                super.visitInsn(Opcodes.FRETURN);
                                super.visitLabel(orig);
                            }
                        }
                    };
                }
            };
            cr.accept(cv, 0);
            if (!hit[0]) {
                return null;
            }
            LunarZhAgent.log("injected " + cr.getClassName() + " loader=" + loader);
            return cw.toByteArray();
        } catch (Throwable t) {
            LunarZhAgent.log("transform error: " + t);
            t.printStackTrace();
            return null;
        }
    }

    /** 找到方法签名里第一个 String 参数所在的局部变量槽（实例方法 this 占 0） */
    private static int firstStringSlot(int access, String desc) {
        int slot = ((access & Opcodes.ACC_STATIC) != 0) ? 0 : 1;
        for (Type t : Type.getArgumentTypes(desc)) {
            if (t.getSort() == Type.OBJECT && "java/lang/String".equals(t.getInternalName())) {
                return slot;
            }
            slot += t.getSize();
        }
        return -1;
    }
}
