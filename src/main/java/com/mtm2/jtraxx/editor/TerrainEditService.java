package com.mtm2.jtraxx.editor;

import com.mtm2.jtraxx.domain.track.TrackTerrain;
import java.util.Random;

/**
 * The terrain tools, with Traxx's formulas (MakeEditGrid and ApplyEditGrid in TraxxViewEdit.cpp).
 *
 * <p>The maths is single precision, and rounding adds 0.499 and cuts, both as in Traxx: the heights come out equal.
 */
public final class TerrainEditService {
    /** A turned brush grows, but never past this many points a side. */
    public static final int MAX_BRUSH_SIDE = 39;

    private static final int BELL_LENGTH = 400;
    private static final float[] CURVE_POWER = {0.2f, 0.5f, 0.75f, 1f, 1.4f, 2f, 3f};
    private static final int NO_CURVE = 3;

    private final Random random;

    public TerrainEditService() {
        this(new Random());
    }

    TerrainEditService(Random random) {
        this.random = random;
    }

    /** Heights copied from the map; a point beyond its edge holds -1. */
    public record HeightBlock(int width, int height, int[] values) {
    }

    /**
     * The height change at each point of a brush.
     *
     * @param orientation eighths of a turn, 0 to 7
     * @param curvature 0 to 6; 3 leaves the shape as it is
     */
    public TerrainEditBrushGrid buildBrushGrid(
            TerrainBrushTool tool, int sourceWidth, int sourceHeight, int orientation, int curvature, int amplitude) {
        if (tool == TerrainBrushTool.SINGLE) {
            return new TerrainEditBrushGrid(1, 1, new int[] {amplitude});
        }
        double angle = 3.141592654 * orientation / 4.0;
        float sin = 10f * (float) Math.sin(angle);
        float cos = 10f * (float) Math.cos(angle);
        int width = side(Math.abs(cos * sourceWidth) + Math.abs(sin * sourceHeight));
        int height = side(Math.abs(sin * sourceWidth) + Math.abs(cos * sourceHeight));
        int halfWidth = (width - 1) >> 1;
        int halfHeight = (height - 1) >> 1;
        int sourceHalfWidth = (sourceWidth - 1) >> 1;
        int sourceHalfHeight = (sourceHeight - 1) >> 1;
        int[] values = new int[width * height];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int along = round(cos * (x - halfWidth) - sin * (y - halfHeight));
                int across = round(sin * (x - halfWidth) + cos * (y - halfHeight));
                int fromCentreX = Math.min(BELL_LENGTH - 1, Math.abs(along));
                int fromCentreY = Math.min(BELL_LENGTH - 1, Math.abs(across));
                float value = switch (tool) {
                    case RAISE -> amplitude;
                    case HILL -> (amplitude < 0 ? -1f : 1f) * (float) Math.sqrt(
                            bell(amplitude, fromCentreX, sourceHalfWidth, -0.09f)
                                    * bell(amplitude, fromCentreY, sourceHalfHeight, -0.09f));
                    // Traxx holds every slope value at 0 or more, so a negative slope does nothing there.
                    case SLOPE -> slope(amplitude, 10 * sourceHalfWidth + along, sourceWidth);
                    case MOUND -> bell(amplitude, fromCentreX, sourceHalfWidth, -0.06f);
                    case BUMPS -> amplitude * (float) random.nextInt(256) / 255f;
                    case SMOOTH, PLANE, SINGLE -> 0f;
                };
                if (fromCentreX > 10 * (sourceHalfWidth + 1) || fromCentreY > 10 * (sourceHalfHeight + 1)) {
                    value = 0f;
                }
                if (curvature != NO_CURVE && amplitude != 0
                        && tool != TerrainBrushTool.RAISE && tool != TerrainBrushTool.SMOOTH) {
                    value = amplitude * (float) Math.pow(value / amplitude, CURVE_POWER[curvature]);
                }
                values[x + y * width] = round(value);
            }
        }
        return new TerrainEditBrushGrid(width, height, values);
    }

    /**
     * The height a stamp around ({@code centreX}, {@code centreY}) gives to one of its points, or -1 where it leaves
     * the ground alone.
     */
    public int stampedHeight(
            TrackTerrain terrain, TerrainBrushTool tool, TerrainEditBrushGrid brush, int amplitude,
            int centreX, int centreY, int column, int row) {
        int side = terrain.getGridSize();
        int x = centreX + column - ((brush.width() - 1) >> 1);
        int y = centreY + row - ((brush.height() - 1) >> 1);
        if (x < 0 || y < 0 || x >= side || y >= side) {
            return -1;
        }
        int now = terrain.sampleHeightByteAt(x, y);
        return switch (tool) {
            case SMOOTH -> {
                boolean inside = column > 0 && row > 0 && column < brush.width() - 1 && row < brush.height() - 1
                        && x > 0 && y > 0 && x < side - 1 && y < side - 1;
                yield !inside ? -1 : (terrain.sampleHeightByteAt(x, y + 1) + terrain.sampleHeightByteAt(x, y - 1)
                        + terrain.sampleHeightByteAt(x + 1, y) + terrain.sampleHeightByteAt(x - 1, y)) >> 2;
            }
            case PLANE -> clamp(amplitude, 0, 255);
            case SINGLE -> clamp(now + amplitude, 0, 255);
            default -> clamp(now + brush.valueAt(column, row), 2, 255);
        };
    }

    /** Presses the brush onto the ground. All of it is worked out from the heights before the stamp. */
    public void stamp(
            TrackTerrain terrain, TerrainBrushTool tool, TerrainEditBrushGrid brush, int amplitude,
            int centreX, int centreY) {
        int[] heights = new int[brush.width() * brush.height()];
        for (int row = 0; row < brush.height(); row++) {
            for (int column = 0; column < brush.width(); column++) {
                heights[column + row * brush.width()] =
                        stampedHeight(terrain, tool, brush, amplitude, centreX, centreY, column, row);
            }
        }
        paste(terrain, new HeightBlock(brush.width(), brush.height(), heights), centreX, centreY);
    }

    public HeightBlock copy(TrackTerrain terrain, int width, int height, int centreX, int centreY) {
        int side = terrain.getGridSize();
        int[] values = new int[width * height];
        for (int row = 0; row < height; row++) {
            for (int column = 0; column < width; column++) {
                int x = centreX + column - ((width - 1) >> 1);
                int y = centreY + row - ((height - 1) >> 1);
                boolean onMap = x >= 0 && y >= 0 && x < side && y < side;
                values[column + row * width] = onMap ? terrain.sampleHeightByteAt(x, y) : -1;
            }
        }
        return new HeightBlock(width, height, values);
    }

    public void paste(TrackTerrain terrain, HeightBlock block, int centreX, int centreY) {
        int side = terrain.getGridSize();
        for (int row = 0; row < block.height(); row++) {
            for (int column = 0; column < block.width(); column++) {
                int x = centreX + column - ((block.width() - 1) >> 1);
                int y = centreY + row - ((block.height() - 1) >> 1);
                int value = block.values()[column + row * block.width()];
                if (value >= 0 && x >= 0 && y >= 0 && x < side && y < side) {
                    terrain.writeHeightByte(x + y * side, value);
                }
            }
        }
    }

    /**
     * Moves the whole ground up or down.
     *
     * @param avoidClip cut the change short so that no point reaches past 0 or 255
     */
    public void raiseAll(TrackTerrain terrain, int change, boolean avoidClip) {
        int cells = terrain.rawCellCount();
        if (avoidClip) {
            int[] range = range(terrain);
            change = Math.max(-range[0], Math.min(255 - range[1], change));
        }
        for (int cell = 0; cell < cells; cell++) {
            terrain.writeHeightByte(cell, clamp(terrain.sampleHeightByte(cell) + change, 0, 255));
        }
    }

    /** The lowest and the highest ground. */
    public int[] range(TrackTerrain terrain) {
        int low = 255;
        int high = 0;
        for (int cell = 0; cell < terrain.rawCellCount(); cell++) {
            int height = terrain.sampleHeightByte(cell);
            low = Math.min(low, height);
            high = Math.max(high, height);
        }
        return new int[] {low, high};
    }

    /**
     * Takes the heights from a picture as wide and high as the map.
     *
     * @param pixels rows from the top of the picture, which is the north edge of the map
     */
    public void setHeights(TrackTerrain terrain, byte[] pixels) {
        int side = terrain.getGridSize();
        for (int y = 0; y < side; y++) {
            for (int x = 0; x < side; x++) {
                terrain.writeHeightByte(x + y * side, Byte.toUnsignedInt(pixels[x + (side - 1 - y) * side]));
            }
        }
    }

    private static int side(float tenths) {
        return Math.min(MAX_BRUSH_SIDE, (int) tenths / 10);
    }

    private static float bell(int amplitude, int distance, int half, float scale) {
        if (distance == 0) {
            return amplitude;
        }
        return amplitude * (float) Math.exp(scale * (distance * distance) / (float) (half * half));
    }

    private static float slope(int amplitude, int position, int width) {
        return Math.max(0f, 0.1f * amplitude * position / width);
    }

    private static int round(float value) {
        return value < 0f ? (int) (value - 0.499f) : (int) (value + 0.499f);
    }

    private static int clamp(int value, int low, int high) {
        return Math.max(low, Math.min(high, value));
    }
}
