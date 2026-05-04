package com.mtm2.jtraxx.app;

import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.prefs.ApplicationPreferences;
import java.io.IOException;
import java.nio.file.Path;

/**
 * Shared track import entry point for CLI and desktop UI flows.
 */
public final class TrackDocumentLoader {
    private final ApplicationPreferences preferences;
    private final TrackImporterRegistry importers;

    public TrackDocumentLoader() {
        this(ApplicationPreferences.load());
    }

    public TrackDocumentLoader(ApplicationPreferences preferences) {
        this.preferences = preferences != null ? preferences : ApplicationPreferences.defaults();
        this.importers = TrackImporterRegistry.defaults();
    }

    public TrackDocument load(Path source, int trackIndex) throws IOException {
        return loadWithReport(source, trackIndex).document();
    }

    public TrackLoadResult loadWithReport(Path source, int trackIndex) throws IOException {
        return loadWithReport(source, trackIndex, LoadProgressListener.NONE);
    }

    public TrackLoadResult loadWithReport(Path source, int trackIndex, LoadProgressListener progressListener) throws IOException {
        TrackImportRequest request = new TrackImportRequest(source, trackIndex, preferences, progressListener);
        TrackImporter importer = importers.find(source)
                .orElseThrow(() -> new IllegalArgumentException("Unsupported import source: " + source));
        return importer.importTrack(request).toTrackLoadResult();
    }
}
