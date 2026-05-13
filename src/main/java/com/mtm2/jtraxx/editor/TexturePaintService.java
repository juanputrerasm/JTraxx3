package com.mtm2.jtraxx.editor;

import com.mtm2.jtraxx.domain.track.TrackTerrain;
import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Texture paint helpers shared by terrain and ground-box tools.
 */
public final class TexturePaintService {

    public static int encodedTextureWithPreservedAlignment(int current, int textureIndex) {
        return (current & 0xF000) | (textureIndex & 0x0FFF);
    }

    public static int rotateEncodedTexture(int value) {
        int rotation = ((value & 0xC000) >>> 14) + 1;
        return (value & 0x3FFF) | ((rotation & 0x03) << 14);
    }

    public static int mirrorEncodedTexture(int value) {
        return value ^ 0x2000;
    }

    /**
     * Ensures {@link TrackTerrain#getClrData()} exists and is large enough for {@code gridCells}×{@code gridCells}
     * 16-bit cells; replaces with a zero array if missing or too small.
     */
    public byte[] ensureClrData(TrackTerrain terrain, int gridCells) {
        int clrBytes = Math.max(0, gridCells) * Math.max(0, gridCells) * 2;
        byte[] clr = terrain.getClrData();
        if (clr == null || clr.length < clrBytes) {
            clr = new byte[clrBytes];
            terrain.setClrData(clr);
        }
        return clr;
    }

    public void paintTextureRectangle(
            TrackTerrain terrain,
            int gridCells,
            int startX,
            int startY,
            int areaWidth,
            int areaHeight,
            int textureIndex) {
        int gMax = gridCells - 1;
        int clrBytes = gridCells * gridCells * 2;
        byte[] clr = terrain.getClrData();
        if (clr == null || clr.length < clrBytes) {
            clr = new byte[clrBytes];
            terrain.setClrData(clr);
        }
        for (int y = 0; y < areaHeight; y++) {
            for (int x = 0; x < areaWidth; x++) {
                int gridX = startX + x;
                int gridY = startY + y;
                if (gridX < 0 || gridX > gMax || gridY < 0 || gridY > gMax) {
                    continue;
                }
                int offset = (gridX + gridY * gridCells) * 2;
                int previous = Byte.toUnsignedInt(clr[offset]) | (Byte.toUnsignedInt(clr[offset + 1]) << 8);
                int next = encodedTextureWithPreservedAlignment(previous, textureIndex);
                clr[offset] = (byte) (next & 0xFF);
                clr[offset + 1] = (byte) ((next >>> 8) & 0xFF);
            }
        }
    }

    public int readTerrainTextureWord(TrackTerrain terrain, int gridCells, int gridX, int gridY) {
        byte[] clr = ensureClrData(terrain, gridCells);
        int gMax = gridCells - 1;
        int x = clamp(gridX, 0, gMax);
        int y = clamp(gridY, 0, gMax);
        int offset = (x + y * gridCells) * 2;
        return Byte.toUnsignedInt(clr[offset]) | (Byte.toUnsignedInt(clr[offset + 1]) << 8);
    }

    public void writeTerrainTextureWord(TrackTerrain terrain, int gridCells, int gridX, int gridY, int value) {
        byte[] clr = ensureClrData(terrain, gridCells);
        int gMax = gridCells - 1;
        if (gridX < 0 || gridX > gMax || gridY < 0 || gridY > gMax) {
            return;
        }
        int offset = (gridX + gridY * gridCells) * 2;
        clr[offset] = (byte) (value & 0xFF);
        clr[offset + 1] = (byte) ((value >>> 8) & 0xFF);
    }

    public void transformTerrainTextureRectangle(
            TrackTerrain terrain, int gridCells, int startX, int startY, int areaWidth, int areaHeight, boolean rotate) {
        int gMax = gridCells - 1;
        for (int y = 0; y < areaHeight; y++) {
            for (int x = 0; x < areaWidth; x++) {
                int gridX = startX + x;
                int gridY = startY + y;
                if (gridX < 0 || gridX > gMax || gridY < 0 || gridY > gMax) {
                    continue;
                }
                int value = readTerrainTextureWord(terrain, gridCells, gridX, gridY);
                value = rotate ? rotateEncodedTexture(value) : mirrorEncodedTexture(value);
                writeTerrainTextureWord(terrain, gridCells, gridX, gridY, value);
            }
        }
    }

    public int[] copyTerrainTextureWords(
            TrackTerrain terrain, int gridCells, int startX, int startY, int areaWidth, int areaHeight) {
        int[] dest = new int[Math.max(0, areaWidth) * Math.max(0, areaHeight)];
        for (int y = 0; y < areaHeight; y++) {
            for (int x = 0; x < areaWidth; x++) {
                dest[x + y * areaWidth] = readTerrainTextureWord(terrain, gridCells, startX + x, startY + y);
            }
        }
        return dest;
    }

    public void pasteTerrainTextureWords(
            TrackTerrain terrain,
            int gridCells,
            int startX,
            int startY,
            int[] words,
            int clipboardWidth,
            int clipboardHeight) {
        if (words == null) {
            return;
        }
        for (int y = 0; y < clipboardHeight; y++) {
            for (int x = 0; x < clipboardWidth; x++) {
                writeTerrainTextureWord(
                        terrain, gridCells, startX + x, startY + y, words[x + y * clipboardWidth]);
            }
        }
    }

    public void floodFillTexture(TrackTerrain terrain, int gridCells, int startX, int startY, int fillTextureIndex) {
        int gMax = gridCells - 1;
        if (startX < 0 || startX > gMax || startY < 0 || startY > gMax) {
            return;
        }
        ensureClrData(terrain, gridCells);
        int seedWord = readTerrainTextureWord(terrain, gridCells, startX, startY);
        int seedIndex = seedWord & 0x0FFF;
        if (seedIndex == (fillTextureIndex & 0x0FFF)) {
            return;
        }
        Deque<int[]> queue = new ArrayDeque<>();
        queue.add(new int[]{startX, startY});
        boolean[] visited = new boolean[gridCells * gridCells];
        visited[startX + startY * gridCells] = true;
        while (!queue.isEmpty()) {
            int[] cell = queue.poll();
            int cx = cell[0];
            int cy = cell[1];
            int current = readTerrainTextureWord(terrain, gridCells, cx, cy);
            if ((current & 0x0FFF) != seedIndex) {
                continue;
            }
            writeTerrainTextureWord(terrain, gridCells, cx, cy, encodedTextureWithPreservedAlignment(current, fillTextureIndex));
            int[][] neighbors = {{cx - 1, cy}, {cx + 1, cy}, {cx, cy - 1}, {cx, cy + 1}};
            for (int[] n : neighbors) {
                int nx = n[0];
                int ny = n[1];
                if (nx < 0 || nx > gMax || ny < 0 || ny > gMax) {
                    continue;
                }
                int idx = nx + ny * gridCells;
                if (!visited[idx]) {
                    visited[idx] = true;
                    queue.add(new int[]{nx, ny});
                }
            }
        }
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
