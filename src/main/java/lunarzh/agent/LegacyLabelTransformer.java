package lunarzh.agent;

import java.lang.instrument.ClassFileTransformer;
import java.security.ProtectionDomain;
import java.util.HashMap;
import java.util.Map;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * 暂停菜单里的「Lunar Options...」是 Lunar 在 legacy 包里硬编码给原版 GuiButton 的标题，
 * 不在语言表、也不走 Lunar CFont，所以桥接层看不到它。
 * 这里只改这个类里的字符串常量，构造按钮时标题就已经是中文，原版字体直接渲染。
 */
public final class LegacyLabelTransformer implements ClassFileTransformer {

    private static final String TARGET = "com/moonsworth/lunar/legacy/c/e/c/s";
    private static final Map<String, String> LABELS = new HashMap<String, String>();

    static {
        LABELS.put("Lunar Options...", "Lunar 选项...");
        LABELS.put("Lunar Options", "Lunar 选项");
        LABELS.put("Lunar Options…", "Lunar 选项…");
    }

    @Override
    public byte[] transform(ClassLoader loader, String className, Class<?> classBeingRedefined,
                            ProtectionDomain pd, byte[] buffer) {
        if (buffer == null || !TARGET.equals(className)) {
            return null;
        }
        try {
            ClassReader cr = new ClassReader(buffer);
            final boolean[] changed = new boolean[1];
            ClassWriter cw = new ClassWriter(cr, 0);
            ClassVisitor cv = new ClassVisitor(Opcodes.ASM9, cw) {
                @Override
                public MethodVisitor visitMethod(int access, String name, String desc,
                                                 String signature, String[] exceptions) {
                    MethodVisitor mv = super.visitMethod(access, name, desc, signature, exceptions);
                    return new MethodVisitor(Opcodes.ASM9, mv) {
                        @Override
                        public void visitLdcInsn(Object value) {
                            if (value instanceof String) {
                                String zh = LABELS.get(value);
                                if (zh != null) {
                                    changed[0] = true;
                                    value = zh;
                                }
                            }
                            super.visitLdcInsn(value);
                        }
                    };
                }
            };
            cr.accept(cv, 0);
            if (!changed[0]) {
                return null;
            }
            LunarZhAgent.log("pause-menu label localized: Lunar Options... -> Lunar 选项...");
            return cw.toByteArray();
        } catch (Throwable t) {
            LunarZhAgent.log("legacy label transform error: " + t);
            return null;
        }
    }
}
