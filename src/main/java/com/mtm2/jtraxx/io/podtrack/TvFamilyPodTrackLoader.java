package com.mtm2.jtraxx.io.podtrack;

import com.mtm2.jtraxx.app.LoadProgressListener;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.io.lvl.LvlTrackLoader;
import com.mtm2.jtraxx.io.pod.PodArchive;
import com.mtm2.jtraxx.io.pod.PodArchiveGroup;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

/**
 * TV-family POD load path: where {@code .LVL} is the principal orchestration file (not MTM-family {@code .SIT}
 * tracks). Picks a surface {@code .LVL} from {@link PodTrackChoiceCatalog#tvFamilySurfaceLvlEntries} and runs
 * {@link LvlTrackLoader#loadTvFamilyLvl}.
 */
final class TvFamilyPodTrackLoader {
    private final LoadProgressListener progressListener;
    private final LvlTrackLoader lvlTrackLoader;

    TvFamilyPodTrackLoader(LoadProgressListener progressListener, LvlTrackLoader lvlTrackLoader) {
        this.progressListener = progressListener != null ? progressListener : LoadProgressListener.NONE;
        this.lvlTrackLoader = lvlTrackLoader;
    }

    /**
     * @param lvlEntries surface levels only (terrain slot referencing {@code .TNL} tunnel worlds already excluded)
     */
    TrackDocument load(Path podPath, PodArchiveGroup group, List<PodArchive.Entry> lvlEntries, int trackIndex)
            throws IOException {
        if (trackIndex < 0 || trackIndex >= lvlEntries.size()) {
            throw new IOException("Track index out of range: " + trackIndex);
        }
        PodArchive primary = group.primary();
        TrackDocument document = new TrackDocument();
        document.setSourceName(podPath.getFileName().toString());
        document.setComment(primary.getComment());
        document.setTrackOrigin(TvFamilyPodOriginDetector.fromPodArchive(primary));
        PodArchive.Entry lvlEntry = lvlEntries.get(trackIndex);
        progress("Reading TV-family LVL " + lvlEntry.name(), 12);
        lvlTrackLoader.loadTvFamilyLvl(document, group, lvlEntry);
        progress("POD track loaded", 95);
        return document;
    }

    private void progress(String message, int percent) {
        progressListener.onProgress(message, percent);
    }
}
