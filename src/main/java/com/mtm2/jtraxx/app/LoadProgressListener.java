package com.mtm2.jtraxx.app;

@FunctionalInterface
public interface LoadProgressListener {
    LoadProgressListener NONE = (message, percent) -> {
    };

    void onProgress(String message, int percent);
}
