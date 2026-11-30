package lunarzh.agent;

import java.lang.instrument.ClassFileTransformer;
import java.nio.charset.StandardCharsets;
import java.security.ProtectionDomain;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * 暂停菜单里的「Lunar Options...」「Multiplayer」是 Lunar 硬编码给原版 GuiButton 的标题，
 * 不在语言表、也不走 Lunar CFont，所以在类加载时直接把字符串常量换掉最稳。
 *
 * 注意：Lunar 用 Ichor 把 mixin 类 com/moonsworth/lunar/legacy/c/e/c/s 合并进
 * net.minecraft.client.gui.GuiIngameMenu，运行时根本不会定义 s 这个类名，
 * 所以目标要同时覆盖合并后的宿主类，否则永远不命中。
 */
public final class LegacyLabelTransformer implements ClassFileTransformer {

    private static final Set<String> TARGETS = Collections.unmodifiableSet(new HashSet<String>(Arrays.asList(
            "net.minecraft.client.gui.GuiIngameMenu",
            "com/moonsworth/lunar/legacy/c/e/c/s",
            "com/moonsworth/lunar/legacy/c/e/c/o"
    )));

    private static final Map<String, String> LABELS = new HashMap<String, String>();
    /** 已经报告过的“别的类里也出现了 Multiplayer 字面量”，避免日志刷屏 */
    private static final Set<String> REPORTED = Collections.newSetFromMap(new ConcurrentHashMap<String, Boolean>());

    static {
        LABELS.put("Lunar Options...", "Lunar 选项...");
        LABELS.put("Lunar Options", "Lunar 选项");
        LABELS.put("Lunar Options…", "Lunar 选项…");
        LABELS.put("Multiplayer", "多人游戏");
    }

    @Override
    public byte[] transform(ClassLoader loader, String className, Class<?> classBeingRedefined,
                            ProtectionDomain pd, byte[] buffer) {
        if (buffer == null || className == null) {
            return null;
        }
        if (!TARGETS.contains(className)) {
            // 诊断：谁在运行期真正持有 Multiplayer 这个字面量（合并后的类名往往不是 mixin 类名）
            if (className.indexOf("moonsworth") >= 0 || className.startsWith("net/minecraft/")) {
                if (containsLiteral(buffer, "Multiplayer") && REPORTED.add(className)) {
                    LunarZhAgent.log("multiplayer literal in class " + className);
                }
            }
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
                if (REPORTED.add("seen:" + className)) {
                    LunarZhAgent.log("pause-menu target seen but no label literal: " + className);
                }
                return null;
            }
            LunarZhAgent.log("pause-menu labels localized in " + className);
            return cw.toByteArray();
        } catch (Throwable t) {
            LunarZhAgent.log("legacy label transform error: " + t);
            return null;
        }
    }

    /** 直接扫常量池里的 UTF-8 字节，够快也够准，只在启动期跑 */
    private static boolean containsLiteral(byte[] b, String s) {
        byte[] pat = s.getBytes(StandardCharsets.UTF_8);
        int last = b.length - pat.length;
        outer:
        for (int i = 0; i <= last; i++) {
            for (int j = 0; j < pat.length; j++) {
                if (b[i + j] != pat[j]) {
                    continue outer;
                }
            }
            return true;
        }
        return false;
    }
}
