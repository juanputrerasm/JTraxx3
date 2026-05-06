package com.mtm2.jtraxx.app;

import com.mtm2.jtraxx.prefs.ApplicationPreferences;
import java.nio.file.Path;

/**
 * Immutable input for a track import operation.
 *
 * @param openedPod when non-null (POD opens from the desktop shell), the importer reuses this archive instead of
 *     reading the file again from disk.
 */
public record TrackImportRequest(
        Path source,
        int trackIndex,
        ApplicationPreferences preferences,
        LoadProgressListener progressListener,
        OpenedTrackPod openedPod) {

    public TrackImportRequest(Path source, int trackIndex, ApplicationPreferences preferences, LoadProgressListener progressListener) {
        this(source, trackIndex, preferences, progressListener, null);
    }

    public TrackImportRequest {
        if (source == null) {
            throw new IllegalArgumentException("Import source is required.");
        }
        preferences = preferences != null ? preferences : ApplicationPreferences.defaults();
        progressListener = progressListener != null ? progressListener : LoadProgressListener.NONE;
    }
}
