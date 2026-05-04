package com.mtm2.jtraxx.editor;

import com.mtm2.jtraxx.domain.track.TrackCourseSegment;
import com.mtm2.jtraxx.domain.track.TrackDocument;

/**
 * Stateless course edit helpers.
 */
public final class CourseEditService {

    public TrackCourseSegment copySegment(TrackCourseSegment source) {
        TrackCourseSegment copy = new TrackCourseSegment();
        copy.setStart(source.getStart().clone());
        copy.setEnd(source.getEnd().clone());
        copy.setSpeedLimit(source.getSpeedLimit());
        copy.setTrackWidth(source.getTrackWidth());
        return copy;
    }
}


