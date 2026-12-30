package com.mtm2.jtraxx.io.tex;

import com.mtm2.jtraxx.domain.track.AnimatedTexture;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackTexture;
import com.mtm2.jtraxx.io.pod.PodArchiveGroup;
import openphotex.tv.TvAni;

/** Loads the animated terrain textures of a {@code .ANI}. */
public final class TextureAnimations {
    /** Traxx writes an animation's period times this. */
    private static final double TICKS = 65;

    private TextureAnimations() {
    }

    public static void load(TrackDocument document, PodArchiveGroup group, String aniName) {
        for (TvAni.TextureAnimation from : TvAni.parseAnimations(group.findIn("DATA", aniName).orElse(null))) {
            AnimatedTexture animation = new AnimatedTexture();
            animation.setPeriod((int) Math.round(from.rate() / TICKS));
            for (String frame : from.frames()) {
                TrackTexture texture = ArchiveTextures.find(document.getTextures(), frame);
                animation.getFrameTextureNames().add(texture != null ? texture.getName() : frame);
            }
            document.getAnimatedTextures().add(animation);
        }
    }
}
