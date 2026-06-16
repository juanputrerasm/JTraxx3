package com.mtm2.jtraxx.render.software;

import static com.mtm2.jtraxx.render.software.SoftwareColorMath.blend;
import static com.mtm2.jtraxx.render.software.SoftwareColorMath.modulateColor;

import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackGroundBox;
import com.mtm2.jtraxx.domain.track.TrackTexture;
import com.mtm2.jtraxx.render.api.ViewportDefinition;
import java.util.List;

final class SoftwareGroundBoxRenderer {
    private static final float ALTITUDE_SCALE = 3.0f;
    private static final int BUILDING_FILL = 0xFF54506A;
    private static final int BUILDING_WIREFRAME = 0xFFB8A2FF;
    private static final int VIEW_CULL_MARGIN = 48;
    private static final float GRID_LINE_DEPTH_EPSILON = 20.0f;
    private static final int[][] GROUND_BOX_SIDE_TRIANGLES = {
        {4, 5, 0}, {6, 7, 2}, {5, 6, 1}, {7, 4, 3},
        {5, 1, 0}, {7, 3, 2}, {6, 2, 1}, {4, 0, 3}
    };

    private final SoftwareTerrainSampler terrainSampler;
    private final SoftwareRasterizer rasterizer;
    private ResolvedLighting lighting = ResolvedLighting.defaults();

    SoftwareGroundBoxRenderer(SoftwareTerrainSampler terrainSampler, SoftwareRasterizer rasterizer) {
        this.terrainSampler = terrainSampler;
        this.rasterizer = rasterizer;
    }

    void setLighting(com.mtm2.jtraxx.render.api.LightingSettings lighting) {
        this.lighting = new ResolvedLighting(lighting);
    }

    void drawTopDown(
            List<TrackGroundBox> groundBoxes,
            ViewportDefinition viewport,
            int[] pixels,
            int width,
            int height,
            Projection projection) {
        for (TrackGroundBox groundBox : groundBoxes) {
            int minX = projection.worldToPixelX(groundBox.getX() * ViewportDefinition.GRID_CELL_SIZE);
            int maxX = projection.worldToPixelX((groundBox.getX() + groundBox.getWidth()) * ViewportDefinition.GRID_CELL_SIZE);
            int minY = projection.worldToPixelY((groundBox.getY() + groundBox.getHeight()) * ViewportDefinition.GRID_CELL_SIZE);
            int maxY = projection.worldToPixelY(groundBox.getY() * ViewportDefinition.GRID_CELL_SIZE);
            int x = Math.min(minX, maxX);
            int y = Math.min(minY, maxY);
            int rw = Math.abs(maxX - minX);
            int rh = Math.abs(maxY - minY);
            if (viewport.showGroundBoxGrid()) {
                rasterizer.drawRect(pixels, width, height, x, y, rw, rh, BUILDING_WIREFRAME);
            } else {
                fillRectBlend(pixels, width, height, x, y, rw, rh, BUILDING_FILL, 0.22f);
            }
        }
    }

    void drawPerspective(
            List<TrackGroundBox> groundBoxes,
            ViewportDefinition viewport,
            int[] pixels,
            float[] depthBuffer,
            int width,
            int height,
            PerspectiveCamera camera) {
        if (!viewport.showGroundBoxGrid()) {
            return;
        }
        for (TrackGroundBox groundBox : groundBoxes) {
            Vec3[] vertices = buildGroundBoxVertices(groundBox);
            if (!worldBoundsIntersectScreen(camera, vertices, width, height)) {
                continue;
            }
            drawPrismWireframe(
                    vertices,
                    pixels,
                    depthBuffer,
                    viewport.terrainOccludesObjectAndGroundBoxGrids(),
                    width,
                    height,
                    camera,
                    BUILDING_WIREFRAME);
        }
    }

    void fillPerspective(
            TrackDocument document,
            int[] pixels,
            float[] depthBuffer,
            int width,
            int height,
            PerspectiveCamera camera,
            int[] palette,
            int terrainGridCells) {
        for (TrackGroundBox groundBox : document.getGroundBoxes()) {
            Vec3[] vertices = buildGroundBoxVertices(groundBox);
            if (!worldBoundsIntersectScreen(camera, vertices, width, height)) {
                continue;
            }
            fillGroundBox(document, groundBox, vertices, pixels, depthBuffer, width, height, camera, palette, terrainGridCells);
        }
    }

    private void fillRectBlend(int[] pixels, int width, int height, int x, int y, int rw, int rh, int fillArgb, float alpha) {
        int x1 = clamp(x, 0, width - 1);
        int y1 = clamp(y, 0, height - 1);
        int x2 = clamp(x + rw, 0, width - 1);
        int y2 = clamp(y + rh, 0, height - 1);
        for (int py = y1; py <= y2; py++) {
            for (int px = x1; px <= x2; px++) {
                int i = py * width + px;
                pixels[i] = blend(pixels[i], fillArgb, alpha);
            }
        }
    }

    private void fillGroundBox(
            TrackDocument document,
            TrackGroundBox groundBox,
            Vec3[] corners,
            int[] pixels,
            float[] depthBuffer,
            int width,
            int height,
            PerspectiveCamera camera,
            int[] palette,
            int terrainGridCells) {
        int[] faceTexture = groundBox.getFaceTexture();

        for (int side = 0; side < 4; side++) {
            boolean visible = isGroundBoxSideVisible(document, groundBox, side, terrainGridCells);
            fillGroundBoxFace(
                    document,
                    corners,
                    faceTexture != null && faceTexture.length > side ? faceTexture[side] : -1,
                    new int[] {3, 2, 0},
                    GROUND_BOX_SIDE_TRIANGLES[side],
                    0.78f,
                    visible,
                    pixels,
                    depthBuffer,
                    width,
                    height,
                    camera,
                    palette);
            fillGroundBoxFace(
                    document,
                    corners,
                    faceTexture != null && faceTexture.length > side ? faceTexture[side] : -1,
                    new int[] {2, 1, 0},
                    GROUND_BOX_SIDE_TRIANGLES[side + 4],
                    0.78f,
                    visible,
                    pixels,
                    depthBuffer,
                    width,
                    height,
                    camera,
                    palette);
        }

        fillGroundBoxFace(
                document,
                corners,
                faceTexture != null && faceTexture.length > 4 ? faceTexture[4] : -1,
                new int[] {1, 0, 2},
                new int[] {5, 4, 6},
                1.00f,
                true,
                pixels,
                depthBuffer,
                width,
                height,
                camera,
                palette);
        fillGroundBoxFace(
                document,
                corners,
                faceTexture != null && faceTexture.length > 4 ? faceTexture[4] : -1,
                new int[] {0, 3, 2},
                new int[] {4, 7, 6},
                1.00f,
                true,
                pixels,
                depthBuffer,
                width,
                height,
                camera,
                palette);

        boolean bottomVisible = isGroundBoxBottomVisible(document, groundBox, terrainGridCells);
        fillGroundBoxFace(
                document,
                corners,
                faceTexture != null && faceTexture.length > 5 ? faceTexture[5] : -1,
                new int[] {1, 2, 0},
                new int[] {1, 2, 0},
                0.55f,
                bottomVisible,
                pixels,
                depthBuffer,
                width,
                height,
                camera,
                palette);
        fillGroundBoxFace(
                document,
                corners,
                faceTexture != null && faceTexture.length > 5 ? faceTexture[5] : -1,
                new int[] {2, 3, 0},
                new int[] {2, 3, 0},
                0.55f,
                bottomVisible,
                pixels,
                depthBuffer,
                width,
                height,
                camera,
                palette);
    }

    private void fillGroundBoxFace(
            TrackDocument document,
            Vec3[] corners,
            int encodedTexture,
            int[] baseTextureIndices,
            int[] vertexIndices,
            float surfaceBrightness,
            boolean visible,
            int[] pixels,
            float[] depthBuffer,
            int width,
            int height,
            PerspectiveCamera camera,
            int[] palette) {
        if (!visible) {
            return;
        }

        Vec3 a = corners[vertexIndices[0]];
        Vec3 b = corners[vertexIndices[1]];
        Vec3 c = corners[vertexIndices[2]];
        float brightness = Math.max(0.15f, Math.min(1.25f, faceBrightness(a, b, c) * surfaceBrightness));
        TrackTexture texture = terrainSampler.lookupTerrainTexture(document, encodedTexture);
        if (texture != null && texture.getData() != null) {
            TextureCoordinate[] uv = terrainSampler.alignedTriangleTextureCoordinates(baseTextureIndices, encodedTexture, texture);
            fillWorldTexturedTriangle(
                    pixels,
                    depthBuffer,
                    width,
                    height,
                    camera,
                    a,
                    b,
                    c,
                    uv[0],
                    uv[1],
                    uv[2],
                    texture,
                    palette,
                    brightness,
                    false);
        } else {
            fillWorldTriangle(
                    pixels,
                    depthBuffer,
                    width,
                    height,
                    camera,
                    a,
                    b,
                    c,
                    modulateColor(shadeFace(BUILDING_FILL, a, b, c), surfaceBrightness));
        }
    }

    private boolean isGroundBoxSideVisible(TrackDocument document, TrackGroundBox groundBox, int side, int terrainGridCells) {
        byte[] ra0 = document.getRa0();
        byte[] ra1 = document.getRa1();
        if (ra0 == null || ra1 == null || groundBox.getWidth() != 1 || groundBox.getHeight() != 1) {
            return true;
        }

        return switch (side) {
            case 0 -> !groundBoxCovers(ra0, ra1, groundBox.getX(), groundBox.getY() - 1, groundBox, terrainGridCells);
            case 1 -> !groundBoxCovers(ra0, ra1, groundBox.getX(), groundBox.getY() + 1, groundBox, terrainGridCells);
            case 2 -> !groundBoxCovers(ra0, ra1, groundBox.getX() + 1, groundBox.getY(), groundBox, terrainGridCells);
            case 3 -> !groundBoxCovers(ra0, ra1, groundBox.getX() - 1, groundBox.getY(), groundBox, terrainGridCells);
            default -> true;
        };
    }

    private boolean isGroundBoxBottomVisible(TrackDocument document, TrackGroundBox groundBox, int terrainGridCells) {
        byte[] ra0 = document.getRa0();
        if (ra0 == null || groundBox.getWidth() != 1 || groundBox.getHeight() != 1) {
            return true;
        }
        if (groundBox.getX() < 0 || groundBox.getX() >= terrainGridCells || groundBox.getY() < 0 || groundBox.getY() >= terrainGridCells) {
            return true;
        }
        int index = groundBox.getX() + groundBox.getY() * terrainGridCells;
        if (index < 0 || index >= ra0.length) {
            return true;
        }
        return Byte.toUnsignedInt(ra0[index]) > 0;
    }

    private boolean groundBoxCovers(byte[] ra0, byte[] ra1, int x, int y, TrackGroundBox groundBox, int terrainGridCells) {
        if (x < 0 || x >= terrainGridCells || y < 0 || y >= terrainGridCells) {
            return false;
        }
        int index = x + y * terrainGridCells;
        if (ra0 == null || ra1 == null || index < 0 || index >= ra0.length || index >= ra1.length) {
            return false;
        }
        return Byte.toUnsignedInt(ra0[index]) <= groundBox.getLower()
                && Byte.toUnsignedInt(ra1[index]) >= groundBox.getUpper();
    }

    private Vec3[] buildGroundBoxVertices(TrackGroundBox groundBox) {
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

    private void drawPrismWireframe(
            Vec3[] corners,
            int[] pixels,
            float[] depthBuffer,
            boolean terrainOcclusionEnabled,
            int width,
            int height,
            PerspectiveCamera camera,
            int color) {
        int[][] edges = {
            {0, 1}, {1, 2}, {2, 3}, {3, 0},
            {4, 5}, {5, 6}, {6, 7}, {7, 4},
            {0, 4}, {1, 5}, {2, 6}, {3, 7}
        };
        for (int[] edge : edges) {
            drawWorldLine(
                    pixels, depthBuffer, terrainOcclusionEnabled, width, height, camera, corners[edge[0]], corners[edge[1]], color);
        }
    }

    private boolean worldBoundsIntersectScreen(
            PerspectiveCamera camera,
            Vec3[] worldPoints,
            int screenWidth,
            int screenHeight) {
        float minX = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY;
        float minY = Float.POSITIVE_INFINITY;
        float maxY = Float.NEGATIVE_INFINITY;
        int visibleCount = 0;
        for (Vec3 world : worldPoints) {
            ProjectedVertex projected = camera.project(world);
            if (projected == null) {
                continue;
            }
            visibleCount++;
            float sx = projected.screenX();
            float sy = projected.screenY();
            minX = Math.min(minX, sx);
            maxX = Math.max(maxX, sx);
            minY = Math.min(minY, sy);
            maxY = Math.max(maxY, sy);
        }
        if (visibleCount == 0) {
            return false;
        }
        if (visibleCount < worldPoints.length) {
            return true;
        }
        int m = VIEW_CULL_MARGIN;
        return !(maxX < -m || minX > screenWidth + m || maxY < -m || minY > screenHeight + m);
    }

    private void drawWorldLine(
            int[] pixels,
            float[] depthBuffer,
            boolean terrainOcclusionEnabled,
            int width,
            int height,
            PerspectiveCamera camera,
            Vec3 worldA,
            Vec3 worldB,
            int color) {
        ClippedLine clipped = clipWorldLine(camera, worldA, worldB);
        if (clipped == null) {
            return;
        }
        CameraSpacePoint cameraA = camera.toCameraSpace(clipped.worldA());
        CameraSpacePoint cameraB = camera.toCameraSpace(clipped.worldB());
        ProjectedVertex a = camera.project(clipped.worldA());
        ProjectedVertex b = camera.project(clipped.worldB());
        if (a == null || b == null) {
            return;
        }
        if (terrainOcclusionEnabled && depthBuffer != null) {
            drawLineDepthTested(
                    pixels,
                    depthBuffer,
                    width,
                    height,
                    Math.round(a.screenX()),
                    Math.round(a.screenY()),
                    Math.round(b.screenX()),
                    Math.round(b.screenY()),
                    cameraA.cameraZ(),
                    cameraB.cameraZ(),
                    color);
            return;
        }
        rasterizer.drawLine(
                pixels,
                width,
                height,
                Math.round(a.screenX()),
                Math.round(a.screenY()),
                Math.round(b.screenX()),
                Math.round(b.screenY()),
                color);
    }

    private void drawLineDepthTested(
            int[] pixels,
            float[] depthBuffer,
            int width,
            int height,
            int x0,
            int y0,
            int x1,
            int y1,
            float z0,
            float z1,
            int color) {
        float invZ0 = 1.0f / z0;
        float invZ1 = 1.0f / z1;
        int adx = Math.abs(x1 - x0);
        int ady = Math.abs(y1 - y0);
        int denom = Math.max(1, Math.max(adx, ady));
        int sx = x0 < x1 ? 1 : -1;
        int sy = y0 < y1 ? 1 : -1;
        int dx = adx;
        int dy = -ady;
        int error = dx + dy;
        int step = 0;

        while (true) {
            float t = step / (float) denom;
            float invZ = invZ0 + t * (invZ1 - invZ0);
            float zLine = 1.0f / invZ;
            plotGridLinePixel(pixels, depthBuffer, width, height, x0, y0, zLine, color);
            if (x0 == x1 && y0 == y1) {
                break;
            }
            int e2 = 2 * error;
            if (e2 >= dy) {
                error += dy;
                x0 += sx;
            }
            if (e2 <= dx) {
                error += dx;
                y0 += sy;
            }
            step++;
        }
    }

    private void plotGridLinePixel(
            int[] pixels,
            float[] depthBuffer,
            int width,
            int height,
            int x,
            int y,
            float zLine,
            int color) {
        if (x < 0 || x >= width || y < 0 || y >= height) {
            return;
        }
        int idx = y * width + x;
        float bufZ = depthBuffer[idx];
        if (bufZ == Float.POSITIVE_INFINITY) {
            return;
        }
        if (zLine > bufZ + GRID_LINE_DEPTH_EPSILON) {
            return;
        }
        rasterizer.setPixel(pixels, width, height, x, y, color);
    }

    private ClippedLine clipWorldLine(PerspectiveCamera camera, Vec3 worldA, Vec3 worldB) {
        CameraSpacePoint a = camera.toCameraSpace(worldA);
        CameraSpacePoint b = camera.toCameraSpace(worldB);
        float minZ = PerspectiveCamera.NEAR_CLIP;
        float maxZ = camera.farClipWorld();

        if ((a.cameraZ() < minZ && b.cameraZ() < minZ) || (a.cameraZ() > maxZ && b.cameraZ() > maxZ)) {
            return null;
        }

        Vec3 clippedA = worldA;
        Vec3 clippedB = worldB;
        CameraSpacePoint clippedCameraA = a;
        CameraSpacePoint clippedCameraB = b;

        if (clippedCameraA.cameraZ() < minZ) {
            float t = (minZ - clippedCameraA.cameraZ()) / (clippedCameraB.cameraZ() - clippedCameraA.cameraZ());
            clippedA = lerp(worldA, worldB, t);
            clippedCameraA = camera.toCameraSpace(clippedA);
        } else if (clippedCameraB.cameraZ() < minZ) {
            float t = (minZ - clippedCameraA.cameraZ()) / (clippedCameraB.cameraZ() - clippedCameraA.cameraZ());
            clippedB = lerp(worldA, worldB, t);
            clippedCameraB = camera.toCameraSpace(clippedB);
        }

        if (clippedCameraA.cameraZ() > maxZ) {
            float t = (maxZ - clippedCameraA.cameraZ()) / (clippedCameraB.cameraZ() - clippedCameraA.cameraZ());
            clippedA = lerp(clippedA, clippedB, t);
        } else if (clippedCameraB.cameraZ() > maxZ) {
            float t = (maxZ - clippedCameraA.cameraZ()) / (clippedCameraB.cameraZ() - clippedCameraA.cameraZ());
            clippedB = lerp(clippedA, clippedB, t);
        }
        return new ClippedLine(clippedA, clippedB);
    }

    private Vec3 lerp(Vec3 a, Vec3 b, float t) {
        return new Vec3(
                a.x() + (b.x() - a.x()) * t,
                a.y() + (b.y() - a.y()) * t,
                a.z() + (b.z() - a.z()) * t);
    }

    private void fillWorldTriangle(
            int[] pixels,
            float[] depthBuffer,
            int width,
            int height,
            PerspectiveCamera camera,
            Vec3 worldA,
            Vec3 worldB,
            Vec3 worldC,
            int color) {
        ProjectedVertex a = camera.project(worldA);
        ProjectedVertex b = camera.project(worldB);
        ProjectedVertex c = camera.project(worldC);
        if (a == null || b == null || c == null) {
            return;
        }
        rasterizer.rasterizeTriangle(pixels, depthBuffer, width, height, a, b, c, color);
    }

    private void fillWorldTexturedTriangle(
            int[] pixels,
            float[] depthBuffer,
            int width,
            int height,
            PerspectiveCamera camera,
            Vec3 worldA,
            Vec3 worldB,
            Vec3 worldC,
            TextureCoordinate uvA,
            TextureCoordinate uvB,
            TextureCoordinate uvC,
            TrackTexture texture,
            int[] palette,
            float brightness,
            boolean repeating) {
        ProjectedVertex a = camera.project(worldA);
        ProjectedVertex b = camera.project(worldB);
        ProjectedVertex c = camera.project(worldC);
        if (a == null || b == null || c == null) {
            return;
        }
        rasterizer.rasterizeTexturedTriangle(
                pixels,
                depthBuffer,
                width,
                height,
                a,
                b,
                c,
                uvA,
                uvB,
                uvC,
                texture,
                palette,
                brightness,
                repeating,
                false);
    }

    private int shadeFace(int baseColor, Vec3 a, Vec3 b, Vec3 c) {
        return modulateColor(baseColor, faceBrightness(a, b, c));
    }

    private float faceBrightness(Vec3 a, Vec3 b, Vec3 c) {
        Vec3 normal = b.subtract(a).cross(c.subtract(a)).normalize();
        return lighting.computeBrightness(normal);
    }

    private int clamp(int value, int min, int max) {
        if (value < min) {
            return min;
        }
        if (value > max) {
            return max;
        }
        return value;
    }
}
