package com.mtm2.jtraxx.render.gpu;

/** The texture corner a cell or ground box face corner samples: PolyTextureAlignment in TraxxView.cpp. */
final class TileCorners {
    private TileCorners() {
    }

    static float[] uv(int corner, int word, int textureSide) {
        int b = corner;
        if ((word & 0x1000) != 0) {
            b = (3 - b) & 3;
        }
        if ((word & 0x2000) != 0) {
            b = (1 - b) & 3;
        }
        b = (((word >> 14) & 3) + b) & 3;
        float near = 2;
        float far = textureSide >= 256 ? 253 : 62;
        float size = textureSide >= 256 ? 256 : 64;
        return new float[] {(b == 1 || b == 2 ? far : near) / size, (b < 2 ? far : near) / size};
    }
}
