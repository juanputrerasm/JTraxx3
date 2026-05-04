package com.mtm2.jtraxx.domain.track;

import java.util.List;

/**
 * Parsed tunnel spine data from a {@code .TNL} file (Terminal Velocity family).
 */
public final class FlightTunnelLink {
    private final String sourceLvlEntryName;
    private final String tnlTitle;
    private final int declaredSegmentCount;
    private final List<int[]> segmentCornerLines;

    public FlightTunnelLink(
            String sourceLvlEntryName,
            String tnlTitle,
            int declaredSegmentCount,
            List<int[]> segmentCornerLines) {
        this.sourceLvlEntryName = sourceLvlEntryName != null ? sourceLvlEntryName : "";
        this.tnlTitle = tnlTitle != null ? tnlTitle : "";
        this.declaredSegmentCount = declaredSegmentCount;
        this.segmentCornerLines = segmentCornerLines != null ? List.copyOf(segmentCornerLines) : List.of();
    }

    public String getSourceLvlEntryName() {
        return sourceLvlEntryName;
    }

    public String getTnlTitle() {
        return tnlTitle;
    }

    public int getDeclaredSegmentCount() {
        return declaredSegmentCount;
    }

    /**
     * First data line of each tunnel segment (five comma-separated ints from the game file).
     */
    public List<int[]> getSegmentCornerLines() {
        return segmentCornerLines;
    }
}
