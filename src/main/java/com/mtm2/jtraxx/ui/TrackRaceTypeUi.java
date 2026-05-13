package com.mtm2.jtraxx.ui;

import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackDocument.TrackOrigin;
import com.mtm2.jtraxx.domain.track.TrackDocument.TrackType;

/**
 * User-visible race type labels; CPR tracks always show as "CPR Racetrack" regardless of SIT numeric value.
 */
public final class TrackRaceTypeUi {

    private TrackRaceTypeUi() {
    }

    public static String displayName(TrackDocument document) {
        if (document == null) {
            return "Unknown";
        }
        TrackOrigin origin = document.getTrackOrigin();
        if (origin == TrackOrigin.CPR) {
            return "CPR Racetrack";
        }
        if (origin == TrackOrigin.TERMINAL_VELOCITY || origin == TrackOrigin.HELLBENDER) {
            return "Level";
        }
        return switch (document.getTrackType()) {
            case UNKNOWN -> "Unknown";
            case DRAG -> "Drag";
            case CIRCUIT -> "Circuit";
            case RALLY -> "Rally";
            case RUMBLE -> "Rumble";
        };
    }

    /** Label for a {@link TrackType} without origin rules (e.g. dialogs that edit the enum directly). */
    public static String label(TrackType type) {
        if (type == null) {
            return "Unknown";
        }
        return switch (type) {
            case UNKNOWN -> "Unknown";
            case DRAG -> "Drag";
            case CIRCUIT -> "Circuit";
            case RALLY -> "Rally";
            case RUMBLE -> "Rumble";
        };
    }
}
