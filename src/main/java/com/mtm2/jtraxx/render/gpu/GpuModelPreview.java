package com.mtm2.jtraxx.render.gpu;

import static org.lwjgl.opengl.GL33C.*;

import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackDocument.TrackOrigin;
import com.mtm2.jtraxx.domain.track.TrackModel;
import com.mtm2.jtraxx.domain.track.TrackTexture;
import com.mtm2.jtraxx.render.api.ModelPreview;
import com.mtm2.jtraxx.render.api.RenderFrame;
import java.util.HashMap;
import java.util.Map;

/** One model in the middle of an empty picture. */
public final class GpuModelPreview implements ModelPreview {
    private static final float RADIUS = 100;
    private static final double FIELD_OF_VIEW = 45;

    private Gl gl;

    /** What lives on the GL thread. */
    private static final class Gl {
        final TextureStore textures = new TextureStore();
        final ShaderProgram shader = ShaderProgram.create(Shaders.MESH_VERTEX, Shaders.MESH_FRAGMENT);
        final Surface surface = new Surface();
        final GpuMesh mesh = new GpuMesh();
        final int instance = glGenBuffers();
        /** The model in {@link #mesh}. */
        TrackModel model;
        float[] place;
    }

    @Override
    public RenderFrame render(TrackDocument document, TrackModel model, View view, int background) {
        int width = Math.max(1, view.width()) * view.scale();
        int height = Math.max(1, view.height()) * view.scale();
        int[] pixels = new int[width * height];
        GlThread.call(() -> {
            if (gl == null) {
                gl = new Gl();
            }
            draw(document, model, view, width, height, background, pixels);
            return null;
        });
        return new RenderFrame(Math.max(1, view.width()), Math.max(1, view.height()), pixels, view.scale());
    }

    @Override
    public void forget() {
        GlThread.call(() -> {
            if (gl != null) {
                gl.model = null;
            }
            return null;
        });
    }

    private void draw(TrackDocument document, TrackModel model, View view, int width, int height, int background, int[] pixels) {
        Surface.forgetErrors();
        if (gl.model != model) {
            gl.textures.clear();
            gl.textures.setPalette(GpuMapRenderer.palette(document.getPalette().getActData()));
            Map<String, TrackTexture> byName = new HashMap<>();
            for (TrackTexture texture : document.getModelTextures()) {
                byName.put(SceneMeshes.nameKey(texture.getName()), texture);
            }
            MeshBuilder mesh = SceneMeshes.model(model, SceneMeshes.modelDivisor(document.getTrackOrigin()), byName, gl.textures);
            gl.mesh.upload(mesh);
            gl.place = place(mesh.triangles.toArray());
            gl.model = model;
        }
        FloatList instance = new FloatList();
        instance.add(gl.place).add(0).add(0).add(0).add(0);
        glBindBuffer(GL_ARRAY_BUFFER, gl.instance);
        glBufferData(GL_ARRAY_BUFFER, instance.toArray(), GL_STREAM_DRAW);

        gl.surface.begin(width, height, background);
        gl.textures.bind(view.seconds());
        gl.shader.use();
        TextureStore.setSamplers(gl.shader);
        gl.shader.setMatrix4("viewProjection", camera(view));
        gl.shader.setVec3("eye", 0, 0, 0);
        gl.shader.setFloat("invGamma", 1);
        gl.shader.setBoolean("showLight", false);
        gl.shader.setBoolean("repeats", false);
        gl.shader.setVec4("fogColor", 0, 0, 0, 0);
        gl.shader.setVec2("fogReach", 1, 2);
        // As in the game: a sign's two sides are two faces in one plane.
        if (document.getTrackOrigin() != TrackOrigin.TERMINAL_VELOCITY && document.getTrackOrigin() != TrackOrigin.HELLBENDER) {
            glEnable(GL_CULL_FACE);
        }
        gl.mesh.drawTriangles(gl.instance, 0, 1);
        glDisable(GL_CULL_FACE);
        gl.surface.finish(pixels);
    }

    /** Brings the model's middle to the origin and its size to {@link #RADIUS}. */
    private static float[] place(float[] triangles) {
        float[] least = {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE};
        float[] most = {-Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
        for (int i = 0; i < triangles.length; i += MeshBuilder.TRIANGLE_FLOATS) {
            for (int axis = 0; axis < 3; axis++) {
                least[axis] = Math.min(least[axis], triangles[i + axis]);
                most[axis] = Math.max(most[axis], triangles[i + axis]);
            }
        }
        if (triangles.length == 0) {
            return Affine.IDENTITY;
        }
        double diagonal = Math.sqrt(square(most[0] - least[0]) + square(most[1] - least[1]) + square(most[2] - least[2]));
        float scale = diagonal > 0 ? (float) (2 * RADIUS / diagonal) : 1;
        return new float[] {
            scale, 0, 0, 0, 0, scale, 0, 0, 0, 0, scale, 0,
            -scale * (least[0] + most[0]) / 2, -scale * (least[1] + most[1]) / 2, -scale * (least[2] + most[2]) / 2, 1
        };
    }

    private static double square(double value) {
        return value * value;
    }

    /** Looks at the origin from a heading and a height, the way {@link ViewCamera} builds its matrix. */
    private static float[] camera(View view) {
        double yaw = Math.toRadians(view.yaw());
        double pitch = Math.toRadians(-view.elevation());
        double fit = 1 / Math.tan(Math.toRadians(FIELD_OF_VIEW / 2));
        double distance = RADIUS / Math.sin(Math.toRadians(FIELD_OF_VIEW / 2)) / Math.max(0.1, view.zoom());
        double aspect = Math.max(1, view.width()) / (double) Math.max(1, view.height());
        double[] ahead = {Math.sin(yaw) * Math.cos(pitch), Math.cos(yaw) * Math.cos(pitch), Math.sin(pitch)};
        double[] right = {Math.cos(yaw), -Math.sin(yaw), 0};
        double[] up = {-Math.sin(yaw) * Math.sin(pitch), -Math.cos(yaw) * Math.sin(pitch), Math.cos(pitch)};
        double near = 2;
        double far = distance + 4 * RADIUS;
        double a = (far + near) / (far - near);
        double b = -2 * far * near / (far - near);
        double fx = aspect > 1 ? fit / aspect : fit;
        double fy = aspect > 1 ? -fit : -fit * aspect;
        double[][] rows = {right, up, ahead, ahead};
        double[] scale = {fx, fy, a, 1};
        float[] matrix = new float[16];
        for (int row = 0; row < 4; row++) {
            for (int column = 0; column < 3; column++) {
                matrix[column * 4 + row] = (float) (rows[row][column] * scale[row]);
            }
        }
        // The eye stands "distance" behind the origin.
        matrix[14] = (float) (a * distance + b);
        matrix[15] = (float) distance;
        return matrix;
    }
}
