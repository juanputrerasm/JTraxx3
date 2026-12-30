package com.mtm2.jtraxx.domain.track;

public final class TrackCourseSegment {
    private int[] start = new int[3];
    private int[] end = new int[3];
    private int speedLimit;
    private int trackWidth;
    /** Two words Traxx stores and never uses; kept so that a TXX saves back unchanged. */
    private int[] spare = new int[2];

    public int[] getStart() {
        return start;
    }

    public void setStart(int[] start) {
        this.start = start;
    }

    public int[] getEnd() {
        return end;
    }

    public void setEnd(int[] end) {
        this.end = end;
    }

    public int getSpeedLimit() {
        return speedLimit;
    }

    public void setSpeedLimit(int speedLimit) {
        this.speedLimit = speedLimit;
    }

    public int getTrackWidth() {
        return trackWidth;
    }

    public void setTrackWidth(int trackWidth) {
        this.trackWidth = trackWidth;
    }

    public int[] getSpare() {
        return spare;
    }

    public void setSpare(int[] spare) {
        this.spare = spare;
    }
}
