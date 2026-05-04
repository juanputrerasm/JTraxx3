package com.mtm2.jtraxx.io.podtrack;

import com.mtm2.jtraxx.app.LoadProgressListener;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.io.lvl.LvlTrackLoader;
import com.mtm2.jtraxx.io.pod.PodArchive;
import com.mtm2.jtraxx.io.pod.PodArchiveGroup;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

final class TerminalRealityPodTrackLoader {
    private final LoadProgressListener progressListener;
    private final LvlTrackLoader lvlTrackLoader;

    TerminalRealityPodTrackLoader(LoadProgressListener progressListener, LvlTrackLoader lvlTrackLoader) {
        this.progressListener = progressListener != null ? progressListener : LoadProgressListener.NONE;
        this.lvlTrackLoader = lvlTrackLoader;
    }

    TrackDocument load(Path podPath, PodArchiveGroup group, List<PodArchive.Entry> lvlEntries, int trackIndex)
            throws IOException {
        if (trackIndex < 0 || trackIndex >= lvlEntries.size()) {
            throw new IOException("Track index out of range: " + trackIndex);
        }
        PodArchive primary = group.primary();
        TrackDocument document = new TrackDocument();
        document.setSourceName(podPath.getFileName().toString());
        document.setComment(primary.getComment());
        document.setTrackOrigin(FlightPodOriginDetector.fromPodCommentAndPath(primary.getComment(), podPath));
        PodArchive.Entry lvlEntry = lvlEntries.get(trackIndex);
        if (PodTrackChoiceCatalog.isTunnelFlightLvl(primary.getEntryBytes(lvlEntry))) {
            throw new IOException(
                    "Tunnel/interior level is not supported (terrain references .TNL). Open a surface level instead.");
        }
        progress("Reading flight level " + lvlEntry.name(), 12);
        lvlTrackLoader.loadTerminalRealityLvl(document, group, lvlEntry);
        progress("POD track loaded", 95);
        return document;
    }

    private void progress(String message, int percent) {
        progressListener.onProgress(message, percent);
    }
}
