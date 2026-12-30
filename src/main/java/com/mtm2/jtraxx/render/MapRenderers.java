package com.mtm2.jtraxx.render;

import com.mtm2.jtraxx.render.api.MapRenderer;
import com.mtm2.jtraxx.render.api.ModelPreview;
import com.mtm2.jtraxx.render.api.RenderFrame;
import com.mtm2.jtraxx.render.api.SceneEffects;
import com.mtm2.jtraxx.render.api.ViewportColors;
import com.mtm2.jtraxx.render.api.ViewportDefinition;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.render.gpu.GpuMapRenderer;
import com.mtm2.jtraxx.render.gpu.GpuModelPreview;
import com.mtm2.jtraxx.render.software.SoftwareMapRenderer;

/** Chooses how the track is drawn. */
public final class MapRenderers {
    /** {@code -Djtraxx.renderer=cpu} keeps the old renderer, to compare the two. */
    private static final String PROPERTY = "jtraxx.renderer";

    private MapRenderers() {
    }

    /** OpenGL, or the CPU when it is asked for or OpenGL does not start on this machine. */
    public static MapRenderer create() {
        return "cpu".equalsIgnoreCase(System.getProperty(PROPERTY)) ? new SoftwareMapRenderer() : new WithFallback();
    }

    public static ModelPreview createModelPreview() {
        return new GpuModelPreview();
    }

    private static final class WithFallback implements MapRenderer {
        private MapRenderer current = new GpuMapRenderer();
        private boolean proven;
        private ViewportColors colors;

        @Override
        public RenderFrame render(TrackDocument document, ViewportDefinition viewport) {
            try {
                RenderFrame frame = current.render(document, viewport);
                proven = true;
                return frame;
            } catch (RuntimeException | LinkageError e) {
                // Only a renderer that never drew is replaced: a later failure is a bug to report.
                if (proven) {
                    throw e;
                }
                System.err.println("OpenGL is not available, drawing on the CPU: " + e.getMessage());
                current = new SoftwareMapRenderer();
                proven = true;
                if (colors != null) {
                    current.setViewportColors(colors);
                }
                return current.render(document, viewport);
            }
        }

        @Override
        public void setViewportColors(ViewportColors value) {
            colors = value;
            current.setViewportColors(value);
        }

        @Override
        public void setEffects(SceneEffects effects) {
            current.setEffects(effects);
        }

        @Override
        public void setPixelScale(int scale) {
            current.setPixelScale(scale);
        }

        @Override
        public void invalidateTextureArgbCaches() {
            current.invalidateTextureArgbCaches();
        }
    }
}
