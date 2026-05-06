package com.mtm2.jtraxx.app;

import com.mtm2.jtraxx.io.pod.PodArchive;
import com.mtm2.jtraxx.io.pod.PodArchiveReader;
import java.io.IOException;
import java.nio.file.Path;

/**
 * A {@code .POD} file read once from disk so the UI can list embedded track choices and load the selected
 * index without parsing the archive a second time.
 */
public final class OpenedTrackPod {
    private final Path path;
    private final PodArchive archive;

    OpenedTrackPod(Path path, PodArchive archive) {
        this.path = path;
        this.archive = archive;
    }

    /**
     * Reads the full POD into memory (same as opening for {@link PodTrackLoader#load(Path, int)}).
     */
    public static OpenedTrackPod read(Path podPath) throws IOException {
        return new OpenedTrackPod(podPath, new PodArchiveReader().read(podPath));
    }

    public Path path() {
        return path;
    }

    /** For {@link TrackDocumentLoader} / {@link TrackImporterRegistry} in this package only. */
    PodArchive archive() {
        return archive;
    }
}
