package com.mtm2.jtraxx.io.podtrack;

import com.mtm2.jtraxx.domain.track.TrackDocument;
import java.nio.file.Path;
import java.util.Locale;

/**
 * Identifies Terminal-Reality flight-combat PODs (TV / Fury³ / Hellbender) from archive metadata.
 */
public final class FlightPodOriginDetector {

    private FlightPodOriginDetector() {}

    public static TrackDocument.TrackOrigin fromPodCommentAndPath(String comment, Path podPath) {
        String c = comment == null ? "" : comment.toLowerCase(Locale.ROOT);
        String file = podPath != null ? podPath.getFileName().toString().toLowerCase(Locale.ROOT) : "";
        if (c.contains("hellbender")) {
            return TrackDocument.TrackOrigin.HELLBENDER;
        }
        if (c.contains("fury3") || c.contains("fury³")) {
            return TrackDocument.TrackOrigin.FURY3;
        }
        if (file.contains("fury3")) {
            return TrackDocument.TrackOrigin.FURY3;
        }
        if (c.startsWith("tv ") || c.contains("terminal velocity")) {
            return TrackDocument.TrackOrigin.TERMINAL_VELOCITY;
        }
        if (file.contains("cdrom") || file.contains("disk.pod")) {
            return TrackDocument.TrackOrigin.TERMINAL_VELOCITY;
        }
        return TrackDocument.TrackOrigin.TERMINAL_VELOCITY;
    }
}
