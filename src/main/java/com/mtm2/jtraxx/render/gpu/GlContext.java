package com.mtm2.jtraxx.render.gpu;

import static org.lwjgl.glfw.GLFW.*;
import static org.lwjgl.opengl.CGL.*;

import java.nio.IntBuffer;
import org.lwjgl.PointerBuffer;
import org.lwjgl.opengl.GL;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.system.Platform;

/**
 * Makes an OpenGL 3.3 core context current on the calling thread, with nothing on screen.
 *
 * <p>macOS allows windows only on the first thread, which Swing owns, so it takes a bare CGL context.
 * Windows and Linux take the context of a GLFW window that is never shown.
 */
final class GlContext {
    private GlContext() {
    }

    static void makeCurrent() {
        if (Platform.get() == Platform.MACOSX) {
            makeCglCurrent();
        } else {
            makeHiddenWindowCurrent();
        }
        GL.createCapabilities();
    }

    private static void makeCglCurrent() {
        // Accelerated first; a machine without a usable GPU still gets Apple's software renderer.
        long context = cglContext(true);
        if (context == MemoryUtil.NULL) {
            context = cglContext(false);
        }
        if (context == MemoryUtil.NULL || CGLSetCurrentContext(context) != 0) {
            throw new GpuRenderException("macOS gave no OpenGL 3.2 core context");
        }
    }

    private static long cglContext(boolean accelerated) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer attributes = stack.mallocInt(9);
            if (accelerated) {
                attributes.put(kCGLPFAAccelerated);
            }
            attributes.put(kCGLPFAOpenGLProfile).put(0x3200).put(kCGLPFAColorSize).put(24).put(kCGLPFAAllowOfflineRenderers).put(0).flip();
            PointerBuffer format = stack.mallocPointer(1);
            IntBuffer count = stack.mallocInt(1);
            if (CGLChoosePixelFormat(attributes, format, count) != 0 || format.get(0) == MemoryUtil.NULL) {
                return MemoryUtil.NULL;
            }
            PointerBuffer context = stack.mallocPointer(1);
            int error = CGLCreateContext(format.get(0), MemoryUtil.NULL, context);
            CGLDestroyPixelFormat(format.get(0));
            return error == 0 ? context.get(0) : MemoryUtil.NULL;
        }
    }

    private static void makeHiddenWindowCurrent() {
        if (!glfwInit()) {
            throw new GpuRenderException("GLFW did not start");
        }
        glfwDefaultWindowHints();
        glfwWindowHint(GLFW_VISIBLE, GLFW_FALSE);
        glfwWindowHint(GLFW_FOCUSED, GLFW_FALSE);
        glfwWindowHint(GLFW_CONTEXT_VERSION_MAJOR, 3);
        glfwWindowHint(GLFW_CONTEXT_VERSION_MINOR, 3);
        glfwWindowHint(GLFW_OPENGL_PROFILE, GLFW_OPENGL_CORE_PROFILE);
        long window = glfwCreateWindow(16, 16, "JTraxx", MemoryUtil.NULL, MemoryUtil.NULL);
        if (window == MemoryUtil.NULL) {
            throw new GpuRenderException("No OpenGL 3.3 core context");
        }
        glfwMakeContextCurrent(window);
    }
}
