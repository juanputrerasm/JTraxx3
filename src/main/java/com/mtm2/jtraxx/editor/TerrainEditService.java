package com.mtm2.jtraxx.editor;

/**
 * Terrain edit helpers that are independent of Swing controls.
 */
public final class TerrainEditService {

    public byte[] ensureRawTerrain(byte[] rawData, int cells) {
        int required = Math.max(0, cells) * Math.max(0, cells);
        if (rawData != null && rawData.length >= required) {
            return rawData;
        }
        return new byte[required];
    }
}
