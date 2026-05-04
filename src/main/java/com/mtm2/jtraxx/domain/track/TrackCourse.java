package com.mtm2.jtraxx.domain.track;

import java.util.ArrayList;
import java.util.List;

public final class TrackCourse {
    private final List<TrackCourseSegment> segments = new ArrayList<>();

    public List<TrackCourseSegment> getSegments() {
        return segments;
    }
}


