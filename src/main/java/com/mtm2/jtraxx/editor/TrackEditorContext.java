package com.mtm2.jtraxx.editor;

import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.render.api.MapRenderer;

/**
 * Minimal composition root for editor-facing services.
 */
public record TrackEditorContext(TrackDocument document, MapRenderer renderer) {
}
