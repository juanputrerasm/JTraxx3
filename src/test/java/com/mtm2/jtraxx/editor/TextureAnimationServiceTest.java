package com.mtm2.jtraxx.editor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.mtm2.jtraxx.domain.track.AnimatedTexture;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackTexture;
import java.util.List;
import org.junit.jupiter.api.Test;

class TextureAnimationServiceTest {
    private final TextureAnimationService service = new TextureAnimationService();
    private final TrackDocument document = new TrackDocument();

    private static TrackTexture texture(String name) {
        TrackTexture texture = new TrackTexture();
        texture.setName(name);
        return texture;
    }

    @Test
    void theFirstFrameMakesTheAnimation() {
        TrackTexture water = texture("WATER1.RAW");
        assertNull(service.addFrame(document, water, texture("WATER2.RAW")));
        AnimatedTexture animation = service.of(document, texture("ART\\water1.raw"));
        assertEquals(250, animation.getPeriod());
        assertEquals(List.of("WATER1.RAW", "WATER2.RAW"), animation.getFrameTextureNames());
        // Known by its first picture only.
        assertNull(service.of(document, texture("WATER2.RAW")));
    }

    @Test
    void traxxLimitsHold() {
        TrackTexture water = texture("WATER1.RAW");
        for (int i = 0; i < 7; i++) {
            assertNull(service.addFrame(document, water, texture("F" + i + ".RAW")));
        }
        assertEquals("Max. 8 frames per animation.", service.addFrame(document, water, texture("F8.RAW")));
        assertEquals(8, document.getAnimatedTextures().get(0).getFrameTextureNames().size());
        for (int i = 1; i < 64; i++) {
            assertNull(service.addFrame(document, texture("A" + i + ".RAW"), water));
        }
        assertNotNull(service.addFrame(document, texture("ONEMORE.RAW"), water));
        assertEquals(64, document.getAnimatedTextures().size());
    }
}
