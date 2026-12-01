package org.lwjgl.input;

/** 编译用空实现，运行期使用 LWJGL 2 的真实实现 */
public class Keyboard {

    public static final int KEY_ESCAPE = 1;
    public static final int KEY_BACK = 14;
    public static final int KEY_ENTER = 28;
    public static final int KEY_LCONTROL = 29;
    public static final int KEY_LSHIFT = 42;
    public static final int KEY_RSHIFT = 54;
    public static final int KEY_LEFT = 203;
    public static final int KEY_RIGHT = 205;
    public static final int KEY_HOME = 199;
    public static final int KEY_END = 207;
    public static final int KEY_DELETE = 211;
    public static final int KEY_RCONTROL = 157;

    public static boolean isKeyDown(int key) {
        return false;
    }
}
