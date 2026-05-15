package com.mtm2.jtraxx.render.software;

import static com.mtm2.jtraxx.render.software.SoftwareColorMath.modulateColor;

import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.render.api.ViewportColors;
import com.mtm2.jtraxx.render.api.ViewportDefinition;

final class SoftwareTerrainRenderer {
    private static final float ALTITUDE_SCALE = 3.0f;
    private static final int TOPDOWN_BACKGROUND_COLOR = 0xFF5A2A1A;
    private static final int TRAXX_WIRE_FILL = 0xFF000000;
    private static final int TERRAIN_GRID_SUBTLE = 0x6090A0B0;
    private static final int FLAT_WATER_PLANE_GRID = 0xFF00CCFF;
    private static final float ADAPTIVE_TERRAIN_MESH_DIAMETER_THRESHOLD_CELLS = 256.0f;
    private static final int TERRAIN_FRUSTUM_MARGIN = 8;
    private static final float GRID_LINE_DEPTH_EPSILON = 20.0f;

    private final SoftwareTerrainSampler terrainSampler;
    private final SoftwareRasterizer rasterizer;
    private ViewportColors colors = ViewportColors.defaults();
    private ResolvedLighting lighting = ResolvedLighting.defaults();

    SoftwareTerrainRenderer(SoftwareTerrainSampler terrainSampler, SoftwareRasterizer rasterizer) {
        this.terrainSampler = terrainSampler;
        this.rasterizer = rasterizer;
    }

    void setColors(ViewportColors c) {
        this.colors = c;
    }

    void setLighting(com.mtm2.jtraxx.render.api.LightingSettings lighting) {
        this.lighting = new ResolvedLighting(lighting);
    }

    void renderTopDown(
            TrackDocument document,
            ViewportDefinition viewport,
            int[] palette,
            int[] pixels,
            int width,
            int height,
            Projection projection,
            int terrainGridCells,
            int trackWorldExtent) {
        byte[] raw = document.getTerrain().getRawData();
        byte[] clr = document.getTerrain().getClrData();
        byte[] lte = document.getTerrain().getLteData();

        for (int py = 0; py < height; py++) {
            int worldY = projection.pixelToWorldY(py);

            for (int px = 0; px < width; px++) {
                int worldX = projection.pixelToWorldX(px);
                if (!isTrackWorldCoordinate(worldX, worldY, trackWorldExtent)) {
                    pixels[py * width + px] = TOPDOWN_BACKGROUND_COLOR;
                    continue;
                }

                int gx = clamp(worldX / ViewportDefinition.GRID_CELL_SIZE, 0, terrainGridCells - 1);
                int gy = clamp(worldY / ViewportDefinition.GRID_CELL_SIZE, 0, terrainGridCells - 1);
                int localX = worldX & (ViewportDefinition.GRID_CELL_SIZE - 1);
                int localY = worldY & (ViewportDefinition.GRID_CELL_SIZE - 1);

                int terrainIndex = gx + gy * terrainGridCells;
                pixels[py * width + px] = terrainSampler.usesTerrainTextures(viewport)
                        ? terrainSampler.sampleTerrainColor(document, viewport, palette, raw, clr, lte, terrainIndex, localX, localY)
                        : terrainSampler.terrainFillColor(document, viewport, palette, raw, clr, lte, terrainIndex);
            }
        }
    }

    void renderPerspective(
            TrackDocument document,
            ViewportDefinition viewport,
            int[] pixels,
            float[] depthBuffer,
            int width,
            int height,
            PerspectiveCamera camera,
            int[] palette,
            int terrainGridCells,
            int trackWorldExtent) {
        byte[] raw = document.getTerrain().getRawData();
        if (raw == null) {
            return;
        }

        byte[] clr = document.getTerrain().getClrData();
        byte[] lte = document.getTerrain().getLteData();
        int farClip = Math.max(ViewportDefinition.GRID_CELL_SIZE * 8, viewport.farClipWorld());
        int maxCell = terrainGridCells - 1;
        int minGridX = clamp((viewport.cameraWorldX() - farClip) / ViewportDefinition.GRID_CELL_SIZE, 0, Math.max(0, maxCell - 1));
        int maxGridX = clamp((viewport.cameraWorldX() + farClip) / ViewportDefinition.GRID_CELL_SIZE, 1, maxCell);
        int minGridY = clamp((viewport.cameraWorldY() - farClip) / ViewportDefinition.GRID_CELL_SIZE, 0, Math.max(0, maxCell - 1));
        int maxGridY = clamp((viewport.cameraWorldY() + farClip) / ViewportDefinition.GRID_CELL_SIZE, 1, maxCell);
        boolean texturedTerrainQuads =
                terrainSampler.usesTerrainTextures(viewport) && !document.getTextures().isEmpty() && clr != null;
        boolean drawGrid = terrainSampler.showTerrainGrid(viewport);
        boolean needsPerCellTerrainMesh = texturedTerrainQuads || drawGrid;
        int meshStep = effectivePerspectiveTerrainMeshStep(viewport, farClip, needsPerCellTerrainMesh);
        int edgeColor = viewport.terrainDisplayMode() == ViewportDefinition.TerrainDisplayMode.GRID_ONLY
                ? colors.terrainWire()
                : TERRAIN_GRID_SUBTLE;

        float camWorldX = viewport.cameraWorldX();
        float camWorldY = viewport.cameraWorldY();
        double farClipSq = (double) farClip * (double) farClip;

        for (int gy = minGridY; gy <= maxGridY; gy += meshStep) {
            for (int gx = minGridX; gx <= maxGridX; gx += meshStep) {
                if (viewport.terrainGridExtentMode() == ViewportDefinition.TerrainGridExtentMode.CIRCULAR_XY_RADIUS) {
                    float qx = (gx + meshStep * 0.5f) * ViewportDefinition.GRID_CELL_SIZE;
                    float qy = (gy + meshStep * 0.5f) * ViewportDefinition.GRID_CELL_SIZE;
                    float dx = qx - camWorldX;
                    float dy = qy - camWorldY;
                    if ((double) dx * dx + (double) dy * dy > farClipSq) {
                        continue;
                    }
                }
                Vec3 a = terrainPoint(document, raw, gx, gy, terrainGridCells);
                Vec3 b = terrainPoint(document, raw, Math.min(maxCell, gx + meshStep), gy, terrainGridCells);
                Vec3 c = terrainPoint(document, raw, gx, Math.min(maxCell, gy + meshStep), terrainGridCells);
                Vec3 d = terrainPoint(document, raw, Math.min(maxCell, gx + meshStep), Math.min(maxCell, gy + meshStep), terrainGridCells);
                if (!terrainQuadMayBeVisible(camera, a, b, c, d, width, height)) {
                    continue;
                }

                int terrainIndex = clamp(gx, 0, maxCell) + clamp(gy, 0, maxCell) * terrainGridCells;
                int fillColor = viewport.terrainDisplayMode() == ViewportDefinition.TerrainDisplayMode.GRID_ONLY
                        ? TRAXX_WIRE_FILL
                        : terrainSampler.terrainFillColor(document, viewport, palette, raw, clr, lte, terrainIndex);
                if (!terrainSampler.usesTerrainTextures(viewport) || document.getTextures().isEmpty() || clr == null) {
                    fillWorldTriangle(pixels, depthBuffer, width, height, camera, a, b, d, fillColor);
                    fillWorldTriangle(pixels, depthBuffer, width, height, camera, a, d, c, fillColor);
                } else {
                    fillWorldTerrainTriangle(
                            pixels,
                            depthBuffer,
                            width,
                            height,
                            camera,
                            a,
                            b,
                            d,
                            document,
                            viewport,
                            palette,
                            raw,
                            clr,
                            lte,
                            terrainGridCells,
                            trackWorldExtent);
                    fillWorldTerrainTriangle(
                            pixels,
                            depthBuffer,
                            width,
                            height,
                            camera,
                            a,
                            d,
                            c,
                            document,
                            viewport,
                            palette,
                            raw,
                            clr,
                            lte,
                            terrainGridCells,
                            trackWorldExtent);
                }
                if (drawGrid) {
                    drawWorldLineDepthTested(pixels, depthBuffer, width, height, camera, a, b, edgeColor);
                    drawWorldLineDepthTested(pixels, depthBuffer, width, height, camera, b, d, edgeColor);
                    drawWorldLineDepthTested(pixels, depthBuffer, width, height, camera, d, c, edgeColor);
                    drawWorldLineDepthTested(pixels, depthBuffer, width, height, camera, c, a, edgeColor);
                }
            }
        }
    }

    void drawFlatWaterPlaneGridPerspective(
            TrackDocument document,
            ViewportDefinition viewport,
            int[] pixels,
            float[] depthBuffer,
            int width,
            int height,
            PerspectiveCamera camera,
            int terrainGridCells,
            int trackWorldExtent) {
        byte[] raw = document.getTerrain().getRawData();
        if (raw == null) {
            return;
        }
        int waterLevel = document.getWaterLevel();
        if (waterLevel <= 0) {
            return;
        }
        float waterZ = waterLevel * ALTITUDE_SCALE;
        int farClip = Math.max(ViewportDefinition.GRID_CELL_SIZE * 8, viewport.farClipWorld());
        int maxCell = terrainGridCells - 1;
        int minGridX = clamp((viewport.cameraWorldX() - farClip) / ViewportDefinition.GRID_CELL_SIZE, 0, Math.max(0, maxCell - 1));
        int maxGridX = clamp((viewport.cameraWorldX() + farClip) / ViewportDefinition.GRID_CELL_SIZE, 1, maxCell);
        int minGridY = clamp((viewport.cameraWorldY() - farClip) / ViewportDefinition.GRID_CELL_SIZE, 0, Math.max(0, maxCell - 1));
        int maxGridY = clamp((viewport.cameraWorldY() + farClip) / ViewportDefinition.GRID_CELL_SIZE, 1, maxCell);
        for (int gy = minGridY; gy < maxGridY && gy < maxCell; gy++) {
            for (int gx = minGridX; gx < maxGridX && gx < maxCell; gx++) {
                if (!terrainCellSubmerged(document, raw, gx, gy, terrainGridCells, waterZ)) {
                    continue;
                }
                Vec3 a = new Vec3(gx * ViewportDefinition.GRID_CELL_SIZE, gy * ViewportDefinition.GRID_CELL_SIZE, waterZ);
                Vec3 b = new Vec3((gx + 1) * ViewportDefinition.GRID_CELL_SIZE, gy * ViewportDefinition.GRID_CELL_SIZE, waterZ);
                Vec3 c = new Vec3((gx + 1) * ViewportDefinition.GRID_CELL_SIZE, (gy + 1) * ViewportDefinition.GRID_CELL_SIZE, waterZ);
                Vec3 d = new Vec3(gx * ViewportDefinition.GRID_CELL_SIZE, (gy + 1) * ViewportDefinition.GRID_CELL_SIZE, waterZ);
                if (!terrainQuadMayBeVisible(camera, a, b, d, c, width, height)) {
                    continue;
                }
                drawWorldLineDepthTested(pixels, depthBuffer, width, height, camera, a, b, FLAT_WATER_PLANE_GRID);
                drawWorldLineDepthTested(pixels, depthBuffer, width, height, camera, b, c, FLAT_WATER_PLANE_GRID);
                drawWorldLineDepthTested(pixels, depthBuffer, width, height, camera, c, d, FLAT_WATER_PLANE_GRID);
                drawWorldLineDepthTested(pixels, depthBuffer, width, height, camera, d, a, FLAT_WATER_PLANE_GRID);
            }
        }
    }

    private boolean terrainCellSubmerged(
            TrackDocument document,
            byte[] raw,
            int gx,
            int gy,
            int terrainGridCells,
            float waterZ) {
        return terrainPoint(document, raw, gx, gy, terrainGridCells).z() < waterZ
                && terrainPoint(document, raw, gx + 1, gy, terrainGridCells).z() < waterZ
                && terrainPoint(document, raw, gx, gy + 1, terrainGridCells).z() < waterZ
                && terrainPoint(document, raw, gx + 1, gy + 1, terrainGridCells).z() < waterZ;
    }

    private int effectivePerspectiveTerrainMeshStep(
            ViewportDefinition viewport, int farClipWorld, boolean needsPerCellTerrainMesh) {
        int user = Math.max(1, viewport.terrainMeshStep());
        if (needsPerCellTerrainMesh && user <= 1) {
            return 1;
        }
        int farEff = Math.max(ViewportDefinition.GRID_CELL_SIZE * 8, farClipWorld);
        float diameterCells = (2.0f * farEff) / ViewportDefinition.GRID_CELL_SIZE;
        int adaptive = Math.max(1, (int) Math.ceil(diameterCells / ADAPTIVE_TERRAIN_MESH_DIAMETER_THRESHOLD_CELLS));
        float fovFactor = viewport.fovDegrees() / 60.0f;
        fovFactor = Math.min(1.35f, Math.max(0.5f, fovFactor));
        adaptive = Math.max(1, Math.round(adaptive * fovFactor));
        adaptive = Math.min(adaptive, 32);
        if (user <= 1) {
            return adaptive;
        }
        return Math.min(Math.max(user, adaptive), 32);
    }

    private boolean terrainQuadMayBeVisible(
            PerspectiveCamera camera,
            Vec3 a,
            Vec3 b,
            Vec3 c,
            Vec3 d,
            int screenWidth,
            int screenHeight) {
        float minX = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY;
        float minY = Float.POSITIVE_INFINITY;
        float maxY = Float.NEGATIVE_INFINITY;
        int visibleCorners = 0;
        ProjectedVertex pa = camera.project(a);
        if (pa != null) {
            visibleCorners++;
            minX = Math.min(minX, pa.screenX());
            maxX = Math.max(maxX, pa.screenX());
            minY = Math.min(minY, pa.screenY());
            maxY = Math.max(maxY, pa.screenY());
        }
        ProjectedVertex pb = camera.project(b);
        if (pb != null) {
            visibleCorners++;
            minX = Math.min(minX, pb.screenX());
            maxX = Math.max(maxX, pb.screenX());
            minY = Math.min(minY, pb.screenY());
            maxY = Math.max(maxY, pb.screenY());
        }
        ProjectedVertex pc = camera.project(c);
        if (pc != null) {
            visibleCorners++;
            minX = Math.min(minX, pc.screenX());
            maxX = Math.max(maxX, pc.screenX());
            minY = Math.min(minY, pc.screenY());
            maxY = Math.max(maxY, pc.screenY());
        }
        ProjectedVertex pd = camera.project(d);
        if (pd != null) {
            visibleCorners++;
            minX = Math.min(minX, pd.screenX());
            maxX = Math.max(maxX, pd.screenX());
            minY = Math.min(minY, pd.screenY());
            maxY = Math.max(maxY, pd.screenY());
        }
        if (visibleCorners == 0) {
            return false;
        }
        if (visibleCorners < 4) {
            return true;
        }
        int m = TERRAIN_FRUSTUM_MARGIN;
        return !(maxX < -m || minX > screenWidth + m || maxY < -m || minY > screenHeight + m);
    }

    private Vec3 terrainPoint(TrackDocument document, byte[] raw, int gx, int gy, int terrainGridCells) {
        int maxCell = terrainGridCells - 1;
        int x = clamp(gx, 0, maxCell) * ViewportDefinition.GRID_CELL_SIZE;
        int y = clamp(gy, 0, maxCell) * ViewportDefinition.GRID_CELL_SIZE;
        int index = clamp(gx, 0, maxCell) + clamp(gy, 0, maxCell) * terrainGridCells;
        float z = raw != null && document.getTerrain().isRawCellSampleable(index)
                ? ALTITUDE_SCALE * document.getTerrain().sampleLegacyHeightWhole(index)
                : 0.0f;
        return new Vec3(x, y, z);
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

    private void fillWorldTerrainTriangle(
            int[] pixels,
            float[] depthBuffer,
            int width,
            int height,
            PerspectiveCamera camera,
            Vec3 worldA,
            Vec3 worldB,
            Vec3 worldC,
            TrackDocument document,
            ViewportDefinition viewport,
            int[] palette,
            byte[] raw,
            byte[] clr,
            byte[] lte,
            int terrainGridCells,
            int trackWorldExtent) {
        ProjectedVertex a = camera.project(worldA);
        ProjectedVertex b = camera.project(worldB);
        ProjectedVertex c = camera.project(worldC);
        if (a == null || b == null || c == null) {
            return;
        }
        rasterizeTerrainTriangle(
                pixels,
                depthBuffer,
                width,
                height,
                a,
                b,
                c,
                worldA,
                worldB,
                worldC,
                document,
                viewport,
                palette,
                raw,
                clr,
                lte,
                terrainGridCells,
                trackWorldExtent);
    }

    private void rasterizeTerrainTriangle(
            int[] pixels,
            float[] depthBuffer,
            int width,
            int height,
            ProjectedVertex a,
            ProjectedVertex b,
            ProjectedVertex c,
            Vec3 worldA,
            Vec3 worldB,
            Vec3 worldC,
            TrackDocument document,
            ViewportDefinition viewport,
            int[] palette,
            byte[] raw,
            byte[] clr,
            byte[] lte,
            int terrainGridCells,
            int trackWorldExtent) {
        float area = SoftwareRasterizer.edgeFunction(a.screenX(), a.screenY(), b.screenX(), b.screenY(), c.screenX(), c.screenY());
        if (Math.abs(area) < 0.0001f) {
            return;
        }

        int minX = clamp((int) Math.floor(Math.min(a.screenX(), Math.min(b.screenX(), c.screenX()))), 0, width - 1);
        int maxX = clamp((int) Math.ceil(Math.max(a.screenX(), Math.max(b.screenX(), c.screenX()))), 0, width - 1);
        int minY = clamp((int) Math.floor(Math.min(a.screenY(), Math.min(b.screenY(), c.screenY()))), 0, height - 1);
        int maxY = clamp((int) Math.ceil(Math.max(a.screenY(), Math.max(b.screenY(), c.screenY()))), 0, height - 1);
        boolean positive = area > 0.0f;

        Vec3 edge1 = worldB.subtract(worldA);
        Vec3 edge2 = worldC.subtract(worldA);
        Vec3 faceNormal = edge1.cross(edge2).normalize();
        if (!positive) {
            faceNormal = new Vec3(-faceNormal.x(), -faceNormal.y(), -faceNormal.z());
        }
        float faceBrightness = lighting.computeBrightness(faceNormal);

        for (int y = minY; y <= maxY; y++) {
            float py = y + 0.5f;
            for (int x = minX; x <= maxX; x++) {
                float px = x + 0.5f;
                float w0 = SoftwareRasterizer.edgeFunction(b.screenX(), b.screenY(), c.screenX(), c.screenY(), px, py);
                float w1 = SoftwareRasterizer.edgeFunction(c.screenX(), c.screenY(), a.screenX(), a.screenY(), px, py);
                float w2 = SoftwareRasterizer.edgeFunction(a.screenX(), a.screenY(), b.screenX(), b.screenY(), px, py);
                if ((positive && (w0 < 0.0f || w1 < 0.0f || w2 < 0.0f))
                        || (!positive && (w0 > 0.0f || w1 > 0.0f || w2 > 0.0f))) {
                    continue;
                }

                w0 /= area;
                w1 /= area;
                w2 /= area;
                float depth = a.depth() * w0 + b.depth() * w1 + c.depth() * w2;
                int index = y * width + x;
                if (depth >= depthBuffer[index]) {
                    continue;
                }

                int worldX = Math.round(worldA.x() * w0 + worldB.x() * w1 + worldC.x() * w2);
                int worldY = Math.round(worldA.y() * w0 + worldB.y() * w1 + worldC.y() * w2);
                if (!isTrackWorldCoordinate(worldX, worldY, trackWorldExtent)) {
                    continue;
                }

                int gx = clamp(worldX / ViewportDefinition.GRID_CELL_SIZE, 0, terrainGridCells - 1);
                int gy = clamp(worldY / ViewportDefinition.GRID_CELL_SIZE, 0, terrainGridCells - 1);
                int localX = worldX & (ViewportDefinition.GRID_CELL_SIZE - 1);
                int localY = worldY & (ViewportDefinition.GRID_CELL_SIZE - 1);
                int terrainIndex = gx + gy * terrainGridCells;
                int color = terrainSampler.sampleTerrainColor(document, viewport, palette, raw, clr, lte, terrainIndex, localX, localY);
                pixels[index] = modulateColor(color, faceBrightness);
                depthBuffer[index] = depth;
            }
        }
    }

    private void drawWorldLineDepthTested(
            int[] pixels,
            float[] depthBuffer,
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
        CameraSpacePoint ca = camera.toCameraSpace(clipped.worldA());
        CameraSpacePoint cb = camera.toCameraSpace(clipped.worldB());
        float z0 = ca.cameraZ();
        float z1 = cb.cameraZ();
        if (z0 <= 0.0f || z1 <= 0.0f) {
            return;
        }
        ProjectedVertex pa = camera.project(clipped.worldA());
        ProjectedVertex pb = camera.project(clipped.worldB());
        if (pa == null || pb == null) {
            return;
        }
        drawLineDepthTested(
                pixels,
                depthBuffer,
                width,
                height,
                Math.round(pa.screenX()),
                Math.round(pa.screenY()),
                Math.round(pb.screenX()),
                Math.round(pb.screenY()),
                z0,
                z1,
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

    private boolean isTrackWorldCoordinate(int worldX, int worldY, int trackWorldExtent) {
        return worldX >= 0
                && worldX < trackWorldExtent
                && worldY >= 0
                && worldY < trackWorldExtent;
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
