package com.mtm2.jtraxx.editor;

import com.mtm2.jtraxx.domain.track.TrackCourse;
import com.mtm2.jtraxx.domain.track.TrackCourseSegment;
import java.util.Random;

/**
 * Stateless course edit helpers.
 */
public final class CourseEditService {
    private static final int JITTER_CELLS = 7;
    private static final int GRID_CELL_SIZE = 64;

    private final Random random = new Random();

    public TrackCourseSegment copySegment(TrackCourseSegment source) {
        TrackCourseSegment copy = new TrackCourseSegment();
        copy.setStart(source.getStart().clone());
        copy.setEnd(source.getEnd().clone());
        copy.setSpeedLimit(source.getSpeedLimit());
        copy.setTrackWidth(source.getTrackWidth());
        return copy;
    }

    /**
     * Replaces {@code target}'s segments with copies of {@code source}'s segments,
     * each waypoint displaced by a random ±{@value JITTER_CELLS}-cell offset on X and Y.
     * Matches C++ TraxxViewEdit OnCourseGenerate behaviour.
     */
    public void generateVariantCourse(TrackCourse source, TrackCourse target) {
        target.getSegments().clear();
        int jitterRange = JITTER_CELLS * GRID_CELL_SIZE;
        for (TrackCourseSegment seg : source.getSegments()) {
            TrackCourseSegment copy = copySegment(seg);
            jitter(copy.getStart(), jitterRange);
            jitter(copy.getEnd(), jitterRange);
            target.getSegments().add(copy);
        }
    }

    private void jitter(int[] point, int range) {
        point[0] += random.nextInt(2 * range + 1) - range;
        point[1] += random.nextInt(2 * range + 1) - range;
    }
}


