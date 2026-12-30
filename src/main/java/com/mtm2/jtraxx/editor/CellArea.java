package com.mtm2.jtraxx.editor;

/** A rectangle of map cells, both corners included. */
public record CellArea(int left, int bottom, int right, int top) {

    public static CellArea cell(int x, int y) {
        return new CellArea(x, y, x, y);
    }

    /** The paint brush around a cell, pushed back onto the map at its edges as Traxx does. */
    public static CellArea brush(int x, int y, int width, int height, int side) {
        int left = Math.max(0, Math.min(side - width, x - (width >> 1)));
        int bottom = Math.max(0, Math.min(side - height, y - (height >> 1)));
        return new CellArea(left, bottom, Math.min(side, left + width) - 1, Math.min(side, bottom + height) - 1);
    }

    /** Shift+click: from the corner first clicked to the cell. Traxx keeps the lower left corner as that one. */
    public CellArea extendedTo(int x, int y) {
        return new CellArea(
                Math.min(left, x), Math.min(bottom, y), x < left ? left : x, y < bottom ? bottom : y);
    }

    public int width() {
        return right - left + 1;
    }

    public int height() {
        return top - bottom + 1;
    }

    public boolean isSingleCell() {
        return left == right && bottom == top;
    }

    public boolean contains(int x, int y) {
        return x >= left && x <= right && y >= bottom && y <= top;
    }
}
