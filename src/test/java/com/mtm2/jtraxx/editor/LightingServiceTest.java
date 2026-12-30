package com.mtm2.jtraxx.editor;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.mtm2.jtraxx.app.TrackFileService;
import com.mtm2.jtraxx.domain.track.TrackBox;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackModel;
import com.mtm2.jtraxx.editor.LightingService.Settings;
import com.mtm2.jtraxx.editor.LightingService.Sun;
import org.junit.jupiter.api.Test;

/** Expected light worked out by hand from BuildLte and BuildLighting. */
class LightingServiceTest {
    private final LightingService service = new LightingService();
    private final TrackDocument document = new TrackFileService().createNewTrack(true);

    private void height(int x, int y, int height) {
        document.getTerrain().writeHeightByte(x + y * 256, height);
    }

    private int light(int x, int y) {
        return Byte.toUnsignedInt(document.getTerrain().getLteData()[(x + y * 256) * 7]);
    }

    @Test
    void flatGroundGetsTheBrightLight() {
        service.bake(document, new Settings(100, 200, 0, 25), Sun.WEST);
        assertEquals(200, light(5, 5));
        assertEquals(200, light(0, 255));
        assertArrayEquals(new int[] {46333, -46333, 0}, document.getSunVector());
        assertEquals(2 * 200 * 75, document.getShadowIntensity());
        assertEquals(Sun.WEST, Sun.of(document.getSunVector()));
    }

    @Test
    void aSlopeIsLitByTheSideItFaces() {
        // The point west of a hill of 64: nx = 128 * 64 = 8192, nz = -16384, length 18317.9.
        height(50, 50, 164);
        Settings settings = new Settings(100, 200, 0, 0);
        service.bake(document, settings, Sun.NOON);
        assertEquals(189, light(49, 50)); // 0.8944
        service.bake(document, settings, Sun.WEST);
        assertEquals(234, light(49, 50)); // 0.8944 + 0.4472
        service.bake(document, settings, Sun.EAST);
        assertEquals(144, light(49, 50));
        service.bake(document, settings, Sun.SOUTH);
        assertEquals(234, light(50, 49)); // the point south of the hill
        service.bake(document, settings, Sun.NORTH);
        assertEquals(144, light(50, 49));
    }

    @Test
    void lowGroundGetsDarker() {
        height(50, 50, 200);
        service.bake(document, new Settings(200, 200, 100, 0), Sun.NOON);
        assertEquals(200, light(50, 50));
        assertEquals(169, light(80, 80)); // (65536 - 100 * 100) * 200 >> 16
    }

    @Test
    void higherGroundTowardsTheSunCastsAShadow() {
        // The ray climbs 12 a cell from 100: at 4 cells it is at 148, at 5 cells at 160.
        height(50, 50, 150);
        service.bake(document, new Settings(200, 200, 0, 50), Sun.EAST);
        assertEquals(100, light(46, 50));
        assertEquals(200, light(45, 50));
        assertEquals(200, light(51, 50));
        service.bake(document, new Settings(200, 200, 0, 50), Sun.NORTH);
        assertEquals(100, light(50, 46));
        assertEquals(200, light(50, 54));
    }

    @Test
    void aRaisedGroundBoxShadesTheGroundUnderIt() {
        new GroundBoxEditService().insert(document, 20, 20, 150, 160, 0);
        service.bake(document, new Settings(200, 200, 0, 50), Sun.NOON);
        assertEquals(100, light(20, 20));
        assertEquals(100, light(21, 21));
        assertEquals(200, light(19, 20));
        assertEquals(200, light(22, 20));
    }

    @Test
    void fixedObjectsShadeTheGroundBehindThem() {
        TrackModel model = new TrackModel();
        model.setName("WALL.BIN");
        // 128 wide and 192 high, in the model's units of a 64th.
        model.setRawVertexBounds(new TrackModel.VertexBounds(8, 0, 0, 128 * 64, 0, 64, 0, 192 * 64));
        document.getModels().add(model);
        TrackBox box = new ObjectEditService().insert(document, 50 * 64, 60 * 64);
        box.setModelName("WALL.BIN");
        service.bake(document, new Settings(200, 200, 0, 60), Sun.NORTH);
        assertEquals(120, light(50, 60)); // two thirds of 60 percent
        assertEquals(120, light(49, 57));
        assertEquals(120, light(51, 57));
        assertEquals(200, light(50, 56));
        assertEquals(200, light(52, 58));
        assertEquals(200, light(50, 61));
        box.setMass(100);
        service.bake(document, new Settings(200, 200, 0, 60), Sun.NORTH);
        assertEquals(200, light(50, 60));
    }
}
