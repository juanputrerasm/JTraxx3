package com.mtm2.jtraxx.render.gpu;

import static org.lwjgl.opengl.GL20.GL_COMPILE_STATUS;
import static org.lwjgl.opengl.GL20.GL_FRAGMENT_SHADER;
import static org.lwjgl.opengl.GL20.GL_LINK_STATUS;
import static org.lwjgl.opengl.GL20.GL_VERTEX_SHADER;
import static org.lwjgl.opengl.GL20.glAttachShader;
import static org.lwjgl.opengl.GL20.glCompileShader;
import static org.lwjgl.opengl.GL20.glCreateProgram;
import static org.lwjgl.opengl.GL20.glCreateShader;
import static org.lwjgl.opengl.GL20.glDeleteProgram;
import static org.lwjgl.opengl.GL20.glDeleteShader;
import static org.lwjgl.opengl.GL20.glGetProgramInfoLog;
import static org.lwjgl.opengl.GL20.glGetProgrami;
import static org.lwjgl.opengl.GL20.glGetShaderInfoLog;
import static org.lwjgl.opengl.GL20.glGetShaderi;
import static org.lwjgl.opengl.GL20.glGetUniformLocation;
import static org.lwjgl.opengl.GL20.glLinkProgram;
import static org.lwjgl.opengl.GL20.glShaderSource;
import static org.lwjgl.opengl.GL20.glUniform1i;
import static org.lwjgl.opengl.GL20.glUniform3f;
import static org.lwjgl.opengl.GL20.glUniformMatrix4fv;
import static org.lwjgl.opengl.GL20.glUseProgram;

/**
 * A compiled and linked GLSL program with small typed uniform setters.
 *
 * <p>The GPU backend targets OpenGL 3.3 core profile (see {@link GlContext}),
 * which has no fixed-function pipeline, so every draw needs a shader. This wraps
 * the compile/link boilerplate and surfaces compiler/linker logs as
 * {@link GpuRenderException}s so shader bugs fail fast at startup. All calls must
 * run on the GL thread.
 */
public final class ShaderProgram implements AutoCloseable {

    private final int programId;
    private boolean closed;

    private ShaderProgram(int programId) {
        this.programId = programId;
    }

    /** Compiles and links a vertex + fragment program from GLSL source. */
    public static ShaderProgram create(String vertexSource, String fragmentSource) {
        int vertex = compile(GL_VERTEX_SHADER, vertexSource, "vertex");
        int fragment = compile(GL_FRAGMENT_SHADER, fragmentSource, "fragment");
        int program = glCreateProgram();
        glAttachShader(program, vertex);
        glAttachShader(program, fragment);
        glLinkProgram(program);
        if (glGetProgrami(program, GL_LINK_STATUS) == 0) {
            String log = glGetProgramInfoLog(program);
            glDeleteProgram(program);
            glDeleteShader(vertex);
            glDeleteShader(fragment);
            throw new GpuRenderException("Shader link failed: " + log);
        }
        // The shaders are linked into the program; the standalone objects are no
        // longer needed and can be flagged for deletion immediately.
        glDeleteShader(vertex);
        glDeleteShader(fragment);
        return new ShaderProgram(program);
    }

    public void use() {
        glUseProgram(programId);
    }

    public int uniformLocation(String name) {
        return glGetUniformLocation(programId, name);
    }

    public void setInt(String name, int value) {
        glUniform1i(uniformLocation(name), value);
    }

    public void setVec3(String name, float x, float y, float z) {
        glUniform3f(uniformLocation(name), x, y, z);
    }

    public void setMatrix4(String name, float[] columns) {
        glUniformMatrix4fv(uniformLocation(name), false, columns);
    }

    public void setFloat(String name, float value) {
        org.lwjgl.opengl.GL20.glUniform1f(uniformLocation(name), value);
    }

    public void setBoolean(String name, boolean value) {
        glUniform1i(uniformLocation(name), value ? 1 : 0);
    }

    public void setVec2(String name, float x, float y) {
        org.lwjgl.opengl.GL20.glUniform2f(uniformLocation(name), x, y);
    }

    public void setIvec2(String name, int x, int y) {
        org.lwjgl.opengl.GL20.glUniform2i(uniformLocation(name), x, y);
    }

    public void setVec4(String name, float x, float y, float z, float w) {
        org.lwjgl.opengl.GL20.glUniform4f(uniformLocation(name), x, y, z, w);
    }

    @Override
    public void close() {
        if (!closed) {
            glDeleteProgram(programId);
            closed = true;
        }
    }

    private static int compile(int type, String source, String label) {
        int shader = glCreateShader(type);
        glShaderSource(shader, source);
        glCompileShader(shader);
        if (glGetShaderi(shader, GL_COMPILE_STATUS) == 0) {
            String log = glGetShaderInfoLog(shader);
            glDeleteShader(shader);
            throw new GpuRenderException("Shader compile failed (" + label + "): " + log);
        }
        return shader;
    }
}
