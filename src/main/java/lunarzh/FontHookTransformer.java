package lunarzh;

import net.minecraft.launchwrapper.IClassTransformer;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * 把 Lunar CFont 的总入口
 *   b.a(d 渲染器, String 文本, double x, double y, int 颜色, boolean 阴影)
 * 改成直接调我们的 MC FontRenderer（unicode 页），绕开它自己的图集/纹理管线。
 * 这个方法是 b 里所有绘制重载的唯一汇聚点（其余重载最后都调它）。
 */
public class FontHookTransformer implements IClassTransformer {
    private static final String TARGET = "com.moonsworth.lunar.client.l.f.c.b";
    private static final String DESC = "(Lcom/moonsworth/lunar/client/l/f/c/d;Ljava/lang/String;DDIZ)F";
    private static boolean logged;
    private static int DBG;

    @Override
    public byte[] transform(String name, String transformedName, byte[] basicClass) {
        if (basicClass == null) return null;
        String n = transformedName != null ? transformedName : name;
        if (n != null && n.contains("lunar.client.l.f.c") && DBG < 20) {
            DBG++;
            System.out.println("[LunarZh] font class candidate: " + name + " / " + transformedName);
        }
        if (!TARGET.equals(n)) return basicClass;
        try {
            ClassReader cr = new ClassReader(basicClass);
            ClassWriter cw = new ClassWriter(cr, ClassWriter.COMPUTE_MAXS);
            ClassVisitor cv = new ClassVisitor(Opcodes.ASM5, cw) {
                @Override
                public MethodVisitor visitMethod(int access, String mname, String desc, String sig, String[] ex) {
                    MethodVisitor mv = super.visitMethod(access, mname, desc, sig, ex);
                    if (!"a".equals(mname) || !DESC.equals(desc)) return mv;
                    return new MethodVisitor(Opcodes.ASM5, mv) {
                        @Override
                        public void visitCode() {
                            super.visitCode();
                            super.visitVarInsn(Opcodes.ALOAD, 2);   // String
                            super.visitVarInsn(Opcodes.DLOAD, 3);  // x
                            super.visitVarInsn(Opcodes.DLOAD, 5);  // y
                            super.visitVarInsn(Opcodes.ILOAD, 7);  // color
                            super.visitVarInsn(Opcodes.ILOAD, 8);  // shadow
                            super.visitMethodInsn(Opcodes.INVOKESTATIC, "lunarzh/LunarZhMod",
                                    "fontDraw", "(Ljava/lang/String;DDIZ)F", false);
                            super.visitInsn(Opcodes.FRETURN);
                        }
                    };
                }
            };
            cr.accept(cv, 0);
            if (!logged) {
                logged = true;
                System.out.println("[LunarZh] font draw hooked");
            }
            return cw.toByteArray();
        } catch (Throwable t) {
            System.out.println("[LunarZh] font hook failed: " + t);
            return basicClass;
        }
    }
}
