package org.lwjgl;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;

/** 编译用空实现，运行期使用 LWJGL 2 的真实实现 */
public class BufferUtils {

    public static ByteBuffer createByteBuffer(int size) {
        return ByteBuffer.allocateDirect(size);
    }

    public static IntBuffer createIntBuffer(int size) {
        return IntBuffer.allocate(size);
    }
}
