package com.mtm2.jtraxx.io.def;

import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.render.api.ViewportDefinition;

/**
 * Hellbender DEF horizontal {@code X} / {@code Z}: 16.16 fixed point → {@code world = raw / 65536};
 * {@code groundXZScale = 8}; {@code cellIdx = floorMod(world / groundXZScale, terrainCells)}.
 *
 * <p>Editor placement uses the wrapped terrain cell directly: {@code editor = cellIdx * GRID_CELL_SIZE}. DEF {@code Y}
 * is not used for horizontal projection; use {@link #mapLegacyHeightFromDefY(int)} for placement height only.
 */
public final class HellbenderFlightTerrainDefMapper {

    /** Divisor for DEF X/Z 16.16 fixed point → world units. */
    public static final double DEF_FIXED_DIVISOR = 65536.0;

    /** Hellbender ground XZ scale: world units per terrain grid step (matches engine). */
    public static final double GROUND_XZ_SCALE = 8.0;

    private static final int CELL = ViewportDefinition.GRID_CELL_SIZE;

    private HellbenderFlightTerrainDefMapper() {}

    /** World X from raw DEF X. */
    public static double defXToWorldX(int defX) {
        return defX / DEF_FIXED_DIVISOR;
    }

    /** World Z from raw DEF Z. */
    public static double defZToWorldZ(int defZ) {
        return defZ / DEF_FIXED_DIVISOR;
    }

    /**
     * Legacy editor {@code position[2]} from raw DEF placement {@code Y} only: 16.16 fixed point (same divisor as
     * horizontal), no terrain sample and no definition-block offset.
     */
    public static int mapLegacyHeightFromDefY(int rawDefY) {
        return (int) Math.round(rawDefY / DEF_FIXED_DIVISOR);
    }

    /** Editor X from DEF X (horizontal map axis). */
    public static int mapEditorX(TrackDocument document, int defX) {
        return mapEditorCoordinate(defXToWorldX(defX), document.terrainGridCells());
    }

    /** Editor map Y from DEF Z (horizontal map axis; DEF Y is height only). */
    public static int mapEditorY(TrackDocument document, int defZ) {
        return mapEditorCoordinate(defZToWorldZ(defZ), document.terrainGridCells());
    }

    /** Maps a possibly out-of-range terrain cell index into {@code [0, terrainCells)}. */
    private static double wrapTerrainCellIndex(double cellIdx, int terrainCells) {
        if (terrainCells <= 0) {
            return 0;
        }
        return cellIdx - Math.floor(cellIdx / terrainCells) * terrainCells;
    }

    private static int mapEditorCoordinate(double world, int terrainCells) {
        double cellIdx = wrapTerrainCellIndex(world / GROUND_XZ_SCALE, terrainCells);
        return (int) Math.round(cellIdx * CELL);
    }
}
