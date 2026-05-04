package com.mtm2.jtraxx.domain.track;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class TrackTerrainTest {
    @Test
    void infersEightBitSquareRawLayout() {
        TrackTerrain terrain = new TrackTerrain();
        terrain.setRawData(new byte[64 * 64]);
        terrain.getRawData()[10] = (byte) 123;

        TrackTerrain.applyBlobInference(terrain, null, null);

        assertEquals(64, terrain.getGridSize());
        assertEquals(1, terrain.getRawBytesPerCell());
        assertEquals(123, terrain.sampleLegacyHeightWhole(10));
        assertEquals(123, terrain.sampleHeightByte(10));
    }

    @Test
    void infersSixteenBitSquareRawLayoutAndSamplesLegacyHeight() {
        TrackTerrain terrain = new TrackTerrain();
        byte[] raw = new byte[64 * 64 * 2];
        raw[0] = 64;
        raw[2] = 0;
        raw[3] = 1;
        terrain.setRawData(raw);

        TrackTerrain.applyBlobInference(terrain, null, null);

        assertEquals(64, terrain.getGridSize());
        assertEquals(2, terrain.getRawBytesPerCell());
        assertEquals(64, terrain.sampleLegacyHeightWhole(0));
        assertEquals(4, terrain.sampleLegacyHeightWhole(1));
    }
}
