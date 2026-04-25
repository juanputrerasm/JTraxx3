package com.mtm2.jtraxx.app;

import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.io.pod.PodTrackLoader;
import com.mtm2.jtraxx.io.sit.TrackEdSitLoader;
import com.mtm2.jtraxx.io.txx.TxxTrackReader;
import com.mtm2.jtraxx.prefs.ApplicationPreferences;
import java.io.IOException;
import java.util.List;
import java.nio.file.Path;
import java.util.Locale;

/**
 * Shared track import entry point for CLI and desktop UI flows.
 */
public final class TrackDocumentLoader {
    private final ApplicationPreferences preferences;

    public TrackDocumentLoader() {
        this(ApplicationPreferences.load());
    }

    public TrackDocumentLoader(ApplicationPreferences preferences) {
        this.preferences = preferences != null ? preferences : ApplicationPreferences.defaults();
    }

    public TrackDocument load(Path source, int trackIndex) throws IOException {
        return loadWithReport(source, trackIndex).document();
    }

    public TrackLoadResult loadWithReport(Path source, int trackIndex) throws IOException {
        return loadWithReport(source, trackIndex, LoadProgressListener.NONE);
    }

    public TrackLoadResult loadWithReport(Path source, int trackIndex, LoadProgressListener progressListener) throws IOException {
        String lowerName = source.getFileName().toString().toLowerCase(Locale.ROOT);
        if (lowerName.endsWith(".pod")) {
            return new TrackLoadResult(new PodTrackLoader(progressListener).load(source, trackIndex), List.of());
        }
        if (lowerName.endsWith(".txx")) {
            return new TxxTrackReader(progressListener, preferences.artFolder(), preferences.modelsFolder()).readWithReport(source);
        }
        if (lowerName.endsWith(".sit")) {
            return new TrackEdSitLoader(progressListener).loadWithReport(source);
        }
        throw new IllegalArgumentException("Unsupported import source: " + source);
    }
}
