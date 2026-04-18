package com.mtm2.jtraxx.render.api;

import com.mtm2.jtraxx.domain.track.TrackDocument;

/**
 * Stable rendering boundary consumed by editor code.
 */
public interface MapRenderer {

    RenderFrame render(TrackDocument document, ViewportDefinition viewport);
}
