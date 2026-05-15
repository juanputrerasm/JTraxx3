package com.mtm2.jtraxx.app;

import com.mtm2.jtraxx.domain.track.TrackDocument;
import java.util.List;

/**
 * Result returned by a format-specific importer.
 */
public record TrackImportResult(TrackDocument document, List<String> warnings, TrackLoadPolicy loadPolicy) {

    public TrackImportResult {
        if (document == null) {
            throw new IllegalArgumentException("Imported document is required.");
        }
        warnings = warnings != null ? List.copyOf(warnings) : List.of();
        loadPolicy = loadPolicy != null ? loadPolicy : TrackLoadPolicy.editable(TrackLoadPolicy.SourceKind.TXX);
    }

    TrackLoadResult toTrackLoadResult() {
        return new TrackLoadResult(document, warnings, loadPolicy);
    }
}
