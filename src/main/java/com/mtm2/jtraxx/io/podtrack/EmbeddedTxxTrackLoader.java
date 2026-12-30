package com.mtm2.jtraxx.io.podtrack;

import com.mtm2.jtraxx.app.LoadProgressListener;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.io.pod.PodArchive;
import com.mtm2.jtraxx.io.sit.SitTrackOriginDetector;
import com.mtm2.jtraxx.io.txx.TxxTrackReader;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Optional;

/**
 * Detects a Traxx working-file payload embedded after textual SIT preamble and loads it via {@link TxxTrackReader},
 * merging {@link SitTrackOriginDetector} hints from the preamble and TRAXX magic for {@link TrackDocument.TrackOrigin}.
 */
final class EmbeddedTxxTrackLoader {
    private final LoadProgressListener progressListener;

    EmbeddedTxxTrackLoader(LoadProgressListener progressListener) {
        this.progressListener = progressListener != null ? progressListener : LoadProgressListener.NONE;
    }

    /**
     * When {@code sitBytes} contains {@code TRAXXV1}/{@code TRAXXV2}, parses the binary tail as TXX and returns a
     * hydrated document; otherwise returns empty so {@link PodSitTrackLoader} handles classic SIT-only tracks.
     */
    Optional<TrackDocument> tryLoad(
            PodArchive.Entry sitEntry,
            byte[] sitBytes,
            String archiveComment,
            Path siblingDirectory) throws IOException {
        int embeddedTxxOffset = PodTrackChoiceCatalog.indexOfTraxxBinary(sitBytes);
        if (embeddedTxxOffset < 0) {
            return Optional.empty();
        }

        TrackDocument.TrackOrigin origin = SitTrackOriginDetector.fromEmbeddedTraxxMagic(sitBytes, embeddedTxxOffset);
        TrackDocument embedded = new TxxTrackReader(progressListener)
                .readWithReport(
                        Arrays.copyOfRange(sitBytes, embeddedTxxOffset, sitBytes.length),
                        sitEntry.name(),
                        siblingDirectory)
                .document();
        embedded.setTrackOrigin(origin == TrackDocument.TrackOrigin.UNKNOWN ? TrackDocument.TrackOrigin.MTM2 : origin);
        embedded.setComment(archiveComment);
        return Optional.of(embedded);
    }
}
