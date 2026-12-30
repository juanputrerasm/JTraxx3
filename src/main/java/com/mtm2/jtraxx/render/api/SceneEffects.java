package com.mtm2.jtraxx.render.api;

/**
 * What moves, fades or is lit in the picture.
 *
 * @param seconds the time animated textures are shown at; 0 shows their first pictures
 * @param fog whether the ground fades into the horizon's colour towards the draw distance
 * @param light whether the ground shows the light and shadows kept in the track
 */
public record SceneEffects(double seconds, boolean fog, boolean light) {
    public static final SceneEffects NONE = new SceneEffects(0, false, true);
}
