package com.mtm2.jtraxx.render.gpu;

import com.mtm2.jtraxx.render.api.ViewportDefinition;

/**
 * The projection of a {@link ViewportDefinition}, for the shaders and for the labels drawn over the picture.
 * Pictures are drawn top row first, so what OpenGL calls down is up here.
 */
final class ViewCamera {
    static final float NEAR = 4f;

    final boolean perspective;
    final Vec3f eye;
    final float[] matrix;
    /** Clip depth over w is {@code depthA + depthB / w}; 0 and 0 in the map view. */
    final float depthA;
    final float depthB;
    /** The view's middle direction, then what one half of the picture adds to it rightwards and downwards. */
    final Vec3f forward;
    final Vec3f across;
    final Vec3f down;
    private final int width;
    private final int height;

    ViewCamera(ViewportDefinition view) {
        width = Math.max(1, view.width());
        height = Math.max(1, view.height());
        perspective = view.projectionMode() == ViewportDefinition.ProjectionMode.PERSPECTIVE;
        if (!perspective) {
            eye = new Vec3f(view.centerWorldX(), view.centerWorldY(), 65536);
            forward = across = down = new Vec3f(0, 0, 0);
            depthA = 0;
            depthB = 0;
            float sx = 2f / Math.max(1, view.visibleWorldWidth());
            float sy = -2f / Math.max(1, view.visibleWorldHeight());
            matrix = new float[] {
                sx, 0, 0, 0,
                0, sy, 0, 0,
                0, 0, -1 / 65536f, 0,
                -view.centerWorldX() * sx, -view.centerWorldY() * sy, 0, 1
            };
            return;
        }
        eye = new Vec3f(view.cameraWorldX(), view.cameraWorldY(), view.cameraWorldZ());
        double yaw = Math.toRadians(view.yawDegrees());
        double pitch = Math.toRadians(view.pitchDegrees());
        double[] ahead = {Math.sin(yaw) * Math.cos(pitch), Math.cos(yaw) * Math.cos(pitch), Math.sin(pitch)};
        double[] right = {Math.cos(yaw), -Math.sin(yaw), 0};
        double[] up = {-Math.sin(yaw) * Math.sin(pitch), -Math.cos(yaw) * Math.sin(pitch), Math.cos(pitch)};
        double fx = 1 / Math.tan(Math.toRadians(view.fovDegrees() / 2));
        double fy = -fx * width / height;
        forward = vector(ahead, 1);
        across = vector(right, 1 / fx);
        down = vector(up, 1 / fy);
        double far = Math.max(1024, view.farClipWorld()) * 1.5;
        double a = (far + NEAR) / (far - NEAR);
        double b = -2 * far * NEAR / (far - NEAR);
        depthA = (float) a;
        depthB = (float) b;
        matrix = new float[16];
        double[][] rows = {scaled(right, fx), scaled(up, fy), scaled(ahead, a), ahead};
        for (int row = 0; row < 4; row++) {
            double move = 0;
            double[] at = {eye.x(), eye.y(), eye.z()};
            for (int column = 0; column < 3; column++) {
                matrix[column * 4 + row] = (float) rows[row][column];
                move -= rows[row][column] * at[column];
            }
            matrix[12 + row] = (float) (move + (row == 2 ? b : 0));
        }
    }

    private static Vec3f vector(double[] v, double by) {
        return new Vec3f((float) (v[0] * by), (float) (v[1] * by), (float) (v[2] * by));
    }

    private static double[] scaled(double[] v, double by) {
        return new double[] {v[0] * by, v[1] * by, v[2] * by};
    }

    /** Where a point falls in the picture, in viewport pixels, or null when it is behind the eye. */
    float[] project(float x, float y, float z) {
        float w = matrix[3] * x + matrix[7] * y + matrix[11] * z + matrix[15];
        if (w < (perspective ? NEAR : 0.5f)) {
            return null;
        }
        float cx = matrix[0] * x + matrix[4] * y + matrix[8] * z + matrix[12];
        float cy = matrix[1] * x + matrix[5] * y + matrix[9] * z + matrix[13];
        return new float[] {(cx / w * 0.5f + 0.5f) * width, (cy / w * 0.5f + 0.5f) * height};
    }

    /** False when the box is wholly outside one side of the view. */
    boolean sees(float minX, float minY, float minZ, float maxX, float maxY, float maxZ) {
        for (int plane = 0; plane < 5; plane++) {
            boolean inside = false;
            for (int corner = 0; corner < 8 && !inside; corner++) {
                float x = (corner & 1) == 0 ? minX : maxX;
                float y = (corner & 2) == 0 ? minY : maxY;
                float z = (corner & 4) == 0 ? minZ : maxZ;
                float w = matrix[3] * x + matrix[7] * y + matrix[11] * z + matrix[15];
                if (plane == 4) {
                    inside = w > 0;
                } else {
                    int row = plane >> 1;
                    float c = matrix[row] * x + matrix[4 + row] * y + matrix[8 + row] * z + matrix[12 + row];
                    inside = (plane & 1) == 0 ? c >= -w : c <= w;
                }
            }
            if (!inside) {
                return false;
            }
        }
        return true;
    }
}
