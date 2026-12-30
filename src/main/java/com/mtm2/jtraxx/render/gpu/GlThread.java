package com.mtm2.jtraxx.render.gpu;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** The one thread that owns the OpenGL context. It lives as long as the program. */
final class GlThread {
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "jtraxx-gl");
        thread.setDaemon(true);
        return thread;
    });
    private static boolean started;

    private GlThread() {
    }

    /** Runs {@code work} with the context current, and waits for its result. */
    static <T> T call(Callable<T> work) {
        try {
            return EXECUTOR.submit(() -> {
                if (!started) {
                    GlContext.makeCurrent();
                    started = true;
                }
                return work.call();
            }).get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new GpuRenderException("Interrupted while drawing");
        } catch (ExecutionException e) {
            if (e.getCause() instanceof RuntimeException runtime) {
                throw runtime;
            }
            throw new GpuRenderException("OpenGL failed: " + e.getCause());
        }
    }
}
