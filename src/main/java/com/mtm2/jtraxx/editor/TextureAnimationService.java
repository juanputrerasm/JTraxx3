package com.mtm2.jtraxx.editor;

import com.mtm2.jtraxx.domain.track.AnimatedTexture;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackTexture;
import java.util.List;

/** Animated terrain textures, as in TrackPODAnitextures.cpp. An animation is known by its first picture. */
public final class TextureAnimationService {
    public static final int MAX_ANIMATIONS = 64;
    public static final int MAX_FRAMES = 8;
    private static final int NEW_PERIOD = 250;

    /** The animation that starts with a texture, or null. */
    public AnimatedTexture of(TrackDocument document, TrackTexture texture) {
        for (AnimatedTexture animation : document.getAnimatedTextures()) {
            List<String> frames = animation.getFrameTextureNames();
            if (!frames.isEmpty() && TextureEditService.sameTexture(frames.get(0), texture.getName())) {
                return animation;
            }
        }
        return null;
    }

    /**
     * Shows another texture after the ones a texture already changes into; the first one makes an animation.
     *
     * @return why it cannot, or null
     */
    public String addFrame(TrackDocument document, TrackTexture first, TrackTexture frame) {
        AnimatedTexture animation = of(document, first);
        if (animation == null) {
            if (document.getAnimatedTextures().size() >= MAX_ANIMATIONS) {
                return "Max. number of animations reached.";
            }
            animation = new AnimatedTexture();
            animation.setPeriod(NEW_PERIOD);
            animation.getFrameTextureNames().add(first.getName());
            document.getAnimatedTextures().add(animation);
        }
        if (animation.getFrameTextureNames().size() >= MAX_FRAMES) {
            return "Max. " + MAX_FRAMES + " frames per animation.";
        }
        animation.getFrameTextureNames().add(frame.getName());
        return null;
    }
}
