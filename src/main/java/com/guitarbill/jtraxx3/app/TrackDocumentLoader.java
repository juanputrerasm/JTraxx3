package com.guitarbill.jtraxx3.app;

import com.guitarbill.jtraxx3.domain.track.TrackDocument;
import com.guitarbill.jtraxx3.io.pod.PodTrackLoader;
import com.guitarbill.jtraxx3.io.txx.TxxTrackReader;
import java.io.IOException;
import java.util.List;
import java.nio.file.Path;
import java.util.Locale;

/**
 * Shared track import entry point for CLI and desktop UI flows.
 */
public final class TrackDocumentLoader {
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
            return new TxxTrackReader(progressListener).readWithReport(source);
        }
        throw new IllegalArgumentException("Unsupported import source: " + source);
    }
}
