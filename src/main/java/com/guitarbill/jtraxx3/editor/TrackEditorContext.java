package com.guitarbill.jtraxx3.editor;

import com.guitarbill.jtraxx3.domain.track.TrackDocument;
import com.guitarbill.jtraxx3.render.api.MapRenderer;

/**
 * Minimal composition root for editor-facing services.
 */
public record TrackEditorContext(TrackDocument document, MapRenderer renderer) {
}
