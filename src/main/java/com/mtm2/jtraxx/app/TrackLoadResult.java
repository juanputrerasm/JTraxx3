package com.mtm2.jtraxx.app;

import com.mtm2.jtraxx.domain.track.TrackDocument;
import java.util.List;

/**
 * Loaded track plus any non-fatal import issues.
 */
public record TrackLoadResult(TrackDocument document, List<String> warnings, TrackLoadPolicy loadPolicy) {
}
