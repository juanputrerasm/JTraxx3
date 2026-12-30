package com.mtm2.jtraxx.editor;

import com.mtm2.jtraxx.domain.track.TrackCourse;
import com.mtm2.jtraxx.domain.track.TrackCourseSegment;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackTruck;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The course tools of TraxxViewEdit.cpp. Course 0 is the main one, 1 to 4 the extended ones.
 */
public final class CourseEditService {
    /** Trucks lined up behind the first segment of the main course. */
    private static final int TRUCKS = 9;
    private static final int GAP = 20;
    private static final int LENGTH = 40;
    private static final int DEFAULT_WIDTH = 16;

    private final Random random;

    public CourseEditService() {
        this(new Random());
    }

    CourseEditService(Random random) {
        this.random = random;
    }

    /** The course, or null for an extended one the track does not have. */
    public TrackCourse course(TrackDocument document, int which) {
        if (which == 0) {
            return document.getPrimaryCourse();
        }
        List<TrackCourse> extended = document.getExtendedCourses();
        return which <= extended.size() ? extended.get(which - 1) : null;
    }

    private TrackCourse courseToFill(TrackDocument document, int which) {
        while (which > document.getExtendedCourses().size()) {
            document.getExtendedCourses().add(new TrackCourse());
        }
        return course(document, which);
    }

    /** Starts an empty course at a ground point. On the main course the trucks move there as well. */
    public void start(TrackDocument document, int which, int[] ground) {
        TrackCourseSegment segment = segment(ground.clone(), new int[] {ground[0] + LENGTH, ground[1], ground[2]});
        courseToFill(document, which).getSegments().add(segment);
        if (which != 0) {
            return;
        }
        int[] end = segment.getEnd();
        for (int i = 0; i < Math.min(TRUCKS, document.getTrucks().size()); i++) {
            TrackTruck truck = document.getTrucks().get(i);
            truck.setPosition(new int[] {end[0] - 80 + 20 * i, end[1] - 40, end[2]});
        }
    }

    /**
     * Adds a segment next to another one.
     *
     * @param after true for one that follows the segment's end, false for one that leads to its start
     * @return the index of the new segment
     */
    public int insert(TrackCourse course, int index, boolean after) {
        TrackCourseSegment beside = course.getSegments().get(index);
        if (after) {
            int[] from = beside.getEnd().clone();
            from[0] += GAP;
            course.getSegments().add(index + 1, segment(from, new int[] {from[0] + LENGTH, from[1], from[2]}));
            return index + 1;
        }
        int[] to = beside.getStart().clone();
        to[0] -= GAP;
        course.getSegments().add(index, segment(new int[] {to[0] - LENGTH, to[1], to[2]}, to));
        return index;
    }

    public void reverse(TrackCourseSegment segment) {
        int[] start = segment.getStart();
        segment.setStart(segment.getEnd());
        segment.setEnd(start);
    }

    /** The speed shown to the user is half the stored one. */
    public int speed(TrackCourseSegment segment) {
        return segment.getSpeedLimit() / 2;
    }

    public void setSpeed(TrackDocument document, int which, int index, int speed, boolean allCourses) {
        for (int i = 0; i <= document.getExtendedCourses().size(); i++) {
            List<TrackCourseSegment> segments = course(document, i).getSegments();
            if ((allCourses || i == which) && index < segments.size()) {
                segments.get(index).setSpeedLimit(2 * speed);
            }
        }
    }

    /** Replaces an extended course with the main one, every point moved a little at random. */
    public void generate(TrackDocument document, int which) {
        List<TrackCourseSegment> copies = new ArrayList<>();
        for (TrackCourseSegment source : document.getPrimaryCourse().getSegments()) {
            TrackCourseSegment copy = segment(jittered(source.getStart()), jittered(source.getEnd()));
            copy.setSpeedLimit(source.getSpeedLimit());
            copy.setTrackWidth(source.getTrackWidth());
            copy.setSpare(source.getSpare().clone());
            copies.add(copy);
        }
        List<TrackCourseSegment> segments = courseToFill(document, which).getSegments();
        segments.clear();
        segments.addAll(copies);
    }

    private int[] jittered(int[] point) {
        return new int[] {point[0] + random.nextInt(16) - 7, point[1] + random.nextInt(16) - 7, point[2]};
    }

    private static TrackCourseSegment segment(int[] start, int[] end) {
        TrackCourseSegment segment = new TrackCourseSegment();
        segment.setStart(start);
        segment.setEnd(end);
        segment.setTrackWidth(DEFAULT_WIDTH);
        return segment;
    }
}
