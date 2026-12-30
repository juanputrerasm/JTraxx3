package com.mtm2.jtraxx.render.gpu;

import static org.lwjgl.opengl.GL33C.*;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** Where a picture is drawn, with smoothed edges, and from where it is copied to memory. */
final class Surface {
    private static final int SAMPLES = 4;

    private final int drawn = glGenFramebuffers();
    private final int resolved = glGenFramebuffers();
    private final int[] renderbuffers = {glGenRenderbuffers(), glGenRenderbuffers(), glGenRenderbuffers()};
    private final int transfer = glGenBuffers();
    private int width;
    private int height;

    /** Starts an empty picture, with the drawing state every picture begins with. */
    void begin(int newWidth, int newHeight, int background) {
        resize(newWidth, newHeight);
        glBindFramebuffer(GL_FRAMEBUFFER, drawn);
        glViewport(0, 0, width, height);
        glEnable(GL_MULTISAMPLE);
        glEnable(GL_DEPTH_TEST);
        glDepthMask(true);
        glDepthFunc(GL_LESS);
        glDisable(GL_BLEND);
        glDisable(GL_CULL_FACE);
        // Pictures are drawn upside down for OpenGL, which turns every winding round.
        glFrontFace(GL_CCW);
        glCullFace(GL_BACK);
        glClearColor(((background >> 16) & 255) / 255f, ((background >> 8) & 255) / 255f, (background & 255) / 255f, 1);
        glClear(GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT);
    }

    private void resize(int newWidth, int newHeight) {
        if (newWidth == width && newHeight == height) {
            return;
        }
        width = newWidth;
        height = newHeight;
        int samples = Math.min(SAMPLES, glGetInteger(GL_MAX_SAMPLES));
        glBindFramebuffer(GL_FRAMEBUFFER, drawn);
        attach(0, samples, GL_RGBA8, GL_COLOR_ATTACHMENT0);
        attach(1, samples, GL_DEPTH_COMPONENT24, GL_DEPTH_ATTACHMENT);
        check();
        glBindFramebuffer(GL_FRAMEBUFFER, resolved);
        attach(2, 0, GL_RGBA8, GL_COLOR_ATTACHMENT0);
        check();
        glBindBuffer(GL_PIXEL_PACK_BUFFER, transfer);
        glBufferData(GL_PIXEL_PACK_BUFFER, (long) width * height * 4, GL_STREAM_READ);
        glBindBuffer(GL_PIXEL_PACK_BUFFER, 0);
    }

    private void attach(int buffer, int samples, int format, int attachment) {
        glBindRenderbuffer(GL_RENDERBUFFER, renderbuffers[buffer]);
        glRenderbufferStorageMultisample(GL_RENDERBUFFER, samples, format, width, height);
        glFramebufferRenderbuffer(GL_FRAMEBUFFER, attachment, GL_RENDERBUFFER, renderbuffers[buffer]);
    }

    private static void check() {
        int status = glCheckFramebufferStatus(GL_FRAMEBUFFER);
        if (status != GL_FRAMEBUFFER_COMPLETE) {
            throw new GpuRenderException("The drawing surface failed: 0x" + Integer.toHexString(status));
        }
    }

    /** Copies the picture out, and reports what went wrong while it was drawn. */
    void finish(int[] pixels) {
        glBindFramebuffer(GL_READ_FRAMEBUFFER, drawn);
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER, resolved);
        glBlitFramebuffer(0, 0, width, height, 0, 0, width, height, GL_COLOR_BUFFER_BIT, GL_NEAREST);
        glBindFramebuffer(GL_READ_FRAMEBUFFER, resolved);
        glBindBuffer(GL_PIXEL_PACK_BUFFER, transfer);
        glReadPixels(0, 0, width, height, GL_BGRA, GL_UNSIGNED_INT_8_8_8_8_REV, 0L);
        ByteBuffer mapped = glMapBufferRange(GL_PIXEL_PACK_BUFFER, 0, pixels.length * 4L, GL_MAP_READ_BIT);
        if (mapped == null) {
            throw new GpuRenderException("The picture could not be read back");
        }
        mapped.order(ByteOrder.nativeOrder()).asIntBuffer().get(pixels);
        glUnmapBuffer(GL_PIXEL_PACK_BUFFER);
        glBindBuffer(GL_PIXEL_PACK_BUFFER, 0);
        int error = glGetError();
        if (error != GL_NO_ERROR) {
            throw new GpuRenderException("OpenGL error 0x" + Integer.toHexString(error));
        }
    }

    /** Errors of an earlier failed picture are not the next one's. */
    static void forgetErrors() {
        while (glGetError() != GL_NO_ERROR) {
            // Each call takes one.
        }
    }
}
