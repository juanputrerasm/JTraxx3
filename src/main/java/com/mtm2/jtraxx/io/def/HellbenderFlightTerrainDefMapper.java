package com.mtm2.jtraxx.io.def;

import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.render.api.ViewportDefinition;

/**
 * Hellbender DEF horizontal {@code X} / {@code Z}: 16.16 fixed point → {@code world = raw / 65536};
 * {@code groundXZScale = 8}; {@code cellIdx = (world - worldMin) / groundXZScale}.
 *
 * <p><strong>Stage 1 — RAW terrain grid:</strong> uses {@link TrackDocument#terrainGridCells()} from loaded RAW (e.g. MORBOS
 * 128×128). Corner editor pixels: {@code editorTerrain = round((terrainGridCells() - 1 - cellIdx) * GRID_CELL_SIZE)}.
 *
 * <p><strong>Stage 2 — 180° at cell granularity:</strong> {@code cell = editorTerrain / GRID_CELL_SIZE}, then
 * {@code cell' = (63 - floorMod(cell, 64))}, {@code editor = cell' * GRID_CELL_SIZE}. This matches the known baseline where
 * objects cover ~¼ of the map (next step will fix span).
 *
 * <p>{@link TrackDocument#getHellbenderWorldMinX()} / {@code Z} come from ground boxes, placements, and world {@code 0}
 * (see {@link TvDefLoader}). DEF {@code Y} is not used here.
 */
public final class HellbenderFlightTerrainDefMapper {

    /** Divisor for DEF X/Z 16.16 fixed point → world units. */
    public static final double DEF_FIXED_DIVISOR = 65536.0;

    /** Hellbender ground XZ scale: world units per terrain grid step (matches engine). */
    public static final double GROUND_XZ_SCALE = 8.0;

    /**
     * Gameplay cell ring used only for the Hellbender 180° remap ({@code floorMod(cell, 64)}); not the RAW heightfield size.
     */
    public static final int HELLBENDER_DEF_PLACEMENT_GRID_CELLS = 64;

    private static final int CELL = ViewportDefinition.GRID_CELL_SIZE;

    private HellbenderFlightTerrainDefMapper() {}

    /** World span along one axis implied by {@code terrainCells} RAW steps: {@code (cells - 1) × ground scale}. */
    public static double nominalWorldSpanTerrainCells(int terrainCells) {
        int g = Math.max(1, terrainCells);
        return Math.max(0, g - 1) * GROUND_XZ_SCALE;
    }

    /** World X from raw DEF X. */
    public static double defXToWorldX(int defX) {
        return defX / DEF_FIXED_DIVISOR;
    }

    /** World Z from raw DEF Z. */
    public static double defZToWorldZ(int defZ) {
        return defZ / DEF_FIXED_DIVISOR;
    }

    /** Editor X from DEF X (horizontal map axis). */
    public static int mapEditorX(TrackDocument document, int defX) {
        ensureWorldBounds(document);
        double cellIdx = (defXToWorldX(defX) - document.getHellbenderWorldMinX()) / GROUND_XZ_SCALE;
        int editorTerrain = terrainFlipToEditorPixels(document, cellIdx);
        return hellbenderGameplayCellFlip(editorTerrain);
    }

    /** Editor map Y from DEF Z (horizontal map axis; DEF Y is height only). */
    public static int mapEditorY(TrackDocument document, int defZ) {
        ensureWorldBounds(document);
        double cellIdx = (defZToWorldZ(defZ) - document.getHellbenderWorldMinZ()) / GROUND_XZ_SCALE;
        int editorTerrain = terrainFlipToEditorPixels(document, cellIdx);
        return hellbenderGameplayCellFlip(editorTerrain);
    }

    private static int terrainFlipToEditorPixels(TrackDocument document, double cellIdx) {
        double maxIdx = Math.max(0, document.terrainGridCells() - 1);
        double flipped = maxIdx - cellIdx;
        return (int) Math.round(flipped * CELL);
    }

    private static int hellbenderGameplayCellFlip(int editorTerrainCornerPx) {
        int g = HELLBENDER_DEF_PLACEMENT_GRID_CELLS;
        int cell = Math.floorDiv(editorTerrainCornerPx, CELL);
        int cellMod = Math.floorMod(cell, g);
        int flippedCell = (g - 1) - cellMod;
        return flippedCell * CELL;
    }

    private static void ensureWorldBounds(TrackDocument document) {
        if (!document.isHellbenderWorldBoundsSet()) {
            int grid = Math.max(1, document.terrainGridCells());
            double span = Math.max(0, grid - 1) * GROUND_XZ_SCALE;
            document.setHellbenderWorldBounds(0.0, 0.0, span, span);
        }
    }
}
