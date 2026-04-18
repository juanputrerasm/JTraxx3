package com.guitarbill.jtraxx3.app;

@FunctionalInterface
public interface LoadProgressListener {
    LoadProgressListener NONE = (message, percent) -> {
    };

    void onProgress(String message, int percent);
}
