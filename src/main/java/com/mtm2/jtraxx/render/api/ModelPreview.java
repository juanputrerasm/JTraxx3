package com.mtm2.jtraxx.render.api;

import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackModel;

/** Draws one model by itself. */
public interface ModelPreview {
    /**
     * @param scale picture pixels per window pixel
     * @param yaw the heading the model is looked at in, in degrees; 0 looks north
     * @param elevation how far above the model the eye is, in degrees
     * @param zoom 1 shows all of the model from any side
     * @param seconds the time animated textures are shown at
     */
    record View(int width, int height, int scale, double yaw, double elevation, double zoom, double seconds) {
    }

    /** Uses the textures and the palette of a track. */
    RenderFrame render(TrackDocument document, TrackModel model, View view, int background);

    /** Call after changing the palette, the textures or the model. */
    void forget();
}
