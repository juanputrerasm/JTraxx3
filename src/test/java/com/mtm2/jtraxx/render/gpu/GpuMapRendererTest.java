package com.mtm2.jtraxx.render.gpu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.mtm2.jtraxx.domain.track.TrackBox;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackModel;
import com.mtm2.jtraxx.domain.track.TrackModelPolygon;
import com.mtm2.jtraxx.domain.track.TrackModelVertex;
import com.mtm2.jtraxx.domain.track.TrackTexture;
import com.mtm2.jtraxx.render.api.ModelPreview;
import com.mtm2.jtraxx.render.api.RenderFrame;
import com.mtm2.jtraxx.render.api.ViewportDefinition;
import com.mtm2.jtraxx.render.api.ViewportDefinition.EditorMode;
import com.mtm2.jtraxx.render.api.ViewportDefinition.TerrainDisplayMode;
import com.mtm2.jtraxx.render.api.ViewportDefinition.TerrainGridExtentMode;
import com.mtm2.jtraxx.render.api.ViewportDefinition.WaterRenderStyle;
import com.mtm2.jtraxx.render.software.SoftwareMapRenderer;
import java.util.Arrays;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Draws small tracks into memory; no window opens. Skipped where there is no OpenGL. */
class GpuMapRendererTest {
    private static final int RED = 0xC81E1E;
    private static final int GREEN = 0x1EC81E;
    private static final int BLUE = 0x1E1EC8;
    private static final int GREY = 0x646464;
    private static final int WIDTH = 160;
    private static final int HEIGHT = 120;
    private static GpuMapRenderer gpu;

    @BeforeAll
    static void start() {
        gpu = new GpuMapRenderer();
        String problem = null;
        try {
            gpu.render(track(), map(8 * 64, 8 * 64, 8));
        } catch (GpuRenderException | LinkageError e) {
            problem = e.getMessage();
            // A shader that does not compile is our bug, not a machine without OpenGL.
            assertTrue(problem == null || !problem.contains("Shader"), problem);
        }
        assumeTrue(problem == null, "no OpenGL: " + problem);
    }

    @Test
    void mapHasNorthUpAndEastRight() {
        TrackDocument track = track();
        setTile(track, 9, 8, 1, 0);
        setTile(track, 8, 9, 2, 0);
        // The view's middle is the corner between cells 8 and 9.
        RenderFrame frame = gpu.render(track, map(9 * 64, 9 * 64, 8));
        assertColor(RED, frame, WIDTH / 2 + 10, HEIGHT / 2 + 10);
        assertColor(GREEN, frame, WIDTH / 2 - 10, HEIGHT / 2 - 10);
        assertColor(GREY, frame, WIDTH / 2 + 10, HEIGHT / 2 - 10);
    }

    @Test
    void perspectiveIsNotMirrored() {
        TrackDocument track = track();
        for (int y = 0; y < 256; y++) {
            for (int x = 0; x < 128; x++) {
                setTile(track, x, y, 1, 0);
            }
        }
        // Looking north from the middle: west is on the left.
        RenderFrame north = gpu.render(track, perspective(8192, 8000, 600, 0, -30));
        assertColor(RED, north, 40, 80);
        assertColor(GREY, north, 120, 80);
        // Looking south it is on the right.
        RenderFrame south = gpu.render(track, perspective(8192, 8400, 600, 180, -30));
        assertColor(GREY, south, 40, 80);
        assertColor(RED, south, 120, 80);
    }

    @Test
    void everyTileOrientationMatchesTheCpuRenderer() {
        TrackDocument track = track();
        for (int i = 0; i < 16; i++) {
            setTile(track, 8 + i % 4, 8 + i / 4, 3, i << 12);
        }
        ViewportDefinition view = map(10 * 64, 10 * 64, 6);
        assertSame(new SoftwareMapRenderer().render(track, view), gpu.render(track, view), 0.05);
    }

    @Test
    void hillsMatchTheCpuRenderer() {
        TrackDocument track = track();
        byte[] raw = track.getTerrain().getRawData();
        for (int y = 0; y < 256; y++) {
            for (int x = 0; x < 256; x++) {
                raw[x + y * 256] = (byte) (100 + 40 * Math.sin(x / 9.0) * Math.cos(y / 7.0));
                setTile(track, x, y, (x / 4 + y / 4) % 3, 0);
            }
        }
        ViewportDefinition view = perspective(8192, 8000, 900, 35, -25);
        assertSame(new SoftwareMapRenderer().render(track, view), gpu.render(track, view), 0.12);
    }

    @Test
    void anEditShowsInTheNextPicture() {
        TrackDocument track = track();
        ViewportDefinition view = map(8 * 64 + 32, 8 * 64 + 32, 4);
        assertColor(GREY, gpu.render(track, view), WIDTH / 2, HEIGHT / 2);
        setTile(track, 8, 8, 1, 0);
        assertColor(RED, gpu.render(track, view), WIDTH / 2, HEIGHT / 2);
        track.getTextures().get(1).setData(filled(3));
        assertColor(BLUE, gpu.render(track, view), WIDTH / 2, HEIGHT / 2);
    }

    @Test
    void modelsAreOneSidedAndCutOut() {
        TrackDocument track = track();
        addSign(track);
        TrackBox box = new TrackBox();
        box.setPosition(new int[] {8192, 8192, 100});
        box.setModelName("SIGN.BIN");
        track.getBoxes().add(box);

        RenderFrame front = gpu.render(track, perspective(8192, 7892, 375, 0, 0));
        assertColor(GREEN, front, 95, 60);
        assertColor(0xBCD6E7, front, 65, 40);
        RenderFrame back = gpu.render(track, perspective(8192, 8492, 375, 180, 0));
        assertColor(0xBCD6E7, back, 65, 40);

        // A quarter turn puts it edge on; turned right round, its back faces south.
        box.setPsi((float) Math.PI);
        assertColor(0xBCD6E7, gpu.render(track, perspective(8192, 7892, 375, 0, 0)), 65, 40);
        assertColor(GREEN, gpu.render(track, perspective(8192, 8492, 375, 180, 0)), 95, 60);
    }

    @Test
    void aFinerPictureKeepsTheViewportSize() {
        GpuMapRenderer fine = new GpuMapRenderer();
        fine.setPixelScale(2);
        RenderFrame frame = fine.render(track(), map(8 * 64, 8 * 64, 8));
        assertEquals(WIDTH, frame.width());
        assertEquals(WIDTH * 2 * HEIGHT * 2, frame.argbPixels().length);
    }

    @Test
    void labelsProjectWhereTheCpuRendererPutsThem() {
        ViewCamera camera = new ViewCamera(perspective(8192, 8000, 900, 30, -20));
        float[] ahead = camera.project(
                (float) (8192 + Math.sin(Math.toRadians(30)) * Math.cos(Math.toRadians(20)) * 1000),
                (float) (8000 + Math.cos(Math.toRadians(30)) * Math.cos(Math.toRadians(20)) * 1000),
                (float) (900 - Math.sin(Math.toRadians(20)) * 1000));
        assertEquals(WIDTH / 2f, ahead[0], 0.05);
        assertEquals(HEIGHT / 2f, ahead[1], 0.05);
    }

    @Test
    void aModelIsPreviewedFromAnySide() {
        TrackDocument track = track();
        TrackModel sign = addSign(track);
        GpuModelPreview preview = new GpuModelPreview();
        int background = 0xFF203040;
        RenderFrame south = preview.render(track, sign, new ModelPreview.View(WIDTH, HEIGHT, 1, 0, 0, 1, 0), background);
        assertColor(GREEN, south, WIDTH / 2 + 12, HEIGHT / 2);
        assertColor(background & 0xFFFFFF, south, WIDTH / 2 - 12, HEIGHT / 2);
        RenderFrame north = preview.render(track, sign, new ModelPreview.View(WIDTH, HEIGHT, 1, 180, 0, 1, 0), background);
        assertColor(background & 0xFFFFFF, north, WIDTH / 2 - 12, HEIGHT / 2);
        // All of it is seen, with room around it.
        assertColor(background & 0xFFFFFF, south, WIDTH / 2 + 12, 2);
    }

    private static TrackModel addSign(TrackDocument track) {
        // A square standing across the view, wound clockwise as seen from the south, which is a BIN's front.
        TrackModel model = new TrackModel();
        model.setName("SIGN.BIN");
        model.setGeometryDecoded(true);
        for (int[] p : new int[][] {{-6400, 0, 0}, {-6400, 0, 12800}, {6400, 0, 12800}, {6400, 0, 0}}) {
            model.getVertices().add(new TrackModelVertex(p[0], p[1], p[2]));
        }
        int far = 0xFF0000;
        model.getPolygons().add(new TrackModelPolygon(TrackModelPolygon.TYPE_TRANSPARENT_MTM, "SIGN.RAW", new int[] {0, 1, 2, 3},
                new int[] {0, 0, far, far}, new int[] {far, 0, 0, far}, 0, 0, 0, 0, 0));
        track.getModels().add(model);
        // Left half a hole, right half green.
        byte[] pixels = new byte[64 * 64];
        for (int i = 0; i < pixels.length; i++) {
            pixels[i] = (byte) (i % 64 < 32 ? 0 : 2);
        }
        track.getModelTextures().add(texture("SIGN.RAW", pixels));
        return model;
    }

    private static TrackDocument track() {
        TrackDocument track = new TrackDocument();
        byte[] act = new byte[768];
        color(act, 0, GREY);
        color(act, 1, RED);
        color(act, 2, GREEN);
        color(act, 3, BLUE);
        track.getPalette().setActData(act);
        byte[] raw = new byte[65536];
        Arrays.fill(raw, (byte) 100);
        track.getTerrain().setRawData(raw);
        track.getTerrain().setClrData(new byte[131072]);
        for (int i = 0; i < 3; i++) {
            track.getTextures().add(texture("T" + i + ".RAW", filled(i)));
        }
        byte[] quarters = new byte[64 * 64];
        for (int i = 0; i < quarters.length; i++) {
            quarters[i] = (byte) ((i % 64 < 32 ? 0 : 1) + (i / 64 < 32 ? 0 : 2));
        }
        track.getTextures().add(texture("QUARTERS.RAW", quarters));
        return track;
    }

    private static void color(byte[] act, int index, int rgb) {
        act[index * 3] = (byte) (rgb >> 16);
        act[index * 3 + 1] = (byte) (rgb >> 8);
        act[index * 3 + 2] = (byte) rgb;
    }

    private static byte[] filled(int index) {
        byte[] data = new byte[64 * 64];
        Arrays.fill(data, (byte) index);
        return data;
    }

    private static TrackTexture texture(String name, byte[] data) {
        TrackTexture texture = new TrackTexture();
        texture.setName(name);
        texture.setWidth(64);
        texture.setHeight(64);
        texture.setData(data);
        return texture;
    }

    private static void setTile(TrackDocument track, int x, int y, int tile, int alignment) {
        int word = tile | alignment;
        byte[] clr = track.getTerrain().getClrData();
        clr[(x + y * 256) * 2] = (byte) word;
        clr[(x + y * 256) * 2 + 1] = (byte) (word >> 8);
    }

    private static ViewportDefinition map(int x, int y, int cells) {
        return ViewportDefinition.focusedOnGridSpan(WIDTH, HEIGHT, x, y, cells, false);
    }

    private static ViewportDefinition perspective(int x, int y, int z, float yaw, float pitch) {
        return ViewportDefinition.perspective(WIDTH, HEIGHT, x, y, z, yaw, pitch, 60, 16384, TerrainDisplayMode.TEXTURED,
                EditorMode.FULL, true, true, 0, true, true, true, false, false, true, true, true,
                WaterRenderStyle.TEXTURED_TINT, true, -1, 1, TerrainGridExtentMode.SQUARE_WORLD_AABB, true, false, 1, 0);
    }

    private static void assertColor(int expected, RenderFrame frame, int x, int y) {
        int actual = frame.argbPixels()[x + y * frame.width()] & 0xFFFFFF;
        assertTrue(difference(expected, actual) < 24, () -> "at " + x + ", " + y + ": " + Integer.toHexString(actual)
                + ", expected " + Integer.toHexString(expected));
    }

    /** At most {@code share} of the pixels differ clearly: edges are smoothed here and not there. */
    private static void assertSame(RenderFrame expected, RenderFrame actual, double share) {
        int differing = 0;
        for (int i = 0; i < expected.argbPixels().length; i++) {
            if (difference(expected.argbPixels()[i], actual.argbPixels()[i]) > 90) {
                differing++;
            }
        }
        double found = differing / (double) expected.argbPixels().length;
        assertTrue(found <= share, "differing pixels: " + found);
    }

    private static int difference(int a, int b) {
        return Math.abs((a >> 16 & 255) - (b >> 16 & 255)) + Math.abs((a >> 8 & 255) - (b >> 8 & 255)) + Math.abs((a & 255) - (b & 255));
    }
}
