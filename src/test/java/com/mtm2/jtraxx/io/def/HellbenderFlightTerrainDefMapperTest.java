package com.mtm2.jtraxx.io.def;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackDocument.TrackOrigin;
import org.junit.jupiter.api.Test;

class HellbenderFlightTerrainDefMapperTest {

    /** 256 RAW: terrain flip then full-grid 180° remap ({@code floorMod(cell, terrainCells)}). */
    @Test
    void terrainFlipThenFullGridGameplayRemap_256Raw() {
        TrackDocument doc = new TrackDocument();
        doc.setTrackOrigin(TrackOrigin.HELLBENDER);
        doc.getTerrain().setGridSize(256);
        double span = (256 - 1) * HellbenderFlightTerrainDefMapper.GROUND_XZ_SCALE;
        doc.setHellbenderWorldBounds(0.0, 0.0, span, span);
        assertEquals(0, HellbenderFlightTerrainDefMapper.mapEditorX(doc, 0));
        assertEquals(0, HellbenderFlightTerrainDefMapper.mapEditorY(doc, 0));
        int eightWorldUnits = 8 * (int) HellbenderFlightTerrainDefMapper.DEF_FIXED_DIVISOR;
        assertEquals(64, HellbenderFlightTerrainDefMapper.mapEditorX(doc, eightWorldUnits));
        assertEquals(64, HellbenderFlightTerrainDefMapper.mapEditorY(doc, eightWorldUnits));
        int lastCellCornerWorld = (int) Math.round(255 * 8.0 * HellbenderFlightTerrainDefMapper.DEF_FIXED_DIVISOR);
        assertEquals(16320, HellbenderFlightTerrainDefMapper.mapEditorX(doc, lastCellCornerWorld));
        assertEquals(16320, HellbenderFlightTerrainDefMapper.mapEditorY(doc, lastCellCornerWorld));
    }

    /** MORBOS-sized RAW (128×128): full-grid stage-2 remap; extent follows terrain grid. */
    @Test
    void terrainFlipThenFullGridGameplayRemap_128Raw_morbosCheckpoint() {
        TrackDocument doc = new TrackDocument();
        doc.setTrackOrigin(TrackOrigin.HELLBENDER);
        doc.getTerrain().setGridSize(128);
        double span = (128 - 1) * HellbenderFlightTerrainDefMapper.GROUND_XZ_SCALE;
        doc.setHellbenderWorldBounds(0.0, 0.0, span, span);
        assertEquals(0, HellbenderFlightTerrainDefMapper.mapEditorX(doc, 0));
        int lastCellCornerWorld = (int) Math.round(127 * 8.0 * HellbenderFlightTerrainDefMapper.DEF_FIXED_DIVISOR);
        assertEquals(8128, HellbenderFlightTerrainDefMapper.mapEditorX(doc, lastCellCornerWorld));
    }

    @Test
    void terrainCell54ThroughGameplayFlip_256Raw() {
        TrackDocument doc = new TrackDocument();
        doc.setTrackOrigin(TrackOrigin.HELLBENDER);
        doc.getTerrain().setGridSize(256);
        double span = (256 - 1) * HellbenderFlightTerrainDefMapper.GROUND_XZ_SCALE;
        doc.setHellbenderWorldBounds(0.0, 0.0, span, span);
        int defCell201 = 201 * 8 * (int) HellbenderFlightTerrainDefMapper.DEF_FIXED_DIVISOR;
        assertEquals(12864, HellbenderFlightTerrainDefMapper.mapEditorX(doc, defCell201));
    }
}
