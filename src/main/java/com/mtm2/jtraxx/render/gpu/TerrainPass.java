package com.mtm2.jtraxx.render.gpu;

import static org.lwjgl.opengl.GL33C.*;

import com.mtm2.jtraxx.domain.track.AnimatedTexture;
import com.mtm2.jtraxx.domain.track.TerrainTextureIndexCodec;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackDocument.TrackOrigin;
import com.mtm2.jtraxx.domain.track.TrackTerrain;
import com.mtm2.jtraxx.domain.track.TrackTexture;
import com.mtm2.jtraxx.render.api.ViewportDefinition;
import com.mtm2.jtraxx.render.api.ViewportDefinition.TerrainDisplayMode;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * The ground. The grids go to the GPU as they are, one texel a cell, and the shader makes the triangles, so an
 * edit costs one small upload. It draws in chunks of 32 cells, skipping those out of view.
 */
final class TerrainPass {
    static final float ALTITUDE_SCALE = 3f;
    private static final int CHUNK = 32;
    private static final int LTE_STRIDE = 7;
    /** A picture lasts this long at period 1. The file gives a speed: 65 times the period, 16384 being about 8 a second. */
    private static final double PERIOD_SECONDS = 16384.0 / (8 * 65);
    private static final int HEIGHT_UNIT = 4;
    private static final int LIGHT_UNIT = 5;
    private static final int CELL_UNIT = 6;

    private final ShaderProgram shader = ShaderProgram.create(Shaders.TERRAIN_VERTEX, Shaders.TERRAIN_FRAGMENT);
    private final int emptyVao = glGenVertexArrays();
    private final int heights = glGenTextures();
    private final int lights = glGenTextures();
    private final int cells = glGenTextures();

    private byte[] sentRaw;
    private byte[] sentLte;
    private byte[] sentClr;
    private List<TrackTexture> sentTextures = List.of();
    private String sentAnimations = "";
    private int sentLayout;
    private int sentTurns = -1;
    private int sentGeneration = -1;
    private float[] chunkLow = new float[0];
    private float[] chunkHigh = new float[0];
    private int gridSize;

    /** Sends the grids that changed since the last picture. */
    void update(TrackDocument document, ViewportDefinition view, TextureStore textures) {
        TrackTerrain terrain = document.getTerrain();
        int layout = terrain.getGridSize() * 16 + terrain.getRawBytesPerCell() * 4 + terrain.getClrBytesPerCell();
        boolean relaid = layout != sentLayout;
        sentLayout = layout;
        gridSize = terrain.getGridSize();
        if (relaid || !Arrays.equals(terrain.getRawData(), sentRaw)) {
            sentRaw = copy(terrain.getRawData());
            sendHeights(terrain);
        }
        if (relaid || !Arrays.equals(terrain.getLteData(), sentLte)) {
            sentLte = copy(terrain.getLteData());
            sendLights(terrain);
        }
        int turns = flightTurns(document, view);
        List<TrackTexture> tiles = document.getTextures();
        int[] codes = new int[tiles.size()];
        for (int i = 0; i < codes.length; i++) {
            codes[i] = textures.layer(tiles.get(i), false);
        }
        String animations = animations(document);
        if (relaid || !animations.equals(sentAnimations) || turns != sentTurns || textures.generation() != sentGeneration
                || !sentTextures.equals(tiles) || !Arrays.equals(terrain.getClrData(), sentClr)) {
            // A texture whose picture was replaced clears the store, so the codes are read again.
            for (int i = 0; i < codes.length; i++) {
                codes[i] = textures.layer(tiles.get(i), false);
            }
            animate(document, codes, textures);
            sentAnimations = animations;
            sentClr = copy(terrain.getClrData());
            sentTextures = List.copyOf(tiles);
            sentTurns = turns;
            sentGeneration = textures.generation();
            sendCells(document, codes, turns, textures.palette());
        }
    }

    private static String animations(TrackDocument document) {
        StringBuilder text = new StringBuilder();
        for (AnimatedTexture animation : document.getAnimatedTextures()) {
            text.append(animation.getPeriod()).append(animation.getFrameTextureNames());
        }
        return text.toString();
    }

    /** An animation runs in the cells of its first texture. */
    private static void animate(TrackDocument document, int[] codes, TextureStore textures) {
        Map<String, TrackTexture> byName = new HashMap<>();
        document.getTextures().forEach(texture -> byName.putIfAbsent(SceneMeshes.nameKey(texture.getName()), texture));
        for (AnimatedTexture animation : document.getAnimatedTextures()) {
            List<TrackTexture> frames = animation.getFrameTextureNames().stream()
                    .map(name -> byName.get(SceneMeshes.nameKey(name))).filter(Objects::nonNull).toList();
            int slot = frames.isEmpty() ? -1 : document.getTextures().indexOf(frames.get(0));
            if (slot >= 0 && slot < codes.length && animation.getPeriod() > 0) {
                codes[slot] = textures.animated(frames, false, (float) (PERIOD_SECONDS / animation.getPeriod()));
            }
        }
    }

    private static byte[] copy(byte[] data) {
        return data == null ? null : data.clone();
    }

    private void sendHeights(TrackTerrain terrain) {
        float[] z = new float[gridSize * gridSize];
        for (int i = 0; i < z.length; i++) {
            z[i] = terrain.isRawCellSampleable(i) ? ALTITUDE_SCALE * terrain.sampleHeight(i) : 0;
        }
        texture(heights, HEIGHT_UNIT);
        glTexImage2D(GL_TEXTURE_2D, 0, GL_R32F, gridSize, gridSize, 0, GL_RED, GL_FLOAT, z);

        int chunks = chunks();
        chunkLow = new float[chunks * chunks];
        chunkHigh = new float[chunks * chunks];
        for (int cy = 0; cy < chunks; cy++) {
            for (int cx = 0; cx < chunks; cx++) {
                float low = Float.MAX_VALUE;
                float high = -Float.MAX_VALUE;
                for (int y = cy * CHUNK; y <= Math.min(gridSize - 1, cy * CHUNK + CHUNK); y++) {
                    for (int x = cx * CHUNK; x <= Math.min(gridSize - 1, cx * CHUNK + CHUNK); x++) {
                        low = Math.min(low, z[x + y * gridSize]);
                        high = Math.max(high, z[x + y * gridSize]);
                    }
                }
                chunkLow[cx + cy * chunks] = low;
                chunkHigh[cx + cy * chunks] = high;
            }
        }
    }

    private void sendLights(TrackTerrain terrain) {
        float[] light = new float[gridSize * gridSize];
        byte[] lte = terrain.getLteData();
        boolean lit = terrain.getRawBytesPerCell() == 1 && lte != null && lte.length >= light.length * LTE_STRIDE;
        for (int i = 0; i < light.length; i++) {
            light[i] = lit ? 0.35f + Byte.toUnsignedInt(lte[i * LTE_STRIDE]) / 255f * 0.65f : 1;
        }
        texture(lights, LIGHT_UNIT);
        glTexImage2D(GL_TEXTURE_2D, 0, GL_R32F, gridSize, gridSize, 0, GL_RED, GL_FLOAT, light);
    }

    /** Each cell: its layer, its orientation bits, the size its corners are inset for, and a colour without a picture. */
    private void sendCells(TrackDocument document, int[] codes, int turns, int[] palette) {
        TrackTerrain terrain = document.getTerrain();
        List<TrackTexture> tiles = document.getTextures();
        int[] data = new int[gridSize * gridSize * 4];
        for (int i = 0; i < gridSize * gridSize; i++) {
            int index = TerrainTextureIndexCodec.readTextureIndex(document, i);
            int word = TerrainTextureIndexCodec.readTextureAlignment(document, i);
            if (turns != 0) {
                word = word & 0x3000 | (((word >>> 14) + turns) & 3) << 14;
            }
            boolean known = index >= 0 && index < codes.length;
            data[i * 4] = known ? codes[index] : TextureStore.NONE;
            data[i * 4 + 1] = word;
            data[i * 4 + 2] = known && Math.max(tiles.get(index).getWidth(), tiles.get(index).getHeight()) >= 256 ? 256 : 64;
            data[i * 4 + 3] = palette[index >= 0 && index < 256 ? index : terrain.sampleHeightByte(i)] & 0xFFFFFF;
        }
        texture(cells, CELL_UNIT);
        glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA32I, gridSize, gridSize, 0, GL_RGBA_INTEGER, GL_INT, data);
    }

    private static int flightTurns(TrackDocument document, ViewportDefinition view) {
        TrackOrigin origin = document.getTrackOrigin();
        return origin == TrackOrigin.TERMINAL_VELOCITY || origin == TrackOrigin.HELLBENDER
                ? view.flightTerrainTextureRotationQuarterTurns() & 3
                : 0;
    }

    private static void texture(int texture, int unit) {
        glActiveTexture(GL_TEXTURE0 + unit);
        glBindTexture(GL_TEXTURE_2D, texture);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_NEAREST);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_NEAREST);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
    }

    private int chunks() {
        return (gridSize + CHUNK - 1) / CHUNK;
    }

    /** The shader, with the terrain's own values set; the caller adds the frame's. */
    ShaderProgram begin(TrackDocument document, ViewportDefinition view, ViewCamera camera, int wireColor, int mapGridColor, int scale) {
        texture(heights, HEIGHT_UNIT);
        texture(lights, LIGHT_UNIT);
        texture(cells, CELL_UNIT);
        shader.use();
        shader.setInt("heights", HEIGHT_UNIT);
        shader.setInt("lights", LIGHT_UNIT);
        shader.setInt("cells", CELL_UNIT);
        shader.setInt("gridSize", gridSize);
        boolean gridOnly = view.terrainDisplayMode() == TerrainDisplayMode.GRID_ONLY;
        // The map view shows the tiles in every mode: there is no shape to see in the bare grid.
        shader.setBoolean("textured", !gridOnly || !camera.perspective);
        int color = view.terrainDisplayMode() == TerrainDisplayMode.TEXTURED ? 0
                : !camera.perspective ? mapGridColor
                : gridOnly ? wireColor | 0xFF000000
                : 0x6090A0B0;
        shader.setVec4("gridColor", ((color >> 16) & 255) / 255f, ((color >> 8) & 255) / 255f, (color & 255) / 255f, (color >>> 24) / 255f);
        shader.setFloat("gridWidth", scale);
        boolean tint = view.showWater() && document.getWaterLevel() > 0
                && (view.waterRenderStyle() == ViewportDefinition.WaterRenderStyle.TEXTURED_TINT || !camera.perspective);
        shader.setFloat("waterZ", tint ? document.getWaterLevel() * ALTITUDE_SCALE : -1e9f);
        shader.setFloat("reach", camera.perspective ? view.farClipWorld() : 0);
        shader.setBoolean("roundReach", view.terrainGridExtentMode() == ViewportDefinition.TerrainGridExtentMode.CIRCULAR_XY_RADIUS);
        return shader;
    }

    void draw(ViewCamera camera) {
        glBindVertexArray(emptyVao);
        int chunks = chunks();
        float side = CHUNK * ViewportDefinition.GRID_CELL_SIZE;
        for (int cy = 0; cy < chunks; cy++) {
            for (int cx = 0; cx < chunks; cx++) {
                int i = cx + cy * chunks;
                if (camera.sees(cx * side, cy * side, chunkLow[i], cx * side + side, cy * side + side, chunkHigh[i])) {
                    shader.setIvec2("chunk", cx * CHUNK, cy * CHUNK);
                    glDrawArrays(GL_TRIANGLES, 0, CHUNK * CHUNK * 6);
                }
            }
        }
    }
}
