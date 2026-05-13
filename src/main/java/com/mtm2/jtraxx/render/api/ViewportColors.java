package com.mtm2.jtraxx.render.api;

public record ViewportColors(
        int skyTop,
        int skyBottom,
        int topDownGrid,
        int terrainWire,
        int objOutline,
        int course) {

    public static ViewportColors defaults() {
        return new ViewportColors(
                0xFF24384D,
                0xFF62708A,
                0xA0FFFFFF,
                0xFF00CC44,
                0xFFFFFFFF,
                0xFFFF4040);
    }
}
