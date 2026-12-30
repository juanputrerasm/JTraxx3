package com.mtm2.jtraxx.domain.track;

public final class TrackTerrain {
    /** Square terrain heightfield dimension in cells (MTM2 default 256; some CPR tracks use 512, etc.). */
    private int gridSize = 256;
    /** 1 = classic MTM byte heights; 2 = little-endian uint16 per cell (observed in some CPR RAW files). */
    private int rawBytesPerCell = 1;
    /**
     * {@code CLR} bytes per terrain cell: {@code 2} for MTM/CPR (texture index + alignment), {@code 1} for
     * TV-family flight maps (single texture id per cell, 256×256 = 65536-byte {@code CLR}).
     */
    private int clrBytesPerCell = 2;
    private String rawName;
    private String clrName;
    private String lteName;
    private byte[] rawData;
    private byte[] clrData;
    private byte[] lteData;
    /** Min/max {@link #sampleLegacyHeightWhole} over RAW; used to stretch 16-bit heights into 0–255 for UI. */
    private int rawLegacyWholeMin = 0;
    private int rawLegacyWholeMax = 255;

    public int getRawLegacyWholeMin() {
        return rawLegacyWholeMin;
    }

    public int getRawLegacyWholeMax() {
        return rawLegacyWholeMax;
    }

    public int getGridSize() {
        return gridSize;
    }

    public void setGridSize(int gridSize) {
        if (gridSize >= 8 && gridSize <= 2048) {
            this.gridSize = gridSize;
        } else {
            this.gridSize = 256;
        }
    }

    public int getRawBytesPerCell() {
        return rawBytesPerCell;
    }

    public void setRawBytesPerCell(int rawBytesPerCell) {
        this.rawBytesPerCell = rawBytesPerCell == 2 ? 2 : 1;
    }

    public int getClrBytesPerCell() {
        return clrBytesPerCell;
    }

    public void setClrBytesPerCell(int clrBytesPerCell) {
        this.clrBytesPerCell = clrBytesPerCell == 1 ? 1 : 2;
    }

    public int rawCellCount() {
        return gridSize * gridSize;
    }

    public int expectedRawDataBytes() {
        return rawCellCount() * rawBytesPerCell;
    }

    /**
     * The height of a grid point, in steps of two feet. An 8-bit terrain stores just that. The 16-bit one of CART
     * Precision Racing stores steps of four feet with six fraction bits.
     */
    public float sampleHeight(int cellIndex) {
        if (!isRawCellSampleable(cellIndex)) {
            return 0;
        }
        int at = cellIndex * rawBytesPerCell;
        int low = Byte.toUnsignedInt(rawData[at]);
        return rawBytesPerCell == 1 ? low : (low | Byte.toUnsignedInt(rawData[at + 1]) << 8) / 32f;
    }

    /** {@link #sampleHeight} without its fraction. */
    public int sampleLegacyHeightWhole(int cellIndex) {
        return (int) sampleHeight(cellIndex);
    }

    /**
     * The ground's height at a point, as Traxx's InterpolateRawAtPoint: every cell is two triangles, and in every other
     * cell they meet on the other diagonal.
     *
     * @param worldX in units of 64 a cell
     */
    public int interpolateHeightAt(int worldX, int worldY) {
        int x = Math.floorMod(worldX >> 6, gridSize);
        int y = Math.floorMod(worldY >> 6, gridSize);
        float corner = sampleHeight(x + y * gridSize);
        if (x == gridSize - 1 || y == gridSize - 1) {
            return (int) corner;
        }
        float right = sampleHeight(x + 1 + y * gridSize);
        float up = sampleHeight(x + (y + 1) * gridSize);
        float across = sampleHeight(x + 1 + (y + 1) * gridSize);
        float fx = (worldX & 63) / 64f;
        float fy = (worldY & 63) / 64f;
        float height;
        if (((x + y) & 1) != 0) {
            height = fx + fy <= 1
                    ? corner + (right - corner) * fx + (up - corner) * fy
                    : across + (up - across) * (1 - fx) + (right - across) * (1 - fy);
        } else {
            height = fx >= fy
                    ? corner + (right - corner) * fx + (across - right) * fy
                    : corner + (across - up) * fx + (up - corner) * fy;
        }
        return (int) height;
    }

    public int sampleLegacyHeightWholeAt(int gridX, int gridY) {
        if (gridX < 0 || gridY < 0 || gridX >= gridSize || gridY >= gridSize) {
            return 0;
        }
        return sampleLegacyHeightWhole(gridX + gridY * gridSize);
    }

    /**
     * Height sample 0–255 for minimap, palette fallbacks, and terrain tools. For 16-bit RAW, values are
     * linearly mapped from {@link #rawLegacyWholeMin}..{@link #rawLegacyWholeMax} after
     * {@link #applyBlobInference} (or equivalent) refreshes that range.
     */
    public int sampleHeightByte(int cellIndex) {
        int whole = sampleLegacyHeightWhole(cellIndex);
        if (rawBytesPerCell == 1) {
            return Math.min(255, whole);
        }
        int span = rawLegacyWholeMax - rawLegacyWholeMin;
        if (span <= 0) {
            return Math.min(255, whole);
        }
        return Math.min(255, (int) Math.round((whole - rawLegacyWholeMin) * 255.0 / span));
    }

    public int sampleHeightByteAt(int gridX, int gridY) {
        if (gridX < 0 || gridY < 0 || gridX >= gridSize || gridY >= gridSize) {
            return 0;
        }
        return sampleHeightByte(gridX + gridY * gridSize);
    }

    /** Recompute {@link #rawLegacyWholeMin}/{@link #rawLegacyWholeMax} from current RAW layout (call after load or layout change). */
    public void refreshRawLegacyHeightStats() {
        rawLegacyWholeMin = 0;
        rawLegacyWholeMax = 255;
        if (rawData == null || rawBytesPerCell < 1) {
            return;
        }
        int cells = gridSize * gridSize;
        int min = Integer.MAX_VALUE;
        int max = Integer.MIN_VALUE;
        boolean any = false;
        for (int i = 0; i < cells; i++) {
            if (!isRawCellSampleable(i)) {
                continue;
            }
            int h = sampleLegacyHeightWhole(i);
            min = Math.min(min, h);
            max = Math.max(max, h);
            any = true;
        }
        if (any) {
            rawLegacyWholeMin = min;
            rawLegacyWholeMax = max;
        }
    }

    public boolean isRawCellSampleable(int cellIndex) {
        if (rawData == null || cellIndex < 0) {
            return false;
        }
        return cellIndex * rawBytesPerCell + rawBytesPerCell <= rawData.length;
    }

    /** Writes a 0–255 height sample; 16-bit cells use low byte with high byte cleared. */
    public void writeHeightByte(int cellIndex, int height0to255) {
        if (rawData == null || cellIndex < 0) {
            return;
        }
        int h = Math.min(255, Math.max(0, height0to255));
        int off = cellIndex * rawBytesPerCell;
        if (off + rawBytesPerCell > rawData.length) {
            return;
        }
        if (rawBytesPerCell == 1) {
            rawData[off] = (byte) h;
        } else {
            rawData[off] = (byte) h;
            rawData[off + 1] = 0;
        }
    }

    /**
     * Sets grid and RAW stride from RAW when it is a perfect square; otherwise grid from CLR/LTE with 8-bit RAW.
     */
    public static void applyBlobInference(TrackTerrain terrain, byte[] clr, byte[] lte) {
        byte[] raw = terrain.getRawData();
        TerrainRawLayout fromRaw = tryInferRawLayout(raw);
        if (fromRaw != null) {
            terrain.setGridSize(fromRaw.gridSide);
            terrain.setRawBytesPerCell(fromRaw.bytesPerCell);
        } else {
            terrain.setRawBytesPerCell(1);
            Integer fromClr = squareSideFromBytes(clr, 2);
            if (fromClr != null) {
                terrain.setGridSize(fromClr);
            } else {
                Integer fromClr8 = squareSideFromBytes(clr, 1);
                if (fromClr8 != null) {
                    terrain.setGridSize(fromClr8);
                } else {
                    Integer fromLte = squareSideFromBytes(lte, 7);
                    if (fromLte != null) {
                        terrain.setGridSize(fromLte);
                    } else {
                        terrain.setGridSize(256);
                    }
                }
            }
        }
        inferClrBytesPerCell(terrain);
        terrain.refreshRawLegacyHeightStats();
    }

    private static void inferClrBytesPerCell(TrackTerrain terrain) {
        byte[] clr = terrain.getClrData();
        int g = terrain.getGridSize();
        if (g < 8 || clr == null) {
            terrain.setClrBytesPerCell(2);
            return;
        }
        int cells = g * g;
        if (clr.length == cells) {
            terrain.setClrBytesPerCell(1);
        } else if (clr.length == cells * 2) {
            terrain.setClrBytesPerCell(2);
        } else {
            terrain.setClrBytesPerCell(2);
        }
    }

    private static TerrainRawLayout tryInferRawLayout(byte[] raw) {
        if (raw == null || raw.length < 64 * 64) {
            return null;
        }
        Integer eight = squareSideFromBytes(raw, 1);
        if (eight != null) {
            return new TerrainRawLayout(eight, 1);
        }
        Integer sixteen = squareSideFromBytes(raw, 2);
        if (sixteen != null) {
            return new TerrainRawLayout(sixteen, 2);
        }
        return null;
    }

    private record TerrainRawLayout(int gridSide, int bytesPerCell) {}

    private static Integer squareSideFromBytes(byte[] data, int bytesPerCell) {
        if (data == null || bytesPerCell < 1 || data.length % bytesPerCell != 0) {
            return null;
        }
        int cells = data.length / bytesPerCell;
        int n = (int) Math.round(Math.sqrt(cells));
        if (n * n != cells || n < 64 || n > 2048) {
            return null;
        }
        return n;
    }

    public String getRawName() {
        return rawName;
    }

    public void setRawName(String rawName) {
        this.rawName = rawName;
    }

    public String getClrName() {
        return clrName;
    }

    public void setClrName(String clrName) {
        this.clrName = clrName;
    }

    public String getLteName() {
        return lteName;
    }

    public void setLteName(String lteName) {
        this.lteName = lteName;
    }

    public byte[] getRawData() {
        return rawData;
    }

    public void setRawData(byte[] rawData) {
        this.rawData = rawData;
    }

    public byte[] getClrData() {
        return clrData;
    }

    public void setClrData(byte[] clrData) {
        this.clrData = clrData;
    }

    public byte[] getLteData() {
        return lteData;
    }

    public void setLteData(byte[] lteData) {
        this.lteData = lteData;
    }
}


