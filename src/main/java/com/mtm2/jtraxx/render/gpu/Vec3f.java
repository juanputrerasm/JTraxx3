package com.mtm2.jtraxx.render.gpu;

/** A point in the view's world: x east, y north, z up, 64 units a cell. */
record Vec3f(float x, float y, float z) {
    Vec3f plus(Vec3f o) {
        return new Vec3f(x + o.x, y + o.y, z + o.z);
    }
}
