package com.mtm2.jtraxx.app;

import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.prefs.ApplicationPreferences;
import com.mtm2.jtraxx.io.stock.StockAssets;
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
        return loadWithReport(source, trackIndex, progressListener, null);
    }

    /**
     * @param openedPod when non-null and {@code source} is a {@code .POD}, reuses the in-memory archive from
     *     {@link OpenedTrackPod#read(Path)} so listing and loading do not parse the file twice.
     */
    public TrackLoadResult loadWithReport(
            Path source, int trackIndex, LoadProgressListener progressListener, OpenedTrackPod openedPod)
            throws IOException {
        TrackImportRequest request = new TrackImportRequest(source, trackIndex, preferences, progressListener, openedPod);
        TrackImporter importer = importers.find(source)
                .orElseThrow(() -> new IllegalArgumentException("Unsupported import source: " + source));
        TrackLoadResult result = importer.importTrack(request).toTrackLoadResult();
        TrackDocument document = result.document();
        // As Traxx does when it opens one: an MTM2 track always has the two pictures of the track list.
        if (document.isMtm2() && result.loadPolicy().isEditable()) {
            if (document.getSmallBitmap() == null) {
                document.setSmallBitmap(StockAssets.browsePicture());
            }
            if (document.getLargeBitmap() == null) {
                document.setLargeBitmap(StockAssets.icon());
            }
        }
        return result;
    }
}
