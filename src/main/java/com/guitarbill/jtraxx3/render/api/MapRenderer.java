package com.guitarbill.jtraxx3.render.api;

import com.guitarbill.jtraxx3.domain.track.TrackDocument;

/**
 * Stable rendering boundary consumed by editor code.
 */
public interface MapRenderer {

    RenderFrame render(TrackDocument document, ViewportDefinition viewport);
}
