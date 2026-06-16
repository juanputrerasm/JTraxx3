package com.mtm2.jtraxx.render.software;

import static com.mtm2.jtraxx.render.software.SoftwareColorMath.modulateColor;

import com.mtm2.jtraxx.domain.track.TrackBox;
import com.mtm2.jtraxx.domain.track.TrackBoxObjectType;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackDocument.TrackOrigin;
import com.mtm2.jtraxx.domain.track.TrackGroundBox;
import com.mtm2.jtraxx.domain.track.TrackModel;
import com.mtm2.jtraxx.domain.track.TrackModelPolygon;
import com.mtm2.jtraxx.domain.track.TrackModelVertex;
import com.mtm2.jtraxx.domain.track.TrackTexture;
import com.mtm2.jtraxx.render.api.ViewportDefinition;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

final class SoftwareModelRenderer {
    private static final float ALTITUDE_SCALE = 3.0f;
    private static final float HELLBENDER_PLACEMENT_Y_SCALE = 2.0f;
    // TV/F3 and HB meshes both use MRGL_MAGNIFY format; MRGL_MAGNIFY-expanded vertices need a much larger divisor.
    // TODO: Verify exact scale against in-game TV/F3 renders; currently 2× reduced from initial 4096 baseline.
    private static final float FLIGHT_MODEL_VERTEX_GEOMETRY_DIVISOR = 4096.0f;
    private static final float TV_F3_MODEL_VERTEX_GEOMETRY_DIVISOR = 10922.667f;
    private static final float LEGACY_MODEL_VERTEX_GEOMETRY_DIVISOR = 64.0f;
    private static final int MODEL_FILL = 0xFF444444;
    private static final int MODEL_WIREFRAME = 0xFFF5E287;
    private static final int MODEL_WIREFRAME_SELECTED = 0xFFFFFF5A;
    private static final int DEFAULT_BOX_TOP = 0xFF8D42FF;
    private static final int DEFAULT_BOX_SIDE = 0xFF6A20C8;
    private static final int DEFAULT_BOX_BOTTOM = 0xFF3F0A80;
    private static final int DEFAULT_BOX_GRID = 0xFF9A4DFF;
    private static final int DEFAULT_BOX_GRID_SELECTED = 0xFFFFFF66;
    private static final int RAMP_BOTTOM = 0xFF908A00;
    private static final int RAMP_TOP = 0xFFE8E000;
    private static final int RAMP_SIDE = 0xFFBFB200;
    private static final int RAMP_WIREFRAME = 0xFFF0E040;
    private static final int RAMP_WIREFRAME_SELECTED = 0xFFFFFF66;
    /** Ramp triangles (vertex indices into {@link #buildBoxPrism}); matches {@code TraxxView.cpp} {@code ramppoly}. */
    private static final int[][] RAMP_TRIS = {
        {0, 2, 1},
        {2, 0, 3},
        {0, 5, 3},
        {3, 5, 6},
        {2, 3, 6},
        {1, 5, 0},
        {5, 1, 6},
        {6, 1, 2},
    };
    private static final int[][] RAMP_EDGES = {
        {0, 1},
        {0, 2},
        {0, 3},
        {0, 5},
        {1, 2},
        {1, 5},
        {1, 6},
        {2, 3},
        {2, 6},
        {3, 5},
        {3, 6},
        {5, 6},
    };
    private static final int MISSING_BIN_FILL = 0xFFAA00CC;
    private static final int MISSING_BIN_WIREFRAME = 0xFFFF88FF;
    private static final int VIEW_CULL_MARGIN = 48;
    private static final float GRID_LINE_DEPTH_EPSILON = 20.0f;
    private static final int[][] PRISM_FACES = {
        {0, 1, 2, 3},
        {4, 5, 6, 7},
        {0, 1, 5, 4},
        {1, 2, 6, 5},
        {2, 3, 7, 6},
        {3, 0, 4, 7}
    };

    private final SoftwareRasterizer rasterizer;
    private ResolvedLighting lighting = ResolvedLighting.defaults();

    SoftwareModelRenderer(SoftwareRasterizer rasterizer) {
        this.rasterizer = rasterizer;
    }

    void setLighting(com.mtm2.jtraxx.render.api.LightingSettings lighting) {
        this.lighting = new ResolvedLighting(lighting);
    }

    void fillBackdropPerspective(
            TrackDocument document,
            int[] pixels,
            int width,
            int height,
            PerspectiveCamera camera,
            Map<String, Integer> modelTextureColors,
            Map<String, TrackTexture> modelTexturesByName,
            int[] palette) {
        TrackModel backdrop = document.getBackdrop();
        if (backdrop == null || !backdrop.isGeometryDecoded() || backdrop.getPolygons().isEmpty()) {
            return;
        }

        float modelGeometryDivisor = modelVertexGeometryDivisor(document);
        Vec3[] transformed = new Vec3[backdrop.getVertices().size()];
        for (int i = 0; i < backdrop.getVertices().size(); i++) {
            transformed[i] = transformBackdropVertex(camera, backdrop, backdrop.getVertices().get(i), modelGeometryDivisor);
        }
        float[] backdropDepth = new float[width * height];
        Arrays.fill(backdropDepth, Float.POSITIVE_INFINITY);

        for (TrackModelPolygon polygon : backdrop.getPolygons()) {
            fillModelPolygon(
                    document.getTrackOrigin(),
                    polygon,
                    transformed,
                    modelTextureColors,
                    modelTexturesByName,
                    pixels,
                    backdropDepth,
                    width,
                    height,
                    camera,
                    palette,
                    true);
        }
    }

    void fillBoxesPerspective(
            TrackDocument document,
            ViewportDefinition viewport,
            int[] pixels,
            float[] depthBuffer,
            int width,
            int height,
            PerspectiveCamera camera,
            Map<String, Integer> modelTextureColors,
            Map<String, TrackTexture> modelTexturesByName,
            int[] palette) {
        float modelGeometryDivisor = modelVertexGeometryDivisor(document);
        Map<String, TrackModel> modelsByName = indexModels(document.getModels());
        for (int i = 0; i < document.getBoxes().size(); i++) {
            TrackBox box = document.getBoxes().get(i);
            if (shouldHideHellbenderUndergroundBox(document, viewport, box)) {
                continue;
            }
            if (box.getType() == TrackBoxObjectType.TYPE_NO_COLLIDE_FACING && !viewport.showBillboards()) {
                continue;
            }
            if (!worldBoundsIntersectScreen(camera, buildBoxPrism(box), width, height)) {
                continue;
            }

            TrackModel model = findModelForBox(modelsByName, box);
            boolean missingBin = model != null && model.isMissingPodAsset();
            if (model != null && model.isGeometryDecoded() && !model.getPolygons().isEmpty()) {
                fillModelBox(
                        document,
                        model,
                        box,
                        pixels,
                        depthBuffer,
                        width,
                        height,
                        camera,
                        modelTextureColors,
                        modelTexturesByName,
                        palette,
                        modelGeometryDivisor);
            } else {
                if (!viewport.showColliderBoxes() && isDefaultBox(model, box) && !missingBin) {
                    continue;
                }
                if (!viewport.showModelGrid() && !missingBin) {
                    continue;
                }
                if (missingBin) {
                    fillPrism(buildBoxPrism(box), MISSING_BIN_FILL, pixels, depthBuffer, width, height, camera);
                } else if (box.getType() == TrackBoxObjectType.TYPE_RAMP && isDefaultBox(model, box)) {
                    fillRamp(buildBoxPrism(box), pixels, depthBuffer, width, height, camera);
                } else if (isDefaultBox(model, box)) {
                    fillDefaultBox(buildBoxPrism(box), pixels, depthBuffer, width, height, camera);
                } else {
                    fillPrism(buildBoxPrism(box), MODEL_FILL, pixels, depthBuffer, width, height, camera);
                }
            }
        }
    }

    void drawBoxesPerspective(
            TrackDocument document,
            ViewportDefinition viewport,
            int[] pixels,
            float[] depthBuffer,
            int width,
            int height,
            PerspectiveCamera camera) {
        float modelGeometryDivisor = modelVertexGeometryDivisor(document);
        Map<String, TrackModel> modelsByName = indexModels(document.getModels());
        for (int i = 0; i < document.getBoxes().size(); i++) {
            TrackBox box = document.getBoxes().get(i);
            if (shouldHideHellbenderUndergroundBox(document, viewport, box)) {
                continue;
            }
            if (box.getType() == TrackBoxObjectType.TYPE_NO_COLLIDE_FACING && !viewport.showBillboards()) {
                continue;
            }
            if (!worldBoundsIntersectScreen(camera, buildBoxPrism(box), width, height)) {
                continue;
            }

            TrackModel model = findModelForBox(modelsByName, box);
            boolean selected = i == viewport.selectedBoxIndex();
            boolean missingBin = model != null && model.isMissingPodAsset();
            if (!viewport.showColliderBoxes() && isDefaultBox(model, box) && !selected && !missingBin) {
                continue;
            }
            if (!viewport.showModelGrid() && !selected && !missingBin) {
                continue;
            }
            int wireColor = selected ? MODEL_WIREFRAME_SELECTED : MODEL_WIREFRAME;
            if (model != null && model.isGeometryDecoded() && !model.getPolygons().isEmpty()) {
                drawModelBoxWireframe(
                        document,
                        model,
                        box,
                        pixels,
                        depthBuffer,
                        viewport.terrainOccludesObjectAndGroundBoxGrids(),
                        width,
                        height,
                        camera,
                        wireColor,
                        modelGeometryDivisor);
            } else {
                boolean ramp = box.getType() == TrackBoxObjectType.TYPE_RAMP && isDefaultBox(model, box);
                int defaultColor = missingBin
                        ? MISSING_BIN_WIREFRAME
                        : (ramp
                                ? (selected ? RAMP_WIREFRAME_SELECTED : RAMP_WIREFRAME)
                                : (isDefaultBox(model, box)
                                        ? (selected ? DEFAULT_BOX_GRID_SELECTED : DEFAULT_BOX_GRID)
                                        : wireColor));
                Vec3[] hull = buildBoxPrism(box);
                if (ramp) {
                    drawRampWireframe(
                            hull, pixels, depthBuffer, viewport.terrainOccludesObjectAndGroundBoxGrids(), width, height, camera, defaultColor);
                } else {
                    drawPrismWireframe(
                            hull, pixels, depthBuffer, viewport.terrainOccludesObjectAndGroundBoxGrids(), width, height, camera, defaultColor);
                }
                if (selected && isDefaultBox(model, box) && viewport.showSelectionText()) {
                    drawWorldText(
                            pixels,
                            width,
                            height,
                            camera,
                            new Vec3(box.getPosition()[0], box.getPosition()[1], box.getPosition()[2] * ALTITUDE_SCALE),
                            ramp ? "RAMP" : "BOX",
                            ramp ? RAMP_WIREFRAME : DEFAULT_BOX_GRID);
                }
            }
        }
    }

    private void fillModelBox(
            TrackDocument document,
            TrackModel model,
            TrackBox box,
            int[] pixels,
            float[] depthBuffer,
            int width,
            int height,
            PerspectiveCamera camera,
            Map<String, Integer> modelTextureColors,
            Map<String, TrackTexture> modelTexturesByName,
            int[] palette,
            float modelGeometryDivisor) {
        TrackOrigin trackOrigin = document.getTrackOrigin();
        if (!hasModelGeometry(model)) {
            Vec3[] hull = buildBoxPrism(box);
            if (worldBoundsIntersectScreen(camera, hull, width, height)) {
                fillPrism(hull, MODEL_FILL, pixels, depthBuffer, width, height, camera);
            }
            return;
        }

        if (!worldBoundsIntersectScreen(camera, buildBoxPrism(box), width, height)) {
            return;
        }

        Vec3[] transformed = new Vec3[model.getVertices().size()];
        ModelAnchor anchor = modelAnchor(model, modelGeometryDivisor);
        for (int i = 0; i < model.getVertices().size(); i++) {
            transformed[i] = transformModelVertex(
                    document, model, box, model.getVertices().get(i), anchor, modelGeometryDivisor, camera);
        }

        for (TrackModelPolygon polygon : model.getPolygons()) {
            fillModelPolygon(
                    trackOrigin,
                    polygon,
                    transformed,
                    modelTextureColors,
                    modelTexturesByName,
                    pixels,
                    depthBuffer,
                    width,
                    height,
                    camera,
                    palette,
                    false);
        }
    }

    private void fillModelPolygon(
            TrackOrigin trackOrigin,
            TrackModelPolygon polygon,
            Vec3[] transformed,
            Map<String, Integer> modelTextureColors,
            Map<String, TrackTexture> modelTexturesByName,
            int[] pixels,
            float[] depthBuffer,
            int width,
            int height,
            PerspectiveCamera camera,
            int[] palette,
            boolean unlit) {
        int[] indices = polygon.vertexIndices();
        if (indices.length < 3) {
            return;
        }
        Vec3[] world = new Vec3[indices.length];
        boolean valid = true;
        for (int i = 0; i < indices.length; i++) {
            int index = indices[i];
            if (index < 0 || index >= transformed.length) {
                valid = false;
                break;
            }
            world[i] = transformed[index];
        }
        if (!valid) {
            return;
        }

        int baseColor = polygon.isSolidColorFace()
                ? (0xFF000000 | (polygon.solidColorRgb() & 0x00FFFFFF))
                : MODEL_FILL;
        TrackTexture texture = null;
        if (!polygon.isSolidColorFace() && polygon.textureName() != null && !polygon.textureName().isBlank()) {
            baseColor = modelTextureColors.getOrDefault(normalizeName(polygon.textureName()), MODEL_FILL);
            texture = modelTexturesByName.get(normalizeName(polygon.textureName()));
        }
        int shaded = unlit ? baseColor : shadeFace(baseColor, world[0], world[1], world[2]);
        TextureCoordinate[] uv = polygonTextureCoordinates(polygon, texture, trackOrigin);
        float brightness = unlit ? 1.0f : faceBrightness(world[0], world[1], world[2]);
        boolean transparentTexture = polygon.usesTextureTransparency();
        for (int i = 1; i < world.length - 1; i++) {
            if (texture != null && texture.getData() != null && uv != null && uv.length == world.length) {
                fillWorldTexturedTriangle(
                        pixels,
                        depthBuffer,
                        width,
                        height,
                        camera,
                        world[0],
                        world[i],
                        world[i + 1],
                        uv[0],
                        uv[i],
                        uv[i + 1],
                        texture,
                        palette,
                        brightness,
                        false,
                        transparentTexture);
            } else {
                fillWorldTriangle(pixels, depthBuffer, width, height, camera, world[0], world[i], world[i + 1], shaded);
            }
        }
    }

    private void drawModelBoxWireframe(
            TrackDocument document,
            TrackModel model,
            TrackBox box,
            int[] pixels,
            float[] depthBuffer,
            boolean terrainOcclusionEnabled,
            int width,
            int height,
            PerspectiveCamera camera,
            int color,
            float modelGeometryDivisor) {
        if (!hasModelGeometry(model)) {
            drawPrismWireframe(buildBoxPrism(box), pixels, depthBuffer, terrainOcclusionEnabled, width, height, camera, color);
            return;
        }

        Vec3[] transformed = new Vec3[model.getVertices().size()];
        ModelAnchor anchor = modelAnchor(model, modelGeometryDivisor);
        for (int i = 0; i < model.getVertices().size(); i++) {
            TrackModelVertex vertex = model.getVertices().get(i);
            transformed[i] = transformModelVertex(document, model, box, vertex, anchor, modelGeometryDivisor, camera);
        }

        for (TrackModelPolygon polygon : model.getPolygons()) {
            int[] indices = polygon.vertexIndices();
            if (indices.length < 2) {
                continue;
            }
            for (int i = 0; i < indices.length; i++) {
                int a = indices[i];
                int b = indices[(i + 1) % indices.length];
                if (a >= 0 && a < transformed.length && b >= 0 && b < transformed.length) {
                    drawWorldLine(
                            pixels,
                            depthBuffer,
                            terrainOcclusionEnabled,
                            width,
                            height,
                            camera,
                            transformed[a],
                            transformed[b],
                            color);
                }
            }
        }
    }

    private Vec3 transformModelVertex(
            TrackDocument document,
            TrackModel model,
            TrackBox box,
            TrackModelVertex vertex,
            ModelAnchor anchor,
            float geometryDivisor,
            PerspectiveCamera camera) {
        TrackOrigin trackOrigin = document.getTrackOrigin();
        float d = geometryDivisor;
        float localX = (vertex.x() / d) - anchor.offsetX();
        float localY = (vertex.y() / d) - anchor.offsetY();
        float localZ = ((vertex.z() / d) * 0.75f) - anchor.offsetZ();

        Vec3 rotated;
        if (box.getType() == TrackBoxObjectType.TYPE_NO_COLLIDE_FACING && camera != null) {
            float billboardPsi = (float) Math.atan2(
                    camera.position().x() - box.getPosition()[0],
                    camera.position().y() - box.getPosition()[1]);
            rotated = rotateZ(new Vec3(localX, localY, localZ), -billboardPsi);
        } else {
            rotated = rotateY(
                    rotateX(
                            rotateZ(new Vec3(localX, localY, localZ), -box.getPsi()),
                            box.getTheta()),
                    -box.getPhi());
        }

        float worldZ;
        if (trackOrigin == TrackOrigin.HELLBENDER) {
            worldZ = hellbenderWorldZ(document, box);
        } else {
            worldZ = (float) ((box.getPosition()[2] + (box.getzFraction() / 256.0f)) * ALTITUDE_SCALE);
            worldZ += (model.getBaseZ() / d) * 0.75f;
        }
        return rotated.add(new Vec3(box.getPosition()[0], box.getPosition()[1], worldZ));
    }

    private static float hellbenderWorldZ(TrackDocument document, TrackBox box) {
        float placementY = (float) (box.getPosition()[2] + (box.getzFraction() / 256.0f));
        float scaledPlacementY = placementY * HELLBENDER_PLACEMENT_Y_SCALE;
        HBGroundBoxHeightMode mode = HBGroundBoxHeightMode.fromSystemProperty();
        if (mode == HBGroundBoxHeightMode.OFF) {
            return scaledPlacementY * ALTITUDE_SCALE;
        }
        TrackGroundBox groundBox = nearestGroundBox(document, box);
        if (groundBox == null) {
            return scaledPlacementY * ALTITUDE_SCALE;
        }
        return switch (mode) {
            case LOWER -> groundBox.getLower() + scaledPlacementY;
            case MID -> groundBox.getMidZ() + scaledPlacementY;
            case OFF -> scaledPlacementY * ALTITUDE_SCALE;
        };
    }

    private static TrackGroundBox nearestGroundBox(TrackDocument document, TrackBox box) {
        TrackGroundBox nearest = null;
        double bestDistSq = Double.POSITIVE_INFINITY;
        float px = box.getPosition()[0];
        float py = box.getPosition()[1];
        for (TrackGroundBox groundBox : document.getGroundBoxes()) {
            double dx = groundBox.getMidX() - px;
            double dy = groundBox.getMidY() - py;
            double distSq = dx * dx + dy * dy;
            if (distSq < bestDistSq) {
                bestDistSq = distSq;
                nearest = groundBox;
            }
        }
        return nearest;
    }

    private static boolean shouldHideHellbenderUndergroundBox(
            TrackDocument document, ViewportDefinition viewport, TrackBox box) {
        return document != null
                && document.getTrackOrigin() == TrackOrigin.HELLBENDER
                && box != null
                && box.isHellbenderUndergroundHidden()
                && !viewport.showHellbenderUndergroundDefObjects();
    }

    private enum HBGroundBoxHeightMode {
        OFF,
        LOWER,
        MID;

        private static final String PROPERTY = "jtraxx.hbHeightReferenceExperiment";

        static HBGroundBoxHeightMode fromSystemProperty() {
            String value = System.getProperty(PROPERTY, "off");
            if (value == null) {
                return OFF;
            }
            return switch (value.trim().toLowerCase(Locale.ROOT)) {
                case "lower", "a", "candidate-a" -> LOWER;
                case "mid", "b", "candidate-b" -> MID;
                default -> OFF;
            };
        }
    }

    private ModelAnchor modelAnchor(TrackModel model, float geometryDivisor) {
        if (model.getVertices().isEmpty()) {
            return new ModelAnchor(0.0f, 0.0f, 0.0f);
        }
        float d = geometryDivisor;
        float minX = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY;
        float minY = Float.POSITIVE_INFINITY;
        float maxY = Float.NEGATIVE_INFINITY;
        float minZ = Float.POSITIVE_INFINITY;
        for (TrackModelVertex vertex : model.getVertices()) {
            float x = vertex.x() / d;
            float y = vertex.y() / d;
            float z = (vertex.z() / d) * 0.75f;
            minX = Math.min(minX, x);
            maxX = Math.max(maxX, x);
            minY = Math.min(minY, y);
            maxY = Math.max(maxY, y);
            minZ = Math.min(minZ, z);
        }
        return new ModelAnchor((minX + maxX) * 0.5f, (minY + maxY) * 0.5f, minZ);
    }

    private Vec3 transformBackdropVertex(
            PerspectiveCamera camera, TrackModel model, TrackModelVertex vertex, float geometryDivisor) {
        float d = geometryDivisor;
        return camera.position().add(new Vec3(
                vertex.x() / d,
                vertex.y() / d,
                vertex.z() / d));
    }

    private static float modelVertexGeometryDivisor(TrackDocument document) {
        TrackOrigin o = document.getTrackOrigin();
        if (o == TrackOrigin.TERMINAL_VELOCITY) {
            return TV_F3_MODEL_VERTEX_GEOMETRY_DIVISOR;
        }
        if (o == TrackOrigin.HELLBENDER) {
            return FLIGHT_MODEL_VERTEX_GEOMETRY_DIVISOR;
        }
        return LEGACY_MODEL_VERTEX_GEOMETRY_DIVISOR;
    }

    private void fillRamp(
            Vec3[] corners,
            int[] pixels,
            float[] depthBuffer,
            int width,
            int height,
            PerspectiveCamera camera) {
        int[] colors = {
            RAMP_BOTTOM,
            RAMP_BOTTOM,
            RAMP_TOP,
            RAMP_TOP,
            RAMP_SIDE,
            RAMP_SIDE,
            RAMP_SIDE,
            RAMP_SIDE,
        };
        for (int i = 0; i < RAMP_TRIS.length; i++) {
            int[] tri = RAMP_TRIS[i];
            Vec3 a = corners[tri[0]];
            Vec3 b = corners[tri[1]];
            Vec3 c = corners[tri[2]];
            int shaded = shadeFace(colors[i], a, b, c);
            fillWorldTriangle(pixels, depthBuffer, width, height, camera, a, b, c, shaded);
        }
    }

    private void drawRampWireframe(
            Vec3[] corners,
            int[] pixels,
            float[] depthBuffer,
            boolean terrainOcclusionEnabled,
            int width,
            int height,
            PerspectiveCamera camera,
            int color) {
        for (int[] edge : RAMP_EDGES) {
            drawWorldLine(
                    pixels, depthBuffer, terrainOcclusionEnabled, width, height, camera, corners[edge[0]], corners[edge[1]], color);
        }
    }

    private void fillPrism(
            Vec3[] corners,
            int baseColor,
            int[] pixels,
            float[] depthBuffer,
            int width,
            int height,
            PerspectiveCamera camera) {
        for (int[] face : PRISM_FACES) {
            Vec3 a = corners[face[0]];
            Vec3 b = corners[face[1]];
            Vec3 c = corners[face[2]];
            Vec3 d = corners[face[3]];
            int shaded = shadeFace(baseColor, a, b, c);
            fillWorldTriangle(pixels, depthBuffer, width, height, camera, a, b, c, shaded);
            fillWorldTriangle(pixels, depthBuffer, width, height, camera, a, c, d, shaded);
        }
    }

    private void fillDefaultBox(
            Vec3[] corners,
            int[] pixels,
            float[] depthBuffer,
            int width,
            int height,
            PerspectiveCamera camera) {
        int[] colors = {
            DEFAULT_BOX_BOTTOM,
            DEFAULT_BOX_TOP,
            DEFAULT_BOX_SIDE,
            DEFAULT_BOX_SIDE,
            DEFAULT_BOX_SIDE,
            DEFAULT_BOX_SIDE
        };
        for (int i = 0; i < PRISM_FACES.length; i++) {
            int[] face = PRISM_FACES[i];
            Vec3 a = corners[face[0]];
            Vec3 b = corners[face[1]];
            Vec3 c = corners[face[2]];
            Vec3 d = corners[face[3]];
            fillWorldTriangle(pixels, depthBuffer, width, height, camera, a, b, c, colors[i]);
            fillWorldTriangle(pixels, depthBuffer, width, height, camera, a, c, d, colors[i]);
        }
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

    private Vec3[] buildBoxPrism(TrackBox box) {
        float width = box.getWidth();
        float length = box.getLength();
        float height = box.getHeight();
        float worldZ = (float) ((box.getPosition()[2] + (box.getzFraction() / 256.0f)) * ALTITUDE_SCALE);

        Vec3[] localCorners = {
            new Vec3(-width, -length, -height),
            new Vec3(-width, length, -height),
            new Vec3(width, length, -height),
            new Vec3(width, -length, -height),
            new Vec3(-width, -length, height),
            new Vec3(-width, length, height),
            new Vec3(width, length, height),
            new Vec3(width, -length, height)
        };

        Vec3[] worldCorners = new Vec3[localCorners.length];
        for (int i = 0; i < localCorners.length; i++) {
            Vec3 rotated = rotateY(
                    rotateX(
                            rotateZ(localCorners[i], box.getPsi()),
                            box.getTheta()),
                    -box.getPhi());
            worldCorners[i] = rotated.add(new Vec3(box.getPosition()[0], box.getPosition()[1], worldZ));
        }
        return worldCorners;
    }

    private boolean isDefaultBox(TrackModel model, TrackBox box) {
        return model == null || !hasModelGeometry(model) || box.getModelName() == null || box.getModelName().isBlank();
    }

    private Map<String, TrackModel> indexModels(List<TrackModel> models) {
        Map<String, TrackModel> result = new HashMap<>();
        for (TrackModel model : models) {
            if (model.getName() != null && !model.getName().isBlank()) {
                String key = normalizeName(model.getName());
                TrackModel existing = result.get(key);
                if (existing == null) {
                    result.put(key, model);
                } else if (!hasModelGeometry(existing) && hasModelGeometry(model)) {
                    result.put(key, model);
                }
            }
        }
        return result;
    }

    private TrackModel findModelForBox(Map<String, TrackModel> modelsByName, TrackBox box) {
        if (box.getModelName() == null || box.getModelName().isBlank()) {
            return null;
        }
        return modelsByName.get(normalizeName(box.getModelName()));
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
            boolean repeating,
            boolean transparentPaletteIndexZero) {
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
                transparentPaletteIndexZero);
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

    private void drawWorldText(
            int[] pixels,
            int width,
            int height,
            PerspectiveCamera camera,
            Vec3 worldPoint,
            String text,
            int color) {
        ProjectedVertex projected = camera.project(worldPoint);
        if (projected == null) {
            return;
        }
        drawCenteredText(pixels, width, height, Math.round(projected.screenX()), Math.round(projected.screenY()), text, color);
    }

    private void drawCenteredText(
            int[] pixels,
            int width,
            int height,
            int centerX,
            int centerY,
            String text,
            int color) {
        if (text == null || text.isBlank()) {
            return;
        }
        String upper = text.toUpperCase(Locale.ROOT);
        int glyphWidth = 5;
        int glyphHeight = 7;
        int spacing = 1;
        int totalWidth = upper.length() * glyphWidth + Math.max(0, upper.length() - 1) * spacing;
        int cursorX = centerX - totalWidth / 2;
        int cursorY = centerY - glyphHeight / 2;
        for (int i = 0; i < upper.length(); i++) {
            drawGlyph(pixels, width, height, cursorX, cursorY, upper.charAt(i), color);
            cursorX += glyphWidth + spacing;
        }
    }

    private void drawGlyph(int[] pixels, int width, int height, int x, int y, char glyph, int color) {
        String[] rows = glyphRows(glyph);
        if (rows == null) {
            return;
        }
        for (int row = 0; row < rows.length; row++) {
            String data = rows[row];
            for (int column = 0; column < data.length(); column++) {
                if (data.charAt(column) == '1') {
                    rasterizer.setPixel(pixels, width, height, x + column, y + row, color);
                }
            }
        }
    }

    private String[] glyphRows(char glyph) {
        return switch (glyph) {
            case '0' -> new String[] {"01110", "10001", "10011", "10101", "11001", "10001", "01110"};
            case '1' -> new String[] {"00100", "01100", "00100", "00100", "00100", "00100", "01110"};
            case '2' -> new String[] {"01110", "10001", "00001", "00010", "00100", "01000", "11111"};
            case '3' -> new String[] {"11110", "00001", "00001", "01110", "00001", "00001", "11110"};
            case '4' -> new String[] {"00010", "00110", "01010", "10010", "11111", "00010", "00010"};
            case '5' -> new String[] {"11111", "10000", "10000", "11110", "00001", "00001", "11110"};
            case '6' -> new String[] {"01110", "10000", "10000", "11110", "10001", "10001", "01110"};
            case '7' -> new String[] {"11111", "00001", "00010", "00100", "01000", "01000", "01000"};
            case '8' -> new String[] {"01110", "10001", "10001", "01110", "10001", "10001", "01110"};
            case '9' -> new String[] {"01110", "10001", "10001", "01111", "00001", "00001", "01110"};
            case 'B' -> new String[] {"11110", "10001", "10001", "11110", "10001", "10001", "11110"};
            case 'O' -> new String[] {"01110", "10001", "10001", "10001", "10001", "10001", "01110"};
            case 'X' -> new String[] {"10001", "01010", "00100", "00100", "00100", "01010", "10001"};
            default -> null;
        };
    }

    private int shadeFace(int baseColor, Vec3 a, Vec3 b, Vec3 c) {
        return modulateColor(baseColor, faceBrightness(a, b, c));
    }

    private float faceBrightness(Vec3 a, Vec3 b, Vec3 c) {
        Vec3 normal = b.subtract(a).cross(c.subtract(a)).normalize();
        return lighting.computeBrightness(normal);
    }

    private String normalizeName(String value) {
        String upper = value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
        int slash = Math.max(upper.lastIndexOf('/'), upper.lastIndexOf('\\'));
        return slash >= 0 ? upper.substring(slash + 1) : upper;
    }

    private TextureCoordinate[] polygonTextureCoordinates(
            TrackModelPolygon polygon, TrackTexture texture, TrackOrigin trackOrigin) {
        int[] u = polygon.textureU();
        int[] v = polygon.textureV();
        if (u == null || v == null || u.length != polygon.vertexIndices().length || v.length != polygon.vertexIndices().length) {
            return null;
        }
        TextureCoordinate[] coordinates = new TextureCoordinate[u.length];
        float tw = texture != null ? texture.getWidth() : 256;
        float th = texture != null ? texture.getHeight() : 256;
        float legacyTexelBias = texture != null && texture.getWidth() == 64 ? 0.25f : 1.0f;
        boolean trBinUv = trackOrigin == TrackOrigin.TERMINAL_VELOCITY || trackOrigin == TrackOrigin.HELLBENDER;
        float inv = 1.0f / TrackModelPolygon.BIN_TEXTURE_UV_SCALE;
        for (int i = 0; i < u.length; i++) {
            float uPx;
            float vPx;
            if (trBinUv) {
                uPx = u[i] * inv * tw * legacyTexelBias;
                vPx = v[i] * inv * th * legacyTexelBias;
            } else {
                uPx = (u[i] >>> 16) * legacyTexelBias;
                vPx = (v[i] >>> 16) * legacyTexelBias;
            }
            coordinates[i] = new TextureCoordinate(uPx, vPx);
        }
        return coordinates;
    }

    private Vec3 rotateZ(Vec3 vector, float radians) {
        float cos = (float) Math.cos(radians);
        float sin = (float) Math.sin(radians);
        return new Vec3(
                vector.x() * cos - vector.y() * sin,
                vector.x() * sin + vector.y() * cos,
                vector.z());
    }

    private Vec3 rotateX(Vec3 vector, float radians) {
        float cos = (float) Math.cos(radians);
        float sin = (float) Math.sin(radians);
        return new Vec3(
                vector.x(),
                vector.y() * cos - vector.z() * sin,
                vector.y() * sin + vector.z() * cos);
    }

    private Vec3 rotateY(Vec3 vector, float radians) {
        float cos = (float) Math.cos(radians);
        float sin = (float) Math.sin(radians);
        return new Vec3(
                vector.x() * cos + vector.z() * sin,
                vector.y(),
                -vector.x() * sin + vector.z() * cos);
    }

    private boolean hasModelGeometry(TrackModel model) {
        return model != null && model.getVertices() != null && !model.getVertices().isEmpty();
    }
}
