package com.mtm2.jtraxx.editor;

import com.mtm2.jtraxx.domain.track.TrackTerrain;

/**
 * Terrain edit helpers that are independent of Swing controls.
 */
public final class TerrainEditService {

    /**
     * Ensures {@link TrackTerrain#getRawData()} is large enough for the grid; when expanded, runs
     * {@link TrackTerrain#applyBlobInference(TrackTerrain, byte[], byte[])} with current CLR/LTE.
     */
    public byte[] ensureRawTerrain(TrackTerrain terrain, int gridCells) {
        int cells = gridCells * gridCells;
        int bpc = terrain.getRawBytesPerCell();
        int need = cells * bpc;
        byte[] raw = terrain.getRawData();
        if (raw == null || raw.length < need) {
            raw = new byte[need];
            terrain.setRawData(raw);
            TrackTerrain.applyBlobInference(terrain, terrain.getClrData(), terrain.getLteData());
        }
        return raw;
    }

    public TerrainEditBrushGrid buildBrushGrid(
            TerrainBrushTool tool,
            int sourceWidth,
            int sourceHeight,
            int orientationSliderValue,
            int curvatureSliderValue,
            int altitude) {
        if (tool == TerrainBrushTool.SINGLE) {
            return new TerrainEditBrushGrid(1, 1, new int[] { altitude });
        }
        double arg = Math.PI * orientationSliderValue / 4.0;
        double sinArg = 10.0 * Math.sin(arg);
        double cosArg = 10.0 * Math.cos(arg);
        int width = Math.min(24, (int) ((Math.abs(cosArg * sourceWidth) + Math.abs(sinArg * sourceHeight)) / 10.0));
        int height = Math.min(24, (int) ((Math.abs(sinArg * sourceWidth) + Math.abs(cosArg * sourceHeight)) / 10.0));
        width = Math.max(1, width);
        height = Math.max(1, height);
        int[] values = new int[width * height];
        int halfWidth = (width - 1) / 2;
        int halfHeight = (height - 1) / 2;
        int sourceHalfWidth = Math.max(1, (sourceWidth - 1) / 2);
        int sourceHalfHeight = Math.max(1, (sourceHeight - 1) / 2);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                double roti = cosArg * (x - halfWidth) - sinArg * (y - halfHeight);
                double rotj = sinArg * (x - halfWidth) + cosArg * (y - halfHeight);
                int ii = roundLegacy(roti);
                int jj = roundLegacy(rotj);
                int absI = Math.abs(ii);
                int absJ = Math.abs(jj);
                double value = switch (tool) {
                    case RAISE -> altitude;
                    case HILL -> Math.signum(altitude == 0 ? 1 : altitude)
                            * Math.sqrt(bell(altitude, absI, sourceHalfWidth, 0.09)
                                    * bell(altitude, absJ, sourceHalfHeight, 0.09));
                    case SLOPE -> Math.max(0.0, (0.1 * altitude * (10.0 * sourceHalfWidth + roti)) / sourceWidth);
                    case MOUND -> bell(altitude, absI, sourceHalfWidth, 0.06);
                    case BUMPS -> altitude * ((x * 73 + y * 151 + 41) & 255) / 255.0;
                    case SMOOTH, PLANE, SINGLE -> 0.0;
                };
                if (absI > 10 * (sourceHalfWidth + 1) || absJ > 10 * (sourceHalfHeight + 1)) {
                    value = 0.0;
                }
                if (tool != TerrainBrushTool.RAISE && tool != TerrainBrushTool.SMOOTH && tool != TerrainBrushTool.SINGLE) {
                    value = applyTerrainCurvature(value, altitude, curvatureSliderValue);
                }
                values[x + y * width] = roundLegacy(value);
            }
        }
        return new TerrainEditBrushGrid(width, height, values);
    }

    public int smoothNeighborAverageHeight(TrackTerrain terrain, int gridCells, int gridX, int gridY) {
        if (gridX < 1 || gridX > gridCells - 2 || gridY < 1 || gridY > gridCells - 2) {
            return terrain.sampleLegacyHeightWholeAt(clamp(gridX, 0, gridCells - 1), clamp(gridY, 0, gridCells - 1));
        }
        return (terrain.sampleLegacyHeightWholeAt(gridX, gridY + 1)
                        + terrain.sampleLegacyHeightWholeAt(gridX, gridY - 1)
                        + terrain.sampleLegacyHeightWholeAt(gridX + 1, gridY)
                        + terrain.sampleLegacyHeightWholeAt(gridX - 1, gridY))
                / 4;
    }

    public int previewBrushHeight(
            TrackTerrain terrain,
            int gridCells,
            TerrainBrushTool tool,
            int gridX,
            int gridY,
            int editX,
            int editY,
            TerrainEditBrushGrid editGrid,
            int terrainAltitude) {
        int gMax = gridCells - 1;
        int current = terrain.sampleLegacyHeightWholeAt(clamp(gridX, 0, gMax), clamp(gridY, 0, gMax));
        if (tool == TerrainBrushTool.SMOOTH) {
            return smoothNeighborAverageHeight(terrain, gridCells, gridX, gridY);
        }
        if (tool == TerrainBrushTool.PLANE) {
            return clamp(terrainAltitude, 0, 255);
        }
        if (tool == TerrainBrushTool.SINGLE) {
            return clamp(current + terrainAltitude, 0, 255);
        }
        return clamp(current + editGrid.valueAt(editX, editY), 2, 255);
    }

    public void applyBrushToTerrain(
            TrackTerrain terrain,
            int gridCells,
            int pickGridX,
            int pickGridY,
            TerrainEditBrushGrid editGrid,
            TerrainBrushTool tool,
            int terrainAltitude) {
        if (tool == TerrainBrushTool.SINGLE) {
            return;
        }
        ensureRawTerrain(terrain, gridCells);
        int halfWidth = (editGrid.width() - 1) / 2;
        int halfHeight = (editGrid.height() - 1) / 2;
        int gMax = gridCells - 1;
        for (int y = 0; y < editGrid.height(); y++) {
            int gy = pickGridY + y - halfHeight;
            if (gy < 0 || gy > gMax) {
                continue;
            }
            for (int x = 0; x < editGrid.width(); x++) {
                int gx = pickGridX + x - halfWidth;
                if (gx < 0 || gx > gMax) {
                    continue;
                }
                int cellIndex = gx + gy * gridCells;
                int next = previewBrushHeight(terrain, gridCells, tool, gx, gy, x, y, editGrid, terrainAltitude);
                terrain.writeHeightByte(cellIndex, next);
            }
        }
    }

    public void raiseAllTerrain(TrackTerrain terrain, int gridCells, int delta, boolean clip) {
        ensureRawTerrain(terrain, gridCells);
        int cells = gridCells * gridCells;
        for (int i = 0; i < cells; i++) {
            int current = terrain.sampleHeightByte(i);
            int next = current + delta;
            if (clip) {
                next = clamp(next, 0, 255);
            } else {
                next = next & 0xFF;
            }
            terrain.writeHeightByte(i, next);
        }
    }

    public void applySinglePointDelta(TrackTerrain terrain, int gridCells, int gridX, int gridY, int delta) {
        ensureRawTerrain(terrain, gridCells);
        int cellIndex = gridX + gridY * gridCells;
        terrain.writeHeightByte(
                cellIndex, clamp(terrain.sampleHeightByte(cellIndex) + delta, 0, 255));
    }

    private static double bell(int altitude, int distance, int halfSize, double scale) {
        return altitude * Math.exp(-scale * (distance * distance) / (double) Math.max(1, halfSize * halfSize));
    }

    private static double applyTerrainCurvature(double value, int altitude, int curvatureSliderValue) {
        if (curvatureSliderValue == 3 || altitude == 0 || value == 0.0) {
            return value;
        }
        double power = switch (curvatureSliderValue) {
            case 0 -> 0.2;
            case 1 -> 0.5;
            case 2 -> 0.75;
            case 4 -> 1.4;
            case 5 -> 2.0;
            case 6 -> 3.0;
            default -> 1.0;
        };
        double normalized = value / altitude;
        if (normalized < 0.0) {
            return value;
        }
        return altitude * Math.pow(normalized, power);
    }

    private static int roundLegacy(double value) {
        return value < 0.0 ? (int) (value - 0.499) : (int) (value + 0.499);
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
