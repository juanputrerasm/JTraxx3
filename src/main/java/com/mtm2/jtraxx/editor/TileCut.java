package com.mtm2.jtraxx.editor;

/**
 * How a picture is cut into textures: Cut Textures from Bitmap of Traxx.
 *
 * @param size 64 or 256
 * @param overlap neighbours share 4 pixels. MTM2 leaves out the outer 2 of every texture, so the edges meet
 */
public record TileCut(int left, int top, int size, boolean overlap, int rows, int columns) {
    public static final int MAX_SIDE = 16;
    public static final int MAX_BASE_NAME = 6;
    private static final int SHARED = 4;

    /** The most tiles that fit in a width or a height, from 1 to 16. */
    public static int most(int extent, int offset, int size, boolean overlap) {
        int room = extent - offset;
        int fit = overlap ? (room - SHARED) / (size - SHARED) : room / size;
        return Math.max(1, Math.min(MAX_SIDE, fit));
    }

    /** From one texture to the next. */
    public int step() {
        return overlap ? size - SHARED : size;
    }

    public int x(int column) {
        return left + column * step();
    }

    public int y(int row) {
        return top + row * step();
    }

    /** The name of a texture without extension: the base, then column and row as hexadecimal digits. */
    public static String name(String base, int column, int row) {
        return base + Integer.toHexString(column) + Integer.toHexString(row);
    }

    /** The pixels of one texture out of a picture of {@code width} pixels across. */
    public byte[] cut(byte[] picture, int width, int column, int row) {
        byte[] tile = new byte[size * size];
        for (int y = 0; y < size; y++) {
            System.arraycopy(picture, x(column) + (y(row) + y) * width, tile, y * size, size);
        }
        return tile;
    }
}
