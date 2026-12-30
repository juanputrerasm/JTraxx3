package com.mtm2.jtraxx.render.gpu;

import static org.lwjgl.opengl.GL33C.*;

import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.render.api.MapRenderer;
import com.mtm2.jtraxx.render.api.RenderFrame;
import com.mtm2.jtraxx.render.api.SceneEffects;
import com.mtm2.jtraxx.render.api.ViewportColors;
import com.mtm2.jtraxx.render.api.ViewportDefinition;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;

/**
 * Draws the track with OpenGL into memory: nothing reaches the screen from here, so the same call feeds the
 * window and the command line. The document is read only while {@link #render} runs.
 */
public final class GpuMapRenderer implements MapRenderer {
    private static final int MAP_BACKGROUND = 0x5A2A1A;
    /** The palette's fixed last entries, as Traxx sets them. */
    private static final int[] SYSTEM_COLORS = {
        0xE0E0E0, 0xA0A0A4, 0x808080, 0xFF0000, 0x00FF00, 0xFFFF00, 0x0000FF, 0xFF00FF, 0x00FFFF, 0xFFFFFF
    };

    private ViewportColors colors = ViewportColors.defaults();
    private SceneEffects effects = SceneEffects.NONE;
    /** The sky's colour where it meets the ground: the preference, or the level's own. */
    private int horizon;
    private int pixelScale = 1;
    private boolean texturesChanged;
    private Gl gl;

    /** What lives on the GL thread. */
    private static final class Gl {
        final TextureStore textures = new TextureStore();
        final TerrainPass terrain = new TerrainPass();
        final ScenePass scene = new ScenePass(textures);
        final ShaderProgram sky = ShaderProgram.create(Shaders.SKY_VERTEX, Shaders.SKY_FRAGMENT);
        final ShaderProgram water = ShaderProgram.create(Shaders.WATER_VERTEX, Shaders.WATER_FRAGMENT);
        final int emptyVao = glGenVertexArrays();
        final Surface surface = new Surface();
    }

    @Override
    public void setViewportColors(ViewportColors colors) {
        this.colors = colors;
    }

    @Override
    public void setEffects(SceneEffects effects) {
        this.effects = effects;
    }

    @Override
    public void setPixelScale(int scale) {
        pixelScale = Math.max(1, Math.min(3, scale));
    }

    /** Call after changing a texture's pixels or a model's shape in place. New objects are noticed without it. */
    @Override
    public void invalidateTextureArgbCaches() {
        texturesChanged = true;
    }

    @Override
    public RenderFrame render(TrackDocument document, ViewportDefinition viewport) {
        ViewportDefinition view = viewport;
        int scale = pixelScale;
        int width = Math.max(1, view.width());
        int height = Math.max(1, view.height());
        boolean refresh = texturesChanged;
        texturesChanged = false;
        ViewCamera camera = new ViewCamera(view);
        BufferedImage image = new BufferedImage(width * scale, height * scale, BufferedImage.TYPE_INT_ARGB);
        int[] pixels = ((DataBufferInt) image.getRaster().getDataBuffer()).getData();
        GlThread.call(() -> {
            draw(document, view, camera, scale, refresh, pixels);
            return null;
        });
        Graphics2D g = image.createGraphics();
        g.scale(scale, scale);
        LabelPainter.paint(g, document, view, camera, colors);
        g.dispose();
        return new RenderFrame(width, height, pixels, scale);
    }

    private void draw(TrackDocument document, ViewportDefinition view, ViewCamera camera, int scale, boolean refresh, int[] pixels) {
        if (gl == null) {
            gl = new Gl();
        }
        Surface.forgetErrors();
        if (refresh) {
            gl.textures.clear();
        }
        gl.textures.setPalette(palette(document.getPalette().getActData()));
        gl.terrain.update(document, view, gl.textures);
        gl.scene.update(document, view, camera, colors);
        int skyPicture = camera.perspective && view.showBackdrop() ? gl.textures.trueColourLayer(document.getSkyTexture()) : TextureStore.NONE;
        horizon = document.getSkyHorizon() != null ? document.getSkyHorizon() : colors.skyBottom();
        gl.terrain.update(document, view, gl.textures);

        gl.surface.begin(Math.max(1, view.width()) * scale, Math.max(1, view.height()) * scale, MAP_BACKGROUND);
        gl.textures.bind(effects.seconds());

        if (camera.perspective) {
            drawSky(view, camera, skyPicture, document.getSkyHorizon() != null && document.getSkyTexture() == null);
            frame(gl.scene.meshShader(), view, camera, false);
            gl.scene.drawBackdrop();
        }
        if (document.getTunnel() == null) {
            frame(gl.terrain.begin(document, view, camera, colors.terrainWire(), colors.topDownGrid(), scale), view, camera, true);
            gl.terrain.draw(camera);
        }
        ShaderProgram meshes = gl.scene.meshShader();
        frame(meshes, view, camera, true);
        meshes.setBoolean("repeats", true);
        gl.scene.drawRoad();
        meshes.setBoolean("repeats", false);
        gl.scene.drawSolids();

        frame(gl.scene.lineShader(camera, view, scale), view, camera, false);
        if (camera.perspective && view.terrainOccludesObjectAndGroundBoxGrids()) {
            glEnable(GL_DEPTH_TEST);
        } else {
            glDisable(GL_DEPTH_TEST);
        }
        gl.scene.drawWires();
        if (camera.perspective && view.showWater() && document.getWaterLevel() > 0
                && view.waterRenderStyle() == ViewportDefinition.WaterRenderStyle.FLAT_BLUE_GRID) {
            drawWaterGrid(document, view, camera, scale);
        }
        // Courses and trucks show through everything, as Traxx's overlay does.
        glDisable(GL_DEPTH_TEST);
        frame(gl.scene.meshShader(), view, camera, false);
        gl.scene.drawTruckBodies();
        frame(gl.scene.lineShader(camera, view, scale), view, camera, false);
        gl.scene.drawMarks();

        gl.surface.finish(pixels);
    }

    /** The values every shader takes. A shader without one of them ignores it. */
    private void frame(ShaderProgram shader, ViewportDefinition view, ViewCamera camera, boolean fades) {
        TextureStore.setSamplers(shader);
        shader.setMatrix4("viewProjection", camera.matrix);
        shader.setVec3("eye", camera.eye.x(), camera.eye.y(), camera.eye.z());
        shader.setFloat("invGamma", view.displayGamma() > 0.01f ? 1 / view.displayGamma() : 1);
        shader.setBoolean("showLight", effects.light());
        int fog = horizon;
        shader.setVec4("fogColor", ((fog >> 16) & 255) / 255f, ((fog >> 8) & 255) / 255f, (fog & 255) / 255f,
                effects.fog() && fades && camera.perspective ? 1 : 0);
        shader.setVec2("fogReach", view.farClipWorld() * 0.35f, view.farClipWorld() * 0.95f);
    }

    private void drawSky(ViewportDefinition view, ViewCamera camera, int picture, boolean stars) {
        gl.sky.use();
        TextureStore.setSamplers(gl.sky);
        gl.sky.setFloat("invGamma", view.displayGamma() > 0.01f ? 1 / view.displayGamma() : 1);
        color(gl.sky, "top", stars ? horizon : colors.skyTop());
        gl.sky.setBoolean("stars", stars);
        color(gl.sky, "bottom", horizon);
        gl.sky.setInt("picture", picture);
        gl.sky.setVec3("forward", camera.forward.x(), camera.forward.y(), camera.forward.z());
        gl.sky.setVec3("across", camera.across.x(), camera.across.y(), camera.across.z());
        gl.sky.setVec3("downward", camera.down.x(), camera.down.y(), camera.down.z());
        glDepthMask(false);
        glDisable(GL_DEPTH_TEST);
        glBindVertexArray(gl.emptyVao);
        glDrawArrays(GL_TRIANGLES, 0, 3);
        glEnable(GL_DEPTH_TEST);
        glDepthMask(true);
    }

    private void drawWaterGrid(TrackDocument document, ViewportDefinition view, ViewCamera camera, int scale) {
        gl.water.use();
        frame(gl.water, view, camera, false);
        gl.water.setFloat("extent", document.trackWorldExtent());
        gl.water.setFloat("waterZ", document.getWaterLevel() * TerrainPass.ALTITUDE_SCALE);
        gl.water.setFloat("gridWidth", scale);
        gl.water.setFloat("reach", view.farClipWorld());
        gl.water.setBoolean("roundReach", view.terrainGridExtentMode() == ViewportDefinition.TerrainGridExtentMode.CIRCULAR_XY_RADIUS);
        glEnable(GL_DEPTH_TEST);
        glDepthMask(false);
        glEnable(GL_BLEND);
        glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);
        glBindVertexArray(gl.emptyVao);
        glDrawArrays(GL_TRIANGLES, 0, 6);
        glDisable(GL_BLEND);
        glDepthMask(true);
    }

    private static void color(ShaderProgram shader, String name, int rgb) {
        shader.setVec3(name, ((rgb >> 16) & 255) / 255f, ((rgb >> 8) & 255) / 255f, (rgb & 255) / 255f);
    }

    /** The colours of a track, with Windows' ten at the end. */
    static int[] palette(byte[] act) {
        int[] palette = new int[256];
        for (int i = 0; i < 256; i++) {
            palette[i] = act != null && act.length >= 768
                    ? Byte.toUnsignedInt(act[i * 3]) << 16 | Byte.toUnsignedInt(act[i * 3 + 1]) << 8 | Byte.toUnsignedInt(act[i * 3 + 2])
                    : i * 0x010101;
        }
        if (act != null && act.length >= 768) {
            System.arraycopy(SYSTEM_COLORS, 0, palette, 246, SYSTEM_COLORS.length);
        }
        return palette;
    }
}
