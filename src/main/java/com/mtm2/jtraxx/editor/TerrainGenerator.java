package com.mtm2.jtraxx.editor;

import java.util.Arrays;

/** Generate Terrain: TerrainGenDlg.cpp, with the C library's random numbers, so that a seed gives the same ground. */
public final class TerrainGenerator {
    private static final int SIDE = 256;
    private static final int CELLS = SIDE * SIDE;

    /**
     * @param fractal the Fractal mode; otherwise Classic
     * @param ground the level Classic starts from
     * @param hill Classic: the highest hill. Fractal: the range, which keeps small details rough
     * @param valley Classic: the deepest valley. Fractal: the roughness
     * @param smoothness percent
     */
    public record Settings(boolean fractal, int seed, int ground, int hill, int valley, int smoothness) {
        public static final Settings DEFAULT = new Settings(false, 0, 100, 50, 20, 40);
    }

    private int state;

    /** One height a cell, by x + 256 * y. */
    public byte[] generate(Settings settings) {
        state = settings.seed();
        int[] height = settings.fractal() ? fractal(settings) : classic(settings);
        int passes = settings.fractal() ? settings.smoothness() / 5 : 12 + 30 * settings.smoothness() / 100;
        for (int pass = 0; pass < passes; pass++) {
            for (int i = 0; i < CELLS; i++) {
                height[i] = height[i] + height[i + 1 & CELLS - 1] + height[i + 256 & CELLS - 1]
                        + height[i + 257 & CELLS - 1] >> 2;
            }
        }
        byte[] bytes = new byte[CELLS];
        for (int i = 0; i < CELLS; i++) {
            bytes[i] = (byte) height[i];
        }
        return bytes;
    }

    /** The rand() of Microsoft's C library. */
    private int random() {
        state = state * 214013 + 2531011;
        return state >>> 16 & 0x7FFF;
    }

    private int part(int whole) {
        return whole * (random() & 4095) / 4096;
    }

    private int[] classic(Settings settings) {
        int[] height = new int[CELLS];
        Arrays.fill(height, settings.ground());
        int hills = 40 + (100 - settings.smoothness()) * 4096 / 100;
        int size = 4 + settings.smoothness() * 32 / 100;
        for (int n = 0; n < hills; n++) {
            int x = random() & 255;
            int y = random() & 255;
            int width = part(size);
            int length = part(size);
            int hill = part(settings.hill());
            int valley = part(settings.valley());
            int change = (random() & 1) != 0 ? hill : -valley;
            for (int j = y; j < y + length; j++) {
                for (int i = x; i < x + width; i++) {
                    int cell = (i & 255) + (j & 255) * SIDE;
                    height[cell] = Math.max(1, Math.min(255, height[cell] + change));
                }
            }
        }
        return height;
    }

    private int[] fractal(Settings settings) {
        float relax = (float) Math.pow(2, -(255 - settings.hill()) / 255.0);
        float[] rough = new float[CELLS];
        float range = 1;
        for (int spacing = SIDE; spacing >= 2; spacing /= 2) {
            for (int y = 0; y < SIDE; y += spacing) {
                for (int x = 0; x < SIDE; x += spacing) {
                    divide(rough, x, y, spacing / 2, range);
                }
            }
            range *= relax;
        }
        int[] height = new int[CELLS];
        for (int i = 0; i < CELLS; i++) {
            height[i] = (int) Math.max(0, Math.min(255, rough[i] * settings.valley() / 256f + 127f));
        }
        return height;
    }

    /** Sets the middle of a square from its corners, then the middles of its sides from what surrounds them. */
    private void divide(float[] rough, int x, int y, int half, float range) {
        rough[at(x + half, y + half)] = noisy(rough[at(x, y)], rough[at(x + 2 * half, y)],
                rough[at(x + 2 * half, y + 2 * half)], rough[at(x, y + 2 * half)], range);
        int[][] sides = {{x + half, y}, {x, y + half}, {x + 2 * half, y + half}, {x + half, y + 2 * half}};
        for (int[] side : sides) {
            int u = side[0];
            int v = side[1];
            rough[at(u, v)] = noisy(rough[at(u - half, v)], rough[at(u + half, v)],
                    rough[at(u, v - half)], rough[at(u, v + half)], range);
        }
    }

    private float noisy(float a, float b, float c, float d, float range) {
        return (a + b + c + d) / 4f + range * ((random() & 255) - 127);
    }

    private static int at(int x, int y) {
        return (x & 255) + (y & 255) * SIDE;
    }
}
