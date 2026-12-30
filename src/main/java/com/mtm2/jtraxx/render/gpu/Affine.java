package com.mtm2.jtraxx.render.gpu;

import com.mtm2.jtraxx.domain.track.TrackBox;

/** Object placement, as column-major 4 x 4 matrices. */
final class Affine {
    /** Traxx draws every object squashed: ZStretch(768) of 1024. */
    static final float OBJECT_Z_STRETCH = 0.75f;
    /** Terminal Velocity and Fury3 models are half as wide for their height. */
    static final float TV_Z_STRETCH = 1.5f;
    static final float[] IDENTITY = {1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1};

    private Affine() {
    }

    static float[] move(float x, float y, float z, float zStretch) {
        return new float[] {1, 0, 0, 0, 0, 1, 0, 0, 0, 0, zStretch, 0, x, y, z, 1};
    }

    /** Traxx's object stack: turn by phi about y, theta about x, psi about z, stretch z, then move. */
    static float[] object(TrackBox box, float psi, float worldZ, float scaleX, float scaleY, float scaleZ, float zStretch) {
        double cy = Math.cos(-box.getPhi());
        double sy = Math.sin(-box.getPhi());
        double cx = Math.cos(-box.getTheta());
        double sx = Math.sin(-box.getTheta());
        double cz = Math.cos(-psi);
        double sz = Math.sin(-psi);
        // Rx * Ry, then Rz in front.
        double[][] xy = {{cy, 0, sy}, {sx * sy, cx, -sx * cy}, {-cx * sy, sx, cx * cy}};
        float[] m = new float[16];
        double[] scale = {scaleX, scaleY, scaleZ};
        for (int c = 0; c < 3; c++) {
            m[c * 4] = (float) ((cz * xy[0][c] - sz * xy[1][c]) * scale[c]);
            m[c * 4 + 1] = (float) ((sz * xy[0][c] + cz * xy[1][c]) * scale[c]);
            m[c * 4 + 2] = (float) (xy[2][c] * scale[c] * zStretch);
        }
        m[12] = box.getPosition()[0];
        m[13] = box.getPosition()[1];
        m[14] = worldZ;
        m[15] = 1;
        return m;
    }

    static Vec3f apply(float[] m, float x, float y, float z) {
        return new Vec3f(
                m[0] * x + m[4] * y + m[8] * z + m[12],
                m[1] * x + m[5] * y + m[9] * z + m[13],
                m[2] * x + m[6] * y + m[10] * z + m[14]);
    }
}
