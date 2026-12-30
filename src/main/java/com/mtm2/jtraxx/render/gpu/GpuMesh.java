package com.mtm2.jtraxx.render.gpu;

import static org.lwjgl.opengl.GL33C.*;

/**
 * Triangles and lines in GPU memory, drawn once per instance. An instance is a 4 x 4 matrix and a colour whose
 * alpha says how far it replaces the vertex colour.
 */
final class GpuMesh implements AutoCloseable {
    static final int INSTANCE_FLOATS = 20;

    private final int triangleVao = glGenVertexArrays();
    private final int triangleBuffer = glGenBuffers();
    private final int lineVao = glGenVertexArrays();
    private final int lineBuffer = glGenBuffers();
    private int triangleVertices;
    private int lineVertices;

    GpuMesh() {
        glBindVertexArray(triangleVao);
        glBindBuffer(GL_ARRAY_BUFFER, triangleBuffer);
        attributes(MeshBuilder.TRIANGLE_FLOATS, 3, 2, 1, 3);
        glBindVertexArray(lineVao);
        glBindBuffer(GL_ARRAY_BUFFER, lineBuffer);
        attributes(MeshBuilder.LINE_FLOATS, 3, 3, 3);
        glBindVertexArray(0);
    }

    private static void attributes(int stride, int... sizes) {
        int offset = 0;
        for (int i = 0; i < sizes.length; i++) {
            glEnableVertexAttribArray(i);
            glVertexAttribPointer(i, sizes[i], GL_FLOAT, false, stride * 4, offset * 4L);
            offset += sizes[i];
        }
    }

    void upload(MeshBuilder mesh) {
        triangleVertices = mesh.triangles.size() / MeshBuilder.TRIANGLE_FLOATS;
        lineVertices = mesh.lines.size() / MeshBuilder.LINE_FLOATS;
        glBindBuffer(GL_ARRAY_BUFFER, triangleBuffer);
        glBufferData(GL_ARRAY_BUFFER, mesh.triangles.toArray(), GL_DYNAMIC_DRAW);
        glBindBuffer(GL_ARRAY_BUFFER, lineBuffer);
        glBufferData(GL_ARRAY_BUFFER, mesh.lines.toArray(), GL_DYNAMIC_DRAW);
    }

    void drawTriangles(int instanceBuffer, int firstInstance, int instances) {
        draw(triangleVao, triangleVertices, instanceBuffer, firstInstance, instances);
    }

    void drawLines(int instanceBuffer, int firstInstance, int instances) {
        draw(lineVao, lineVertices, instanceBuffer, firstInstance, instances);
    }

    private static void draw(int vao, int vertices, int instanceBuffer, int firstInstance, int instances) {
        if (vertices == 0 || instances == 0) {
            return;
        }
        glBindVertexArray(vao);
        glBindBuffer(GL_ARRAY_BUFFER, instanceBuffer);
        // OpenGL 3.3 has no base instance, so the attributes point at the first one.
        for (int i = 0; i < 5; i++) {
            glEnableVertexAttribArray(4 + i);
            glVertexAttribPointer(4 + i, 4, GL_FLOAT, false, INSTANCE_FLOATS * 4, (firstInstance * INSTANCE_FLOATS + i * 4) * 4L);
            glVertexAttribDivisor(4 + i, 1);
        }
        glDrawArraysInstanced(GL_TRIANGLES, 0, vertices, instances);
    }

    @Override
    public void close() {
        glDeleteVertexArrays(triangleVao);
        glDeleteVertexArrays(lineVao);
        glDeleteBuffers(triangleBuffer);
        glDeleteBuffers(lineBuffer);
    }
}
