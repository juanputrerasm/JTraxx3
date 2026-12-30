package com.mtm2.jtraxx.editor;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.mtm2.jtraxx.app.TrackFileService;
import com.mtm2.jtraxx.domain.track.TrackBox;
import com.mtm2.jtraxx.domain.track.TrackBoxObjectType;
import com.mtm2.jtraxx.domain.track.TrackCourse;
import com.mtm2.jtraxx.domain.track.TrackCourseSegment;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackGroundBox;
import com.mtm2.jtraxx.domain.track.TrackTerrain;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Objects, courses and ground boxes. */
class ObjectEditServiceTest {
    private static final int CHECKPOINT = TrackBoxObjectType.TYPE_CHECKPOINT;
    private final ObjectEditService objects = new ObjectEditService();
    private final CourseEditService courses = new CourseEditService();
    private final GroundBoxEditService groundBoxes = new GroundBoxEditService();
    private final TrackDocument document = new TrackFileService().createNewTrack(true);
    private final TrackTerrain terrain = document.getTerrain();

    @Test
    void anObjectKeepsItsHeightAboveTheGround() {
        TrackBox box = objects.insert(document, 640, 640);
        assertArrayEquals(new int[] {640, 640, 100}, box.getPosition());
        objects.raise(terrain, box, 150);
        assertEquals(1, box.getHeightAboveGround());
        assertEquals(128, box.getzFraction());
        assertEquals(101, box.getPosition()[2]);
        objects.raise(terrain, box, -200);
        assertEquals(-1, box.getHeightAboveGround());
        assertEquals(128, box.getzFraction());
        terrain.writeHeightByte(20 + 20 * 256, 120);
        objects.place(terrain, box, 20 * 64, 20 * 64);
        assertEquals(119, box.getPosition()[2]);
        objects.move(terrain, box, -100000, 100000);
        assertArrayEquals(new int[] {0, 16383, 99}, box.getPosition());
    }

    @Test
    void anglesStayWithinOneTurn() {
        TrackBox box = objects.insert(document, 640, 640);
        objects.rotate(box, Math.toRadians(-10));
        assertEquals(Math.toRadians(350), box.getPsi(), 1e-6);
        objects.rotate(box, Math.toRadians(20));
        assertEquals(Math.toRadians(10), box.getPsi(), 1e-6);
        objects.tilt(box, -100, 36100);
        assertEquals(Math.toRadians(359), box.getPhi(), 1e-6);
        assertEquals(Math.toRadians(1), box.getTheta(), 1e-6);
    }

    @Test
    void typesHaveLimits() {
        for (int i = 0; i < 20; i++) {
            TrackBox box = objects.insert(document, 640, 640);
            assertNull(objects.setType(document, box, CHECKPOINT));
            objects.setCheckpointNumber(document, box, i);
        }
        TrackBox extra = objects.insert(document, 640, 640);
        assertEquals("Max. 20 Checkpoints!", objects.setType(document, extra, CHECKPOINT));
        assertEquals(0, extra.getType());
        assertEquals(0, objects.paste(document, document.getBoxes().get(0), 0, 0).getType());
        while (document.getBoxes().size() < ObjectEditService.MAX_OBJECTS) {
            assertNotNull(objects.insert(document, 0, 0));
        }
        assertNull(objects.insert(document, 0, 0));
        assertNull(objects.paste(document, extra, 0, 0));
    }

    @Test
    void checkpointsAreRenumberedInTheirPlaces() {
        TrackBox a = objects.insert(document, 1, 1);
        TrackBox other = objects.insert(document, 2, 2);
        TrackBox b = objects.insert(document, 3, 3);
        TrackBox c = objects.insert(document, 4, 4);
        int number = 0;
        for (TrackBox box : List.of(a, b, c)) {
            objects.setType(document, box, CHECKPOINT);
            objects.setCheckpointNumber(document, box, number++);
        }
        objects.setCheckpointNumber(document, c, 0);
        assertEquals(List.of(c, other, a, b), document.getBoxes());
        assertEquals(0, c.getCheckpointSequence());
        assertEquals(1, a.getCheckpointSequence());
        assertEquals(2, b.getCheckpointSequence());
        assertEquals(3, objects.paste(document, a, 5, 5).getCheckpointSequence());
    }

    @Test
    void theFirstSegmentBringsTheTrucks() {
        courses.start(document, 0, new int[] {1000, 2000, 100});
        TrackCourseSegment first = document.getPrimaryCourse().getSegments().get(0);
        assertArrayEquals(new int[] {1040, 2000, 100}, first.getEnd());
        assertArrayEquals(new int[] {960, 1960, 100}, document.getTrucks().get(0).getPosition());
        assertArrayEquals(new int[] {1120, 1960, 100}, document.getTrucks().get(8).getPosition());

        TrackCourse course = document.getPrimaryCourse();
        assertEquals(1, courses.insert(course, 0, true));
        assertArrayEquals(new int[] {1060, 2000, 100}, course.getSegments().get(1).getStart());
        assertArrayEquals(new int[] {1100, 2000, 100}, course.getSegments().get(1).getEnd());
        assertEquals(0, courses.insert(course, 0, false));
        assertArrayEquals(new int[] {940, 2000, 100}, course.getSegments().get(0).getStart());
        assertArrayEquals(new int[] {980, 2000, 100}, course.getSegments().get(0).getEnd());
    }

    @Test
    void anExtendedCourseIsMadeFromTheMainOne() {
        courses.start(document, 0, new int[] {1000, 2000, 100});
        courses.setSpeed(document, 0, 0, 45, false);
        assertEquals(90, document.getPrimaryCourse().getSegments().get(0).getSpeedLimit());
        assertNull(courses.course(document, 2));
        courses.generate(document, 2);
        assertEquals(2, document.getExtendedCourses().size());
        TrackCourseSegment copy = courses.course(document, 2).getSegments().get(0);
        assertEquals(45, courses.speed(copy));
        assertEquals(1000, copy.getStart()[0], 8);
        assertEquals(100, copy.getStart()[2]);
        courses.setSpeed(document, 0, 0, 30, true);
        assertEquals(60, copy.getSpeedLimit());
        int[] start = copy.getStart();
        courses.reverse(copy);
        assertArrayEquals(start, copy.getEnd());
    }

    @Test
    void groundBoxesHoldOneCellAndKeepTheHeightMaps() {
        TrackGroundBox box = groundBoxes.insert(document, 10, 20, 64, 128, 3);
        int cell = 10 + 20 * 256;
        assertEquals(64, document.getRa0()[cell]);
        assertEquals((byte) 128, document.getRa1()[cell]);
        assertEquals(672, box.getMidX());
        assertEquals(1312, box.getMidY());
        assertEquals(96, box.getMidZ());
        assertNull(groundBoxes.insert(document, 10, 20, 0, 1, 0));
        groundBoxes.setHeights(document, box, 300, 10);
        assertEquals(254, box.getLower());
        assertEquals(255, box.getUpper());

        groundBoxes.rotate(box, 1);
        groundBoxes.mirror(box, 1);
        groundBoxes.paint(box, 1, GroundBoxEditService.Paint.SIDES, 7);
        assertArrayEquals(new int[] {7, 0x5007, 7, 7, 3, 3}, box.getFaceTexture());
        groundBoxes.paint(box, 1, GroundBoxEditService.Paint.TOP_AND_BOTTOM, 8);
        assertArrayEquals(new int[] {7, 0x5007, 7, 7, 8, 8}, box.getFaceTexture());

        assertArrayEquals(box.getFaceTexture(), groundBoxes.paste(document, box, 11, 20).getFaceTexture());
        groundBoxes.delete(document, box);
        assertEquals(0, document.getRa1()[cell]);
        assertFalse(document.getGroundBoxes().contains(box));
    }
}
