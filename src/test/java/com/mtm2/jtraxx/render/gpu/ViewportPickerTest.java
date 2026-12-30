package com.mtm2.jtraxx.render.gpu;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mtm2.jtraxx.domain.track.TrackBox;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackGroundBox;
import com.mtm2.jtraxx.domain.track.TrackTruck;
import com.mtm2.jtraxx.render.api.ViewportDefinition;
import com.mtm2.jtraxx.render.pick.ViewportPicker;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

/** The picker must agree with the camera the pictures are drawn with. */
class ViewportPickerTest {
    private static final int WIDTH = 800;
    private static final int HEIGHT = 600;
    private final TrackDocument document = hills();

    private static TrackDocument hills() {
        TrackDocument document = new TrackDocument();
        byte[] raw = new byte[256 * 256];
        for (int y = 0; y < 256; y++) {
            for (int x = 0; x < 256; x++) {
                raw[x + y * 256] = (byte) (100 + 20 * Math.sin(x * 0.4) + 20 * Math.cos(y * 0.3));
            }
        }
        document.getTerrain().setRawData(raw);
        return document;
    }

    private static ViewportDefinition eye(int x, int y, int z, float yaw, float pitch) {
        return ViewportDefinition.perspective(WIDTH, HEIGHT, x, y, z, yaw, pitch, 60, 8192, false, 1);
    }

    private static ViewportDefinition map() {
        return ViewportDefinition.focusedOnGridSpan(WIDTH, HEIGHT, 8192, 8192, 32, false);
    }

    /** The matrix puts the top row of the picture at -1. */
    private static double[] drawnAt(ViewportDefinition view, double x, double y, double z) {
        float[] m = new ViewCamera(view).matrix;
        double w = m[3] * x + m[7] * y + m[11] * z + m[15];
        return new double[] {
            (1 + (m[0] * x + m[4] * y + m[8] * z + m[12]) / w) * WIDTH / 2,
            (1 + (m[1] * x + m[5] * y + m[9] * z + m[13]) / w) * HEIGHT / 2
        };
    }

    @Test
    void pointsLandWhereTheRendererDrawsThem() {
        for (ViewportDefinition view : new ViewportDefinition[] {
            eye(8192, 8192, 900, 0, -20), eye(8192, 8192, 900, 130, -45), eye(8192, 8192, 900, 250, 5), map()}) {
            ViewportPicker picker = new ViewportPicker(document, view);
            double yaw = Math.toRadians(view.yawDegrees());
            for (int ahead = 600; ahead < 2400; ahead += 600) {
                for (int side = -300; side <= 300; side += 300) {
                    double x = 8192 + ahead * Math.sin(yaw) + side * Math.cos(yaw);
                    double y = 8192 + ahead * Math.cos(yaw) - side * Math.sin(yaw);
                    int[] at = picker.project(x, y, 110);
                    double[] drawn = drawnAt(view, x, y, 110 * ViewportPicker.ALTITUDE_SCALE);
                    assertEquals(drawn[0], at[0], 0.6);
                    assertEquals(drawn[1], at[1], 0.6);
                }
            }
        }
    }

    @Test
    void theGroundUnderAPixelIsDrawnAtThatPixel() {
        int hits = 0;
        for (ViewportDefinition view : new ViewportDefinition[] {
            eye(8192, 8192, 900, 0, -30), eye(4000, 9000, 700, 75, -20), eye(8192, 8192, 1500, 200, -80), map()}) {
            ViewportPicker picker = new ViewportPicker(document, view);
            for (int py = 20; py < HEIGHT; py += 70) {
                for (int px = 20; px < WIDTH; px += 90) {
                    ViewportPicker.Ground ground = picker.ground(px, py);
                    if (ground == null) {
                        continue;
                    }
                    hits++;
                    // Positions and heights are whole numbers, so a near point may be off by a few pixels.
                    int[] at = picker.project(ground.position());
                    assertEquals(px, at[0], 5, view.yawDegrees() + " " + px + "," + py);
                    assertEquals(py, at[1], 5, view.yawDegrees() + " " + px + "," + py);
                    assertEquals(ground.x() / 64, ground.cellX());
                    assertEquals((ground.y() + 32) / 64, ground.vertexY());
                }
            }
        }
        assertTrue(hits > 200, "only " + hits);
    }

    @Test
    void theSkyHasNoGround() {
        assertNull(new ViewportPicker(document, eye(8192, 8192, 900, 0, 20)).ground(400, 100));
        assertNull(new ViewportPicker(document, eye(8192, 8192, 900, 0, 0)).project(8192, 7000, 100));
    }

    @Test
    void groundBoxFacesAreFoundFromEverySide() {
        TrackGroundBox box = new TrackGroundBox();
        box.setX(128);
        box.setY(128);
        box.setWidth(1);
        box.setHeight(1);
        box.setLower(150);
        box.setUpper(200);
        document.getGroundBoxes().add(box);
        int middle = 128 * 64 + 32;
        assertFace(0, eye(middle, middle - 400, 525, 0, 0));
        assertFace(1, eye(middle, middle + 400, 525, 180, 0));
        assertFace(2, eye(middle + 400, middle, 525, 270, 0));
        assertFace(3, eye(middle - 400, middle, 525, 90, 0));
        assertFace(4, eye(middle, middle, 1200, 0, -89));
        assertFace(5, eye(middle, middle, 440, 0, 89));
        assertNull(new ViewportPicker(document, eye(middle, middle - 400, 525, 0, 0)).groundBoxFace(5, 5));
        // Buried in the ground, only a ray that comes to it first may count.
        box.setLower(10);
        box.setUpper(20);
        assertNull(new ViewportPicker(document, eye(middle, middle, 1200, 0, -89)).groundBoxFace(400, 300));
    }

    private void assertFace(int face, ViewportDefinition view) {
        ViewportPicker.GroundBoxFace found = new ViewportPicker(document, view).groundBoxFace(WIDTH / 2, HEIGHT / 2);
        assertNotNull(found, "face " + face);
        assertEquals(face, found.face());
    }

    @Test
    void objectsAndTrucksGoByDistanceOnTheScreen() {
        for (int x : new int[] {8192, 8400}) {
            TrackBox box = new TrackBox();
            box.setPosition(new int[] {x, 8192, 100});
            document.getBoxes().add(box);
        }
        ViewportPicker picker = new ViewportPicker(document, map());
        int[] second = picker.project(document.getBoxes().get(1).getPosition());
        assertEquals(1, picker.object(second[0] + 10, second[1]));
        assertEquals(0, picker.object(400, 300));
        assertEquals(-1, picker.object(second[0] + 100, second[1] + 100));
        assertArrayEquals(new Object[] {document.getBoxes().get(0), document.getBoxes().get(1)},
                picker.visibleObjects().toArray());
        for (int i = 0; i < 2; i++) {
            TrackTruck truck = new TrackTruck();
            truck.setPosition(new int[] {8192, 8192, 100});
            document.getTrucks().add(truck);
        }
        assertEquals(1, picker.truck(400, 300));
        assertEquals(-1, picker.truck(464, 300));
    }

    @Test
    void picksAreExactOnFlatGround() {
        Arrays.fill(document.getTerrain().getRawData(), (byte) 100);
        ViewportPicker.Ground ground = new ViewportPicker(document, map()).ground(400, 300);
        assertArrayEquals(new int[] {8192, 8192, 100}, ground.position());
        // Straight down from 45 degrees: as far ahead as the eye is above the ground.
        ground = new ViewportPicker(document, eye(8192, 8192, 900, 90, -45)).ground(400, 300);
        assertEquals(8792, ground.x(), 1);
        assertEquals(8192, ground.y(), 1);
    }
}
