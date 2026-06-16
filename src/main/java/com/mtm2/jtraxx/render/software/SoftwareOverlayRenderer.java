package com.mtm2.jtraxx.render.software;

import com.mtm2.jtraxx.domain.track.RaceTrackSurface;
import com.mtm2.jtraxx.domain.track.TrackBox;
import com.mtm2.jtraxx.domain.track.TrackBoxObjectType;
import com.mtm2.jtraxx.domain.track.TrackCourse;
import com.mtm2.jtraxx.domain.track.TrackCourseSegment;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackDocument.TrackOrigin;
import com.mtm2.jtraxx.domain.track.TrackTruck;
import com.mtm2.jtraxx.render.api.ViewportColors;
import com.mtm2.jtraxx.render.api.ViewportDefinition;
import java.util.List;
import java.util.Locale;
import java.util.Map;

final class SoftwareOverlayRenderer {
    private static final float ALTITUDE_SCALE = 3.0f;
    private static final int EXTENDED_COURSE_COLOR = 0xFFFF66CC;
    private static final int MODEL_WIREFRAME_SELECTED = 0xFFFFFF5A;
    private static final int TRUCK_FILL = 0xFFFFFFFF;
    private static final int TRUCK_OUTLINE = 0xFFFF3030;
    private static final int TRUCK_TEXT = 0xFF000000;
    private static final int FLIGHT_DEF_LABEL_COLOR = 0xFF00E5FF;

    private final SoftwareRasterizer rasterizer;
    private final SoftwareTextureSampler textureSampler;
    private ViewportColors colors = ViewportColors.defaults();

    SoftwareOverlayRenderer(SoftwareRasterizer rasterizer, SoftwareTextureSampler textureSampler) {
        this.rasterizer = rasterizer;
        this.textureSampler = textureSampler;
    }

    void setColors(ViewportColors c) {
        this.colors = c;
    }

    void renderCoursesTopDown(
            TrackDocument document,
            ViewportDefinition viewport,
            int[] pixels,
            int width,
            int height,
            Projection projection) {
        if (!viewport.showCourses()) {
            return;
        }
        if (shouldDrawCourse(viewport, 0)) {
            drawCourseTopDown(document.getPrimaryCourse(), pixels, width, height, projection, colors.course());
        }
        for (int i = 0; i < document.getExtendedCourses().size(); i++) {
            int courseNumber = i + 1;
            if (shouldDrawCourse(viewport, courseNumber)) {
                drawCourseTopDown(document.getExtendedCourses().get(i), pixels, width, height, projection, EXTENDED_COURSE_COLOR);
            }
        }
    }

    void renderCoursesPerspective(
            TrackDocument document,
            ViewportDefinition viewport,
            int[] pixels,
            int width,
            int height,
            PerspectiveCamera camera) {
        if (!viewport.showCourses()) {
            return;
        }
        if (shouldDrawCourse(viewport, 0)) {
            drawCoursePerspective(document.getPrimaryCourse(), pixels, width, height, camera, colors.course());
        }
        for (int i = 0; i < document.getExtendedCourses().size(); i++) {
            int courseNumber = i + 1;
            if (shouldDrawCourse(viewport, courseNumber)) {
                drawCoursePerspective(document.getExtendedCourses().get(i), pixels, width, height, camera, EXTENDED_COURSE_COLOR);
            }
        }
    }

    void drawBoxesTopDown(
            TrackDocument document,
            ViewportDefinition viewport,
            List<TrackBox> boxes,
            int[] pixels,
            int width,
            int height,
            Projection projection,
            int selectedBoxIndex) {
        for (int i = 0; i < boxes.size(); i++) {
            TrackBox box = boxes.get(i);
            if (shouldHideHellbenderUndergroundBox(document, viewport, box)) {
                continue;
            }
            if (box.getType() == TrackBoxObjectType.TYPE_NO_COLLIDE_FACING && !viewport.showBillboards()) {
                continue;
            }
            int[] position = box.getPosition();
            int color = i == selectedBoxIndex
                    ? MODEL_WIREFRAME_SELECTED
                    : (box.getType() == TrackBoxObjectType.TYPE_RAMP ? 0xFFFFFF00 : colors.objOutline());
            int px = projection.worldToPixelX(position[0]);
            int py = projection.worldToPixelY(position[1]);
            drawDisc(pixels, width, height, px, py, 2, color);
            if (showFlightDefMapLabels(document) && box.getFlightDefPlacementIndex() >= 0) {
                drawFlightDefDebugLabelsTopDown(pixels, width, height, px, py, box);
            }
        }
    }

    private static boolean showFlightDefMapLabels(TrackDocument document) {
        if (document == null || document.getTrackOrigin() != TrackOrigin.HELLBENDER) {
            return false;
        }
        String p = System.getProperty("jtraxx.debugDefMapLabels", "true");
        return !"false".equalsIgnoreCase(p.trim());
    }

    private static boolean shouldHideHellbenderUndergroundBox(
            TrackDocument document, ViewportDefinition viewport, TrackBox box) {
        return document != null
                && document.getTrackOrigin() == TrackOrigin.HELLBENDER
                && box != null
                && box.isHellbenderUndergroundHidden()
                && !viewport.showHellbenderUndergroundDefObjects();
    }

    private void drawFlightDefDebugLabelsTopDown(
            int[] pixels, int width, int height, int dotPixelX, int dotPixelY, TrackBox box) {
        int cell = ViewportDefinition.GRID_CELL_SIZE;
        int[] pos = box.getPosition();
        // Hellbender DEF uses grid-corner TrackBox coords (see HellbenderFlightTerrainDefMapper).
        int cellX = cell > 0 ? Math.floorDiv(pos[0], cell) : 0;
        int cellY = cell > 0 ? Math.floorDiv(pos[1], cell) : 0;
        String bin = normalizeName(box.getModelName());
        if (bin.length() > 14) {
            bin = bin.substring(0, 14);
        }
        String raw = box.getFlightDefRawX() + ":" + box.getFlightDefRawZ();
        if (raw.length() > 24) {
            raw = raw.substring(0, 24);
        }
        int lx = dotPixelX + 4;
        int ly = dotPixelY - 26;
        int line = 9;
        drawTinyStringLeft(pixels, width, height, lx, ly, "#" + box.getFlightDefPlacementIndex(), FLIGHT_DEF_LABEL_COLOR);
        drawTinyStringLeft(
                pixels, width, height, lx, ly + line, "C" + cellX + "," + cellY, FLIGHT_DEF_LABEL_COLOR);
        drawTinyStringLeft(pixels, width, height, lx, ly + line * 2, bin, FLIGHT_DEF_LABEL_COLOR);
        drawTinyStringLeft(pixels, width, height, lx, ly + line * 3, "R" + raw, FLIGHT_DEF_LABEL_COLOR);
    }

    private void drawTinyStringLeft(
            int[] pixels, int width, int height, int leftX, int topY, String text, int color) {
        if (text == null || text.isBlank()) {
            return;
        }
        String upper = text.toUpperCase(Locale.ROOT);
        int glyphWidth = 5;
        int spacing = 1;
        int cursorX = leftX;
        int cursorY = topY;
        for (int i = 0; i < upper.length(); i++) {
            char ch = upper.charAt(i);
            if (TinyBitmapFont5x7.isSpace(ch)) {
                cursorX += glyphWidth + spacing;
                continue;
            }
            String[] rows = TinyBitmapFont5x7.rows(ch);
            if (rows != null) {
                drawTinyGlyphBitmap(pixels, width, height, cursorX, cursorY, rows, color);
            }
            cursorX += glyphWidth + spacing;
        }
    }

    private void drawTinyGlyphBitmap(
            int[] pixels, int width, int height, int x, int y, String[] rows, int color) {
        for (int row = 0; row < rows.length; row++) {
            String data = rows[row];
            for (int column = 0; column < data.length(); column++) {
                if (data.charAt(column) == '1') {
                    rasterizer.setPixel(pixels, width, height, x + column, y + row, color);
                }
            }
        }
    }

    void drawTrucksTopDown(List<TrackTruck> trucks, int[] pixels, int width, int height, Projection projection) {
        for (int i = 0; i < trucks.size(); i++) {
            TrackTruck truck = trucks.get(i);
            if (i == 0 || truck.getName() == null || truck.getName().isBlank()) {
                continue;
            }
            int[] position = truck.getPosition();
            drawTruckMarkerTopDown(
                    pixels,
                    width,
                    height,
                    projection.worldToPixelX(position[0]),
                    projection.worldToPixelY(position[1]),
                    truck.getPsi(),
                    Integer.toString(i));
        }
    }

    void drawTrucksPerspective(
            List<TrackTruck> trucks,
            int[] pixels,
            int width,
            int height,
            PerspectiveCamera camera) {
        for (int i = 0; i < trucks.size(); i++) {
            TrackTruck truck = trucks.get(i);
            if (i == 0 || truck.getName() == null || truck.getName().isBlank()) {
                continue;
            }
            Vec3 base = new Vec3(
                    truck.getPosition()[0],
                    truck.getPosition()[1],
                    ALTITUDE_SCALE * truck.getPosition()[2] + 4.0f);
            float heading = truck.getPsi();
            Vec3 tip = base.add(rotateZ(new Vec3(0.0f, 40.0f, 0.0f), heading));
            Vec3 left = base.add(rotateZ(new Vec3(-18.0f, -14.0f, 0.0f), heading));
            Vec3 right = base.add(rotateZ(new Vec3(18.0f, -14.0f, 0.0f), heading));
            drawTruckMarkerPerspective(pixels, width, height, camera, tip, left, right, Integer.toString(i));
        }
    }

    void renderRaceTrackLayerTopDown(
            TrackDocument document,
            ViewportDefinition viewport,
            int[] palette,
            int[] pixels,
            int width,
            int height,
            Projection projection) {
        if (document.getRaceTrackSurfaces().size() < 2
                || viewport.terrainDisplayMode() == ViewportDefinition.TerrainDisplayMode.GRID_ONLY) {
            return;
        }
        Map<String, Integer> textureColors =
                textureSampler.buildRepresentativeTextureColors(document.getTextures(), palette);
        for (int i = 0; i + 1 < document.getRaceTrackSurfaces().size(); i++) {
            RaceTrackSurface a = document.getRaceTrackSurfaces().get(i);
            RaceTrackSurface b = document.getRaceTrackSurfaces().get(i + 1);
            float[][] aPts = a.getPoints();
            float[][] bPts = b.getPoints();
            if (aPts == null || bPts == null) {
                continue;
            }
            int laneCount = Math.min(aPts.length, bPts.length) - 1;
            if (laneCount < 1) {
                continue;
            }
            for (int lane = 0; lane < laneCount; lane++) {
                int[] aw0 = raceTrackWorldTriplet(document, aPts[lane]);
                int[] aw1 = raceTrackWorldTriplet(document, aPts[lane + 1]);
                int[] bw0 = raceTrackWorldTriplet(document, bPts[lane]);
                int[] bw1 = raceTrackWorldTriplet(document, bPts[lane + 1]);
                int ax0 = projection.worldToPixelX(aw0[0]);
                int ay0 = projection.worldToPixelY(aw0[1]);
                int ax1 = projection.worldToPixelX(aw1[0]);
                int ay1 = projection.worldToPixelY(aw1[1]);
                int bx0 = projection.worldToPixelX(bw0[0]);
                int by0 = projection.worldToPixelY(bw0[1]);
                int bx1 = projection.worldToPixelX(bw1[0]);
                int by1 = projection.worldToPixelY(bw1[1]);
                int color = raceTrackSegmentColor(document, a, lane, textureColors);
                rasterizer.fillTriangle2D(pixels, width, height, ax0, ay0, bx0, by0, bx1, by1, color);
                rasterizer.fillTriangle2D(pixels, width, height, ax0, ay0, bx1, by1, ax1, ay1, color);
            }
        }
    }

    void renderRaceTrackLayerPerspective(
            TrackDocument document,
            ViewportDefinition viewport,
            int[] pixels,
            float[] depthBuffer,
            int width,
            int height,
            PerspectiveCamera camera,
            Map<String, Integer> textureColors) {
        if (document.getRaceTrackSurfaces().size() < 2
                || viewport.terrainDisplayMode() == ViewportDefinition.TerrainDisplayMode.GRID_ONLY) {
            return;
        }
        float zBias = 8.0f;
        for (int i = 0; i + 1 < document.getRaceTrackSurfaces().size(); i++) {
            RaceTrackSurface a = document.getRaceTrackSurfaces().get(i);
            RaceTrackSurface b = document.getRaceTrackSurfaces().get(i + 1);
            float[][] aPts = a.getPoints();
            float[][] bPts = b.getPoints();
            if (aPts == null || bPts == null) {
                continue;
            }
            int laneCount = Math.min(aPts.length, bPts.length) - 1;
            if (laneCount < 1) {
                continue;
            }
            for (int lane = 0; lane < laneCount; lane++) {
                Vec3 a0 = raceTrackPoint(document, aPts[lane], zBias);
                Vec3 a1 = raceTrackPoint(document, aPts[lane + 1], zBias);
                Vec3 b0 = raceTrackPoint(document, bPts[lane], zBias);
                Vec3 b1 = raceTrackPoint(document, bPts[lane + 1], zBias);
                int color = raceTrackSegmentColor(document, a, lane, textureColors);
                fillWorldTriangle(pixels, depthBuffer, width, height, camera, a0, b0, b1, color);
                fillWorldTriangle(pixels, depthBuffer, width, height, camera, a0, b1, a1, color);
            }
        }
    }

    private boolean shouldDrawCourse(ViewportDefinition viewport, int courseNumber) {
        if (!viewport.showCourses()) {
            return false;
        }
        if (viewport.editorMode() == ViewportDefinition.EditorMode.COURSE) {
            return courseNumber == viewport.selectedCourseIndex()
                    || (courseNumber == 0 && viewport.alwaysShowMainCourse());
        }
        return courseNumber == 0 && viewport.alwaysShowMainCourse();
    }

    private void drawCourseTopDown(
            TrackCourse course,
            int[] pixels,
            int width,
            int height,
            Projection projection,
            int color) {
        int segmentNumber = 1;
        for (TrackCourseSegment segment : course.getSegments()) {
            rasterizer.drawLine(
                    pixels,
                    width,
                    height,
                    projection.worldToPixelX(segment.getStart()[0]),
                    projection.worldToPixelY(segment.getStart()[1]),
                    projection.worldToPixelX(segment.getEnd()[0]),
                    projection.worldToPixelY(segment.getEnd()[1]),
                    color);
            drawDisc(
                    pixels,
                    width,
                    height,
                    projection.worldToPixelX(segment.getStart()[0]),
                    projection.worldToPixelY(segment.getStart()[1]),
                    2,
                    color);
            int endX = projection.worldToPixelX(segment.getEnd()[0]);
            int endY = projection.worldToPixelY(segment.getEnd()[1]);
            drawDisc(pixels, width, height, endX, endY, 5, 0xC0000000);
            drawCenteredText(pixels, width, height, endX, endY, Integer.toString(segmentNumber), 0xFFFFFFFF);
            segmentNumber++;
        }
    }

    private void drawCoursePerspective(
            TrackCourse course,
            int[] pixels,
            int width,
            int height,
            PerspectiveCamera camera,
            int color) {
        int segmentNumber = 1;
        for (TrackCourseSegment segment : course.getSegments()) {
            Vec3 a = new Vec3(segment.getStart()[0], segment.getStart()[1], ALTITUDE_SCALE * segment.getStart()[2] + 6.0f);
            Vec3 b = new Vec3(segment.getEnd()[0], segment.getEnd()[1], ALTITUDE_SCALE * segment.getEnd()[2] + 6.0f);
            drawWorldLine(pixels, width, height, camera, a, b, color);
            Vec3 end = new Vec3(segment.getEnd()[0], segment.getEnd()[1], ALTITUDE_SCALE * segment.getEnd()[2] + 12.0f);
            drawWorldText(pixels, width, height, camera, end, Integer.toString(segmentNumber), 0xFFFFFFFF);
            segmentNumber++;
        }
    }

    private void drawTruckMarkerTopDown(
            int[] pixels,
            int width,
            int height,
            int centerX,
            int centerY,
            float heading,
            String label) {
        float facing = heading;
        int tipX = centerX + Math.round((float) Math.sin(facing) * 3.0f);
        int tipY = centerY - Math.round((float) Math.cos(facing) * 3.0f);
        int leftX = centerX + Math.round((float) Math.sin(facing - 2.45f) * 2.0f);
        int leftY = centerY - Math.round((float) Math.cos(facing - 2.45f) * 2.0f);
        int rightX = centerX + Math.round((float) Math.sin(facing + 2.45f) * 2.0f);
        int rightY = centerY - Math.round((float) Math.cos(facing + 2.45f) * 2.0f);
        rasterizer.fillTriangle2D(pixels, width, height, tipX, tipY, leftX, leftY, rightX, rightY, TRUCK_FILL);
        rasterizer.drawLine(pixels, width, height, tipX, tipY, leftX, leftY, TRUCK_OUTLINE);
        rasterizer.drawLine(pixels, width, height, leftX, leftY, rightX, rightY, TRUCK_OUTLINE);
        rasterizer.drawLine(pixels, width, height, rightX, rightY, tipX, tipY, TRUCK_OUTLINE);
        drawCenteredText(pixels, width, height, centerX, centerY + 1, label, TRUCK_TEXT);
    }

    private void drawTruckMarkerPerspective(
            int[] pixels,
            int width,
            int height,
            PerspectiveCamera camera,
            Vec3 tip,
            Vec3 left,
            Vec3 right,
            String label) {
        ProjectedVertex projectedTip = camera.project(tip);
        ProjectedVertex projectedLeft = camera.project(left);
        ProjectedVertex projectedRight = camera.project(right);
        if (projectedTip == null || projectedLeft == null || projectedRight == null) {
            return;
        }
        int tipX = Math.round(projectedTip.screenX());
        int tipY = Math.round(projectedTip.screenY());
        int leftX = Math.round(projectedLeft.screenX());
        int leftY = Math.round(projectedLeft.screenY());
        int rightX = Math.round(projectedRight.screenX());
        int rightY = Math.round(projectedRight.screenY());
        rasterizer.fillTriangle2D(pixels, width, height, tipX, tipY, leftX, leftY, rightX, rightY, TRUCK_FILL);
        rasterizer.drawLine(pixels, width, height, tipX, tipY, leftX, leftY, TRUCK_OUTLINE);
        rasterizer.drawLine(pixels, width, height, leftX, leftY, rightX, rightY, TRUCK_OUTLINE);
        rasterizer.drawLine(pixels, width, height, rightX, rightY, tipX, tipY, TRUCK_OUTLINE);
        drawCenteredText(pixels, width, height, (tipX + leftX + rightX) / 3, (tipY + leftY + rightY) / 3, label, TRUCK_TEXT);
    }

    private Vec3 raceTrackPoint(TrackDocument document, float[] point, float zBias) {
        if (point == null || point.length < 3) {
            return new Vec3(0, 0, zBias);
        }
        int[] world = raceTrackWorldTriplet(document, point);
        return new Vec3(world[0], world[1], ALTITUDE_SCALE * world[2] + zBias);
    }

    private int[] raceTrackWorldTriplet(TrackDocument document, float[] point) {
        int wx = 2 * (int) point[0];
        int wy = 2 * (int) point[2];
        if (wx < 0) {
            wx += 16384;
        }
        if (wy < 0) {
            wy += 16384;
        }
        float zDivisor = document.getTerrain().getRawBytesPerCell() == 2 ? 4.0f : 2.0f;
        int wz = (int) (point[1] / zDivisor);
        return new int[] { wx, wy, wz };
    }

    private int raceTrackSegmentColor(
            TrackDocument document,
            RaceTrackSurface surface,
            int segmentIndex,
            Map<String, Integer> textureColors) {
        int[] textureIndexes = surface.getTextureIndexes();
        if (textureIndexes != null && segmentIndex >= 0 && segmentIndex < textureIndexes.length) {
            int idx = textureIndexes[segmentIndex];
            if (idx >= 0 && idx < document.getRaceTrackTextures().size()) {
                String name = document.getRaceTrackTextures().get(idx).getName();
                Integer color = textureColors.get(normalizeName(name));
                if (color != null) {
                    return color;
                }
            }
        }
        int[] segmentTypes = surface.getSegmentTypes();
        int type = (segmentTypes != null && segmentIndex >= 0 && segmentIndex < segmentTypes.length) ? segmentTypes[segmentIndex] : 0;
        return switch (type) {
            case 1 -> 0xFF5C5C62;
            case 2 -> 0xFF8B8B91;
            default -> 0xFF717178;
        };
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

    private void drawWorldLine(
            int[] pixels,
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
        ProjectedVertex a = camera.project(clipped.worldA());
        ProjectedVertex b = camera.project(clipped.worldB());
        if (a == null || b == null) {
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

    private void drawDisc(int[] pixels, int width, int height, int centerX, int centerY, int radius, int color) {
        for (int dy = -radius; dy <= radius; dy++) {
            for (int dx = -radius; dx <= radius; dx++) {
                if (dx * dx + dy * dy <= radius * radius) {
                    rasterizer.setPixel(pixels, width, height, centerX + dx, centerY + dy, color);
                }
            }
        }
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

    private String normalizeName(String value) {
        String upper = value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
        int slash = Math.max(upper.lastIndexOf('/'), upper.lastIndexOf('\\'));
        return slash >= 0 ? upper.substring(slash + 1) : upper;
    }

    private Vec3 rotateZ(Vec3 vector, float radians) {
        float cos = (float) Math.cos(radians);
        float sin = (float) Math.sin(radians);
        return new Vec3(
                vector.x() * cos - vector.y() * sin,
                vector.x() * sin + vector.y() * cos,
                vector.z());
    }
}
