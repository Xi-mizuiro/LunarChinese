package lunarzh;

import net.minecraft.launchwrapper.IClassTransformer;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * 在 com.moonsworth.webosr.wrappers.Browser 的构造器末尾插入 BrowserRegistry.add(this)。
 * 这个类名在 Lunar 各版本里是稳定的（不在随机化范围内），所以能稳定抓到每一个 Browser，
 * 包括模组面板这种“深层窗口”的 Browser。
 */
public class BrowserHookTransformer implements IClassTransformer {
    private static final String TARGET = "com.moonsworth.webosr.wrappers.Browser";
    private static boolean logged;

    @Override
    public byte[] transform(String name, String transformedName, byte[] basicClass) {
        if (basicClass == null) return null;
        String n = transformedName != null ? transformedName : name;
        if (!TARGET.equals(n)) return basicClass;
        try {
            ClassReader cr = new ClassReader(basicClass);
            ClassWriter cw = new ClassWriter(cr, ClassWriter.COMPUTE_MAXS);
            ClassVisitor cv = new ClassVisitor(Opcodes.ASM5, cw) {
                @Override
                public MethodVisitor visitMethod(int access, String mname, String desc, String sig, String[] ex) {
                    MethodVisitor mv = super.visitMethod(access, mname, desc, sig, ex);
                    if (!"<init>".equals(mname)) return mv;
                    return new MethodVisitor(Opcodes.ASM5, mv) {
                        @Override
                        public void visitInsn(int opcode) {
                            if (opcode == Opcodes.RETURN) {
                                super.visitVarInsn(Opcodes.ALOAD, 0);
                                super.visitMethodInsn(Opcodes.INVOKESTATIC, "lunarzh/BrowserRegistry",
                                        "add", "(Ljava/lang/Object;)V", false);
                            }
                            super.visitInsn(opcode);
                        }
                    };
                }
            };
            cr.accept(cv, 0);
            byte[] out = cw.toByteArray();
            if (!logged) {
                logged = true;
                System.out.println("[LunarZh] Browser constructor hooked");
            }
            return out;
        } catch (Throwable t) {
            System.out.println("[LunarZh] browser hook failed: " + t);
            return basicClass;
        }
    }
}
