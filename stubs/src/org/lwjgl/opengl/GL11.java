package org.lwjgl.opengl;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;

/** 编译用空实现，运行期使用 LWJGL 2 的真实实现 */
public class GL11 {

    public static final int GL_TEXTURE_2D = 3553;
    public static final int GL_BLEND = 3042;
    public static final int GL_DEPTH_TEST = 2929;
    public static final int GL_CULL_FACE = 2884;
    public static final int GL_LIGHTING = 2896;
    public static final int GL_ALPHA_TEST = 3008;
    public static final int GL_SRC_ALPHA = 770;
    public static final int GL_ONE_MINUS_SRC_ALPHA = 771;
    public static final int GL_QUADS = 7;
    public static final int GL_TEXTURE_MIN_FILTER = 10241;
    public static final int GL_TEXTURE_MAG_FILTER = 10240;
    public static final int GL_TEXTURE_WRAP_S = 10242;
    public static final int GL_TEXTURE_WRAP_T = 10243;
    public static final int GL_LINEAR = 9729;
    public static final int GL_CLAMP = 10496;
    public static final int GL_RGBA = 6408;
    public static final int GL_UNSIGNED_BYTE = 5121;
    public static final int GL_MODULATE = 8448;
    public static final int GL_TEXTURE_ENV = 8960;
    public static final int GL_TEXTURE_ENV_MODE = 8704;
    public static final int GL_ENABLE_BIT = 8192;
    public static final int GL_TEXTURE_BIT = 262144;
    public static final int GL_COLOR_BUFFER_BIT = 16384;
    public static final int GL_CURRENT_BIT = 1;
    public static final int GL_DEPTH_BUFFER_BIT = 256;
    public static final int GL_LIGHTING_BIT = 64;
    public static final int GL_TRANSFORM_BIT = 4096;
    public static final int GL_POLYGON_BIT = 8;

    public static void glPushAttrib(int mask) {
    }

    public static void glPopAttrib() {
    }

    public static void glPushMatrix() {
    }

    public static void glPopMatrix() {
    }

    public static void glEnable(int cap) {
    }

    public static void glDisable(int cap) {
    }

    public static void glBlendFunc(int sfactor, int dfactor) {
    }

    public static void glColor4f(float red, float green, float blue, float alpha) {
    }

    public static void glTranslatef(float x, float y, float z) {
    }

    public static void glScalef(float x, float y, float z) {
    }

    public static void glBindTexture(int target, int texture) {
    }

    public static void glBegin(int mode) {
    }

    public static void glEnd() {
    }

    public static void glTexCoord2f(float s, float t) {
    }

    public static void glVertex2f(float x, float y) {
    }

    public static void glGenTextures(IntBuffer textures) {
    }

    public static void glDeleteTextures(IntBuffer textures) {
    }

    public static void glTexImage2D(int target, int level, int internalFormat, int width, int height,
                                    int border, int format, int type, ByteBuffer pixels) {
    }

    public static void glTexParameteri(int target, int pname, int param) {
    }

    public static void glTexEnvi(int target, int pname, int param) {
    }
}
