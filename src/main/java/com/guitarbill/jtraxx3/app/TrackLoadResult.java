package com.guitarbill.jtraxx3.app;

import com.guitarbill.jtraxx3.domain.track.TrackDocument;
import java.util.List;

/**
 * Loaded track plus any non-fatal import issues.
 */
public record TrackLoadResult(TrackDocument document, List<String> warnings) {
}
