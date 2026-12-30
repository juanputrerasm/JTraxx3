package com.mtm2.jtraxx.render.gpu;

/**
 * Unchecked failure raised by the GPU renderer when a GL/GLFW resource cannot be
 * created or a backend invariant is violated. Kept separate from the editor's
 * checked I/O exceptions so render-layer failures never masquerade as document
 * problems.
 */
public class GpuRenderException extends RuntimeException {

    public GpuRenderException(String message) {
        super(message);
    }

    public GpuRenderException(String message, Throwable cause) {
        super(message, cause);
    }
}
