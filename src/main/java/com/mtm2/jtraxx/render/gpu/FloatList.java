package com.mtm2.jtraxx.render.gpu;

import java.util.Arrays;

/** A growing float array: vertices on their way to a buffer. */
final class FloatList {
    private float[] data = new float[1024];
    private int size;

    FloatList add(float value) {
        if (size == data.length) {
            data = Arrays.copyOf(data, size * 2);
        }
        data[size++] = value;
        return this;
    }

    FloatList add(float x, float y, float z) {
        return add(x).add(y).add(z);
    }

    FloatList add(float[] values) {
        for (float value : values) {
            add(value);
        }
        return this;
    }

    int size() {
        return size;
    }

    void clear() {
        size = 0;
    }

    float[] toArray() {
        return Arrays.copyOf(data, size);
    }
}
