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
}
