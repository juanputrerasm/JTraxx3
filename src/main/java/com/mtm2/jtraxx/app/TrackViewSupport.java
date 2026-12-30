package com.mtm2.jtraxx.app;

import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.render.api.ViewportDefinition;
import java.util.Arrays;
import openphotex.tv.TvTnl;

/**
 * Shared camera and framing helpers for CLI and desktop viewport flows.
 */
public final class TrackViewSupport {
    private TrackViewSupport() {
    }

    public static int[] computeSuggestedCenter(TrackDocument document) {
        Bounds bounds = new Bounds();
        document.getBoxes().forEach(box -> bounds.include(box.getPosition()[0], box.getPosition()[1]));
        document.getTrucks().forEach(truck -> bounds.include(truck.getPosition()[0], truck.getPosition()[1]));
        document.getPrimaryCourse().getSegments().forEach(segment -> {
            bounds.include(segment.getStart()[0], segment.getStart()[1]);
            bounds.include(segment.getEnd()[0], segment.getEnd()[1]);
        });
        document.getExtendedCourses().forEach(course -> course.getSegments().forEach(segment -> {
            bounds.include(segment.getStart()[0], segment.getStart()[1]);
            bounds.include(segment.getEnd()[0], segment.getEnd()[1]);
        }));

        if (!bounds.hasValues()) {
            int half = document.trackWorldExtent() / 2;
            return new int[] { half, half };
        }
        return new int[] {
            (bounds.minX + bounds.maxX) / 2,
            (bounds.minY + bounds.maxY) / 2
        };
    }

    public static PerspectiveDefaults computePerspectiveDefaults(TrackDocument document) {
        if (document.getTunnel() != null) {
            // The middle of the mouth's corners: the centre itself lies in the wall of a tube that is open on one side.
            double[] mouth = Arrays.stream(TvTnl.tunnelSegmentGeometry(document.getTunnel().segments().get(0)).ringA())
                    .reduce(new double[2], (sum, corner) -> new double[] {sum[0] + corner[0], sum[1] + corner[1]});
            int corners = document.getTunnel().segments().get(0).sides();
            int[] start = TrackDocument.TUNNEL_START;
            return new PerspectiveDefaults(
                    start[0] + (int) (mouth[0] / corners / 64), start[1] + 16, start[2] * 3 + (int) (mouth[1] / corners * 3 / 128),
                    0, 0, 60, 16384);
        }
        int[] center = computeSuggestedCenter(document);
        Bounds bounds = new Bounds();
        document.getBoxes().forEach(box -> bounds.include(box.getPosition()[0], box.getPosition()[1]));
        document.getPrimaryCourse().getSegments().forEach(segment -> {
            bounds.include(segment.getStart()[0], segment.getStart()[1]);
            bounds.include(segment.getEnd()[0], segment.getEnd()[1]);
        });
        if (!bounds.hasValues()) {
            bounds.include(center[0] - 2048, center[1] - 2048);
            bounds.include(center[0] + 2048, center[1] + 2048);
        }

        int spanX = bounds.maxX - bounds.minX;
        int spanY = bounds.maxY - bounds.minY;
        int span = Math.max(2048, Math.max(spanX, spanY));
        int extent = document.trackWorldExtent();
        float maxElev = document.getTerrain().getRawLegacyWholeMax() * 3.0f;
        int farClip = Math.max(extent / 2, span * 2);
        farClip = Math.max(farClip, (int) Math.ceil(Math.hypot(extent, maxElev) + 4096.0));
        return new PerspectiveDefaults(
                center[0] - span / 3,
                center[1] - span / 2,
                1400,
                35.0f,
                -24.0f,
                60.0f,
                farClip);
    }

    public record PerspectiveDefaults(
            int cameraX,
            int cameraY,
            int cameraZ,
            float yawDegrees,
            float pitchDegrees,
            float fovDegrees,
            int farClipWorld) {
    }

    private static final class Bounds {
        private int minX = Integer.MAX_VALUE;
        private int minY = Integer.MAX_VALUE;
        private int maxX = Integer.MIN_VALUE;
        private int maxY = Integer.MIN_VALUE;

        private void include(int x, int y) {
            minX = Math.min(minX, x);
            minY = Math.min(minY, y);
            maxX = Math.max(maxX, x);
            maxY = Math.max(maxY, y);
        }

        private boolean hasValues() {
            return minX <= maxX && minY <= maxY;
        }
    }
}
