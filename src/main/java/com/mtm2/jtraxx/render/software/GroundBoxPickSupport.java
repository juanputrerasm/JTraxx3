package com.mtm2.jtraxx.render.software;

import com.mtm2.jtraxx.domain.track.TrackGroundBox;
import com.mtm2.jtraxx.render.api.ViewportDefinition;

/**
 * Screen-space hit testing for ground boxes, matching {@link SoftwareGroundBoxRenderer} world prisms and
 * {@link PerspectiveCamera} projection (same package as those types).
 */
public final class GroundBoxPickSupport {
    /** Returned when no corner projects (fully behind camera / clipped). */
    public static final int UNPICKABLE = Integer.MAX_VALUE;

    private static final float ALTITUDE_SCALE = 3.0f;

    /** Face quad vertex indices into the 8-corner prism (matches SoftwareGroundBoxRenderer winding). */
    private static final int[][] FACE_VERTS = {
        {4, 5, 1, 0}, // 0: Front  (Y-)
        {6, 7, 3, 2}, // 1: Back   (Y+)
        {5, 6, 2, 1}, // 2: Right  (X+)
        {7, 4, 0, 3}, // 3: Left   (X-)
        {4, 5, 6, 7}, // 4: Top
        {0, 1, 2, 3}  // 5: Bottom
    };

    private static final Vec3[] FACE_NORMALS = {
        new Vec3( 0, -1,  0),
        new Vec3( 0,  1,  0),
        new Vec3( 1,  0,  0),
        new Vec3(-1,  0,  0),
        new Vec3( 0,  0,  1),
        new Vec3( 0,  0, -1)
    };

    private GroundBoxPickSupport() {
    }

    /**
     * Squared distance from {@code (frameX, frameY)} to the ground box footprint in screen space
     * (0 when inside the projected axis-aligned bounds of all projected corners).
     */
    public static int screenPickDistanceSquared(
            ViewportDefinition viewport, TrackGroundBox groundBox, int frameX, int frameY) {
        if (viewport.projectionMode() == ViewportDefinition.ProjectionMode.TOP_DOWN) {
            return topDownPickDistanceSquared(viewport, groundBox, frameX, frameY);
        }
        return perspectivePickDistanceSquared(viewport, groundBox, frameX, frameY);
    }

    private static int topDownPickDistanceSquared(
            ViewportDefinition viewport, TrackGroundBox groundBox, int frameX, int frameY) {
        Projection proj = Projection.fromViewport(viewport, viewport.width(), viewport.height());
        int minWx = groundBox.getX() * ViewportDefinition.GRID_CELL_SIZE;
        int minWy = groundBox.getY() * ViewportDefinition.GRID_CELL_SIZE;
        int maxWx = minWx + groundBox.getWidth() * ViewportDefinition.GRID_CELL_SIZE;
        int maxWy = minWy + groundBox.getHeight() * ViewportDefinition.GRID_CELL_SIZE;
        int c00x = proj.worldToPixelX(minWx);
        int c00y = proj.worldToPixelY(minWy);
        int c10x = proj.worldToPixelX(maxWx);
        int c10y = proj.worldToPixelY(minWy);
        int c11x = proj.worldToPixelX(maxWx);
        int c11y = proj.worldToPixelY(maxWy);
        int c01x = proj.worldToPixelX(minWx);
        int c01y = proj.worldToPixelY(maxWy);
        float minPx = Math.min(Math.min(c00x, c10x), Math.min(c11x, c01x));
        float maxPx = Math.max(Math.max(c00x, c10x), Math.max(c11x, c01x));
        float minPy = Math.min(Math.min(c00y, c10y), Math.min(c11y, c01y));
        float maxPy = Math.max(Math.max(c00y, c10y), Math.max(c11y, c01y));
        double distSq = pointToAxisAlignedRectDistanceSq(frameX, frameY, minPx, minPy, maxPx, maxPy);
        return distSqToInt(distSq);
    }

    private static int perspectivePickDistanceSquared(
            ViewportDefinition viewport, TrackGroundBox groundBox, int frameX, int frameY) {
        PerspectiveCamera camera = PerspectiveCamera.fromViewport(viewport, viewport.width(), viewport.height());
        Vec3[] corners = groundBoxWorldCorners(groundBox);
        float minPx = Float.POSITIVE_INFINITY;
        float maxPx = Float.NEGATIVE_INFINITY;
        float minPy = Float.POSITIVE_INFINITY;
        float maxPy = Float.NEGATIVE_INFINITY;
        int visible = 0;
        for (Vec3 corner : corners) {
            ProjectedVertex p = camera.project(corner);
            if (p == null) {
                continue;
            }
            visible++;
            float sx = p.screenX();
            float sy = p.screenY();
            minPx = Math.min(minPx, sx);
            maxPx = Math.max(maxPx, sx);
            minPy = Math.min(minPy, sy);
            maxPy = Math.max(maxPy, sy);
        }
        if (visible == 0) {
            return UNPICKABLE;
        }
        double distSq = pointToAxisAlignedRectDistanceSq(frameX, frameY, minPx, minPy, maxPx, maxPy);
        return distSqToInt(distSq);
    }

    private static Vec3[] groundBoxWorldCorners(TrackGroundBox groundBox) {
        float minX = groundBox.getX() * ViewportDefinition.GRID_CELL_SIZE;
        float minY = groundBox.getY() * ViewportDefinition.GRID_CELL_SIZE;
        float maxX = minX + groundBox.getWidth() * ViewportDefinition.GRID_CELL_SIZE;
        float maxY = minY + groundBox.getHeight() * ViewportDefinition.GRID_CELL_SIZE;
        float lower = groundBox.getLower() * ALTITUDE_SCALE;
        float upper = groundBox.getUpper() * ALTITUDE_SCALE;
        return new Vec3[] {
            new Vec3(minX, minY, lower),
            new Vec3(maxX, minY, lower),
            new Vec3(maxX, maxY, lower),
            new Vec3(minX, maxY, lower),
            new Vec3(minX, minY, upper),
            new Vec3(maxX, minY, upper),
            new Vec3(maxX, maxY, upper),
            new Vec3(minX, maxY, upper)
        };
    }

    private static double pointToAxisAlignedRectDistanceSq(
            double px, double py, float minX, float minY, float maxX, float maxY) {
        float rMinX = Math.min(minX, maxX);
        float rMaxX = Math.max(minX, maxX);
        float rMinY = Math.min(minY, maxY);
        float rMaxY = Math.max(minY, maxY);
        double dx = 0.0;
        if (px < rMinX) {
            dx = rMinX - px;
        } else if (px > rMaxX) {
            dx = px - rMaxX;
        }
        double dy = 0.0;
        if (py < rMinY) {
            dy = rMinY - py;
        } else if (py > rMaxY) {
            dy = py - rMaxY;
        }
        return dx * dx + dy * dy;
    }

    private static int distSqToInt(double distSq) {
        if (distSq <= 0.0) {
            return 0;
        }
        if (distSq >= Integer.MAX_VALUE) {
            return Integer.MAX_VALUE - 1;
        }
        return (int) Math.ceil(distSq);
    }

    /**
     * Returns the index (0–5) of the face under {@code (frameX, frameY)}, or -1 if none.
     * Face indices match {@link SoftwareGroundBoxRenderer}: 0=Front(Y-), 1=Back(Y+),
     * 2=Right(X+), 3=Left(X-), 4=Top, 5=Bottom.
     */
    public static int screenPickFace(
            ViewportDefinition viewport, TrackGroundBox groundBox, int frameX, int frameY) {
        if (viewport.projectionMode() == ViewportDefinition.ProjectionMode.TOP_DOWN) {
            return topDownPickFace(viewport, groundBox, frameX, frameY);
        }
        return perspectivePickFace(viewport, groundBox, frameX, frameY);
    }

    private static int topDownPickFace(
            ViewportDefinition viewport, TrackGroundBox groundBox, int frameX, int frameY) {
        Projection proj = Projection.fromViewport(viewport, viewport.width(), viewport.height());
        int minWx = groundBox.getX() * ViewportDefinition.GRID_CELL_SIZE;
        int minWy = groundBox.getY() * ViewportDefinition.GRID_CELL_SIZE;
        int maxWx = minWx + groundBox.getWidth() * ViewportDefinition.GRID_CELL_SIZE;
        int maxWy = minWy + groundBox.getHeight() * ViewportDefinition.GRID_CELL_SIZE;
        int pMinX = Math.min(proj.worldToPixelX(minWx), proj.worldToPixelX(maxWx));
        int pMaxX = Math.max(proj.worldToPixelX(minWx), proj.worldToPixelX(maxWx));
        int pMinY = Math.min(proj.worldToPixelY(minWy), proj.worldToPixelY(maxWy));
        int pMaxY = Math.max(proj.worldToPixelY(minWy), proj.worldToPixelY(maxWy));
        return (frameX >= pMinX && frameX <= pMaxX && frameY >= pMinY && frameY <= pMaxY) ? 4 : -1;
    }

    private static int perspectivePickFace(
            ViewportDefinition viewport, TrackGroundBox groundBox, int frameX, int frameY) {
        PerspectiveCamera camera = PerspectiveCamera.fromViewport(viewport, viewport.width(), viewport.height());
        Vec3[] corners = groundBoxWorldCorners(groundBox);
        float[] sx = new float[8];
        float[] sy = new float[8];
        float[] sd = new float[8];
        boolean[] prj = new boolean[8];
        for (int i = 0; i < 8; i++) {
            ProjectedVertex p = camera.project(corners[i]);
            if (p != null) {
                sx[i] = p.screenX();
                sy[i] = p.screenY();
                sd[i] = p.depth();
                prj[i] = true;
            }
        }
        int bestFace = -1;
        float bestDepth = Float.MAX_VALUE;
        for (int f = 0; f < 6; f++) {
            int[] verts = FACE_VERTS[f];
            if (camera.position().subtract(corners[verts[0]]).dot(FACE_NORMALS[f]) <= 0.0f) {
                continue;
            }
            boolean allOk = true;
            for (int vi : verts) {
                if (!prj[vi]) {
                    allOk = false;
                    break;
                }
            }
            if (!allOk) {
                continue;
            }
            boolean hit = pointInTriangle2D(frameX, frameY,
                            sx[verts[0]], sy[verts[0]], sx[verts[1]], sy[verts[1]], sx[verts[2]], sy[verts[2]])
                       || pointInTriangle2D(frameX, frameY,
                            sx[verts[0]], sy[verts[0]], sx[verts[2]], sy[verts[2]], sx[verts[3]], sy[verts[3]]);
            if (hit && sd[verts[0]] < bestDepth) {
                bestDepth = sd[verts[0]];
                bestFace = f;
            }
        }
        return bestFace;
    }

    private static boolean pointInTriangle2D(
            float px, float py,
            float ax, float ay, float bx, float by, float cx, float cy) {
        float d1 = (bx - ax) * (py - ay) - (by - ay) * (px - ax);
        float d2 = (cx - bx) * (py - by) - (cy - by) * (px - bx);
        float d3 = (ax - cx) * (py - cy) - (ay - cy) * (px - cx);
        boolean hasNeg = d1 < 0 || d2 < 0 || d3 < 0;
        boolean hasPos = d1 > 0 || d2 > 0 || d3 > 0;
        return !(hasNeg && hasPos);
    }
}
