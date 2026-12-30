package com.mtm2.jtraxx.render.gpu;

/**
 * Collects triangles and lines for {@link GpuMesh}.
 *
 * <p>A triangle vertex is position, texture coordinate, texture layer ({@link TextureStore#NONE} for plain colour)
 * and colour, which multiplies the texture. A line is six vertices that carry both of its ends; the shader
 * spreads them into a quad.
 */
final class MeshBuilder {
    static final int TRIANGLE_FLOATS = 9;
    static final int LINE_FLOATS = 9;

    final FloatList triangles = new FloatList();
    final FloatList lines = new FloatList();

    void vertex(Vec3f p, float u, float v, int layer, int rgb, float brightness) {
        triangles.add(p.x(), p.y(), p.z()).add(u).add(v).add(layer);
        color(triangles, rgb, brightness);
    }

    void triangle(Vec3f a, Vec3f b, Vec3f c, int rgb) {
        vertex(a, 0, 0, TextureStore.NONE, rgb, 1);
        vertex(b, 0, 0, TextureStore.NONE, rgb, 1);
        vertex(c, 0, 0, TextureStore.NONE, rgb, 1);
    }

    void line(Vec3f a, Vec3f b, int rgb) {
        for (int i = 0; i < 6; i++) {
            lines.add(a.x(), a.y(), a.z()).add(b.x(), b.y(), b.z());
            color(lines, rgb, 1);
        }
    }

    private static void color(FloatList out, int rgb, float brightness) {
        out.add(((rgb >> 16) & 0xFF) / 255f * brightness)
                .add(((rgb >> 8) & 0xFF) / 255f * brightness)
                .add((rgb & 0xFF) / 255f * brightness);
    }
}
