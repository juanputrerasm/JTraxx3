package com.mtm2.jtraxx.app;

import com.mtm2.jtraxx.prefs.ApplicationPreferences;
import java.nio.file.Path;

/**
 * Immutable input for a track import operation.
 */
public record TrackImportRequest(
        Path source,
        int trackIndex,
        ApplicationPreferences preferences,
        LoadProgressListener progressListener) {

    public TrackImportRequest {
        if (source == null) {
            throw new IllegalArgumentException("Import source is required.");
        }
        preferences = preferences != null ? preferences : ApplicationPreferences.defaults();
        progressListener = progressListener != null ? progressListener : LoadProgressListener.NONE;
    }
}
