package com.mtm2.jtraxx.editor;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mtm2.jtraxx.app.TrackFileService;
import com.mtm2.jtraxx.domain.track.TrackTerrain;
import org.junit.jupiter.api.Test;

/** The expected heights are worked out by hand from MakeEditGrid and ApplyEditGrid. */
class TerrainEditServiceTest {
    private final TerrainEditService service = new TerrainEditService();
    private final TrackTerrain terrain = new TrackFileService().createNewTrack(true).getTerrain();

    private int[] middleRow(TerrainBrushTool tool, int curvature, int amplitude) {
        TerrainEditBrushGrid brush = service.buildBrushGrid(tool, 5, 5, 0, curvature, amplitude);
        assertEquals(5, brush.width());
        assertEquals(5, brush.height());
        int[] row = new int[5];
        for (int x = 0; x < 5; x++) {
            row[x] = brush.valueAt(x, 2);
        }
        return row;
    }

    @Test
    void shapesFollowTraxx() {
        assertArrayEquals(new int[] {10, 10, 10, 10, 10}, middleRow(TerrainBrushTool.RAISE, 3, 10));
        assertArrayEquals(new int[] {-10, -10, -10, -10, -10}, middleRow(TerrainBrushTool.RAISE, 3, -10));
        // 100 * sqrt(exp(-0.09 * d * d / 4)) with d = 10 and 20 tenths
        assertArrayEquals(new int[] {1, 32, 100, 32, 1}, middleRow(TerrainBrushTool.HILL, 3, 100));
        assertArrayEquals(new int[] {-1, -32, -100, -32, -1}, middleRow(TerrainBrushTool.HILL, 3, -100));
        // 100 * exp(-0.06 * d * d / 4)
        assertArrayEquals(new int[] {0, 22, 100, 22, 0}, middleRow(TerrainBrushTool.MOUND, 3, 100));
        assertArrayEquals(new int[] {0, 20, 40, 60, 80}, middleRow(TerrainBrushTool.SLOPE, 3, 100));
        assertArrayEquals(new int[] {0, 0, 0, 0, 0}, middleRow(TerrainBrushTool.SLOPE, 3, -100));
    }

    @Test
    void curvatureRaisesTheShapeToAPower() {
        // 0.2231 squared
        assertArrayEquals(new int[] {0, 5, 100, 5, 0}, middleRow(TerrainBrushTool.MOUND, 5, 100));
        assertArrayEquals(new int[] {10, 10, 10, 10, 10}, middleRow(TerrainBrushTool.RAISE, 5, 10));
        assertArrayEquals(new int[] {0, 0, 0, 0, 0}, middleRow(TerrainBrushTool.MOUND, 5, 0));
    }

    @Test
    void aTurnedBrushGrowsAndKeepsItsShape() {
        TerrainEditBrushGrid brush = service.buildBrushGrid(TerrainBrushTool.RAISE, 5, 5, 1, 3, 10);
        assertEquals(7, brush.width());
        assertEquals(7, brush.height());
        assertEquals(0, brush.valueAt(6, 6));
        assertEquals(0, brush.valueAt(6, 5));
        assertEquals(10, brush.valueAt(6, 4));
        assertEquals(10, brush.valueAt(6, 3));
        assertEquals(39, service.buildBrushGrid(TerrainBrushTool.RAISE, 39, 39, 1, 3, 10).width());
    }

    @Test
    void stampStopsAtTheLimitsAndTheMapEdge() {
        TerrainEditBrushGrid up = service.buildBrushGrid(TerrainBrushTool.RAISE, 3, 3, 0, 3, 200);
        service.stamp(terrain, TerrainBrushTool.RAISE, up, 200, 0, 0);
        assertEquals(255, terrain.sampleHeightByteAt(0, 0));
        assertEquals(255, terrain.sampleHeightByteAt(1, 1));
        assertEquals(100, terrain.sampleHeightByteAt(2, 0));
        assertEquals(100, terrain.sampleHeightByteAt(255, 0));
        TerrainEditBrushGrid down = service.buildBrushGrid(TerrainBrushTool.RAISE, 3, 3, 0, 3, -200);
        service.stamp(terrain, TerrainBrushTool.RAISE, down, -200, 50, 50);
        assertEquals(2, terrain.sampleHeightByteAt(50, 50));
        service.stamp(terrain, TerrainBrushTool.SINGLE, new TerrainEditBrushGrid(1, 1, new int[] {-200}), -200, 60, 60);
        assertEquals(0, terrain.sampleHeightByteAt(60, 60));
    }

    @Test
    void smoothWorksFromTheHeightsBeforeTheStamp() {
        terrain.writeHeightByte(50 + 50 * 256, 200);
        TerrainEditBrushGrid brush = service.buildBrushGrid(TerrainBrushTool.SMOOTH, 5, 5, 0, 3, 0);
        service.stamp(terrain, TerrainBrushTool.SMOOTH, brush, 0, 50, 50);
        assertEquals(100, terrain.sampleHeightByteAt(50, 50));
        assertEquals(125, terrain.sampleHeightByteAt(49, 50));
        assertEquals(125, terrain.sampleHeightByteAt(51, 50));
        assertEquals(125, terrain.sampleHeightByteAt(50, 51));
        assertEquals(100, terrain.sampleHeightByteAt(51, 51));
        assertEquals(100, terrain.sampleHeightByteAt(52, 50));
    }

    @Test
    void copyLeavesOutWhatIsBeyondTheEdge() {
        terrain.writeHeightByte(0, 7);
        TerrainEditService.HeightBlock block = service.copy(terrain, 3, 3, 0, 0);
        assertArrayEquals(new int[] {-1, -1, -1, -1, 7, 100, -1, 100, 100}, block.values());
        service.paste(terrain, block, 20, 20);
        assertEquals(7, terrain.sampleHeightByteAt(20, 20));
        assertEquals(100, terrain.sampleHeightByteAt(19, 19));
    }

    @Test
    void raiseAllCanAvoidClipping() {
        terrain.writeHeightByte(5, 250);
        service.raiseAll(terrain, 20, true);
        assertArrayEquals(new int[] {105, 255}, service.range(terrain));
        service.raiseAll(terrain, 20, false);
        assertArrayEquals(new int[] {125, 255}, service.range(terrain));
    }

    @Test
    void aPictureHasNorthAtTheTop() {
        byte[] pixels = new byte[256 * 256];
        pixels[3] = (byte) 200;
        service.setHeights(terrain, pixels);
        assertEquals(200, terrain.sampleHeightByteAt(3, 255));
        assertEquals(0, terrain.sampleHeightByteAt(3, 0));
    }

    @Test
    void bumpsStayBetweenZeroAndTheAmplitude() {
        for (int value : service.buildBrushGrid(TerrainBrushTool.BUMPS, 21, 21, 0, 3, 40).values()) {
            assertTrue(value >= 0 && value <= 40);
        }
    }
}
