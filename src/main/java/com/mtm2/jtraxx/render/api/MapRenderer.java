package com.mtm2.jtraxx.render.api;

import com.mtm2.jtraxx.domain.track.TrackDocument;

/**
 * Stable rendering boundary consumed by editor code.
 */
public interface MapRenderer {

    RenderFrame render(TrackDocument document, ViewportDefinition viewport);

    void setViewportColors(ViewportColors colors);

    /** Animation time, fog and light. A renderer may ignore them. */
    default void setEffects(SceneEffects effects) {
    }

    /** Picture pixels per viewport pixel, for displays with small pixels. A renderer may ignore it. */
    default void setPixelScale(int scale) {
    }

    /** Call after changing a texture's pixels or a model's shape in place. */
    void invalidateTextureArgbCaches();
}
