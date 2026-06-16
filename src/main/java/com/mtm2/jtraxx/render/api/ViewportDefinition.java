package com.mtm2.jtraxx.render.api;

/**
 * Viewport parameters shared across render backends.
 */
public record ViewportDefinition(
        boolean showHellbenderUndergroundDefObjects,
        int width,
        int height,
        ProjectionMode projectionMode,
        int centerWorldX,
        int centerWorldY,
        int visibleWorldWidth,
        int visibleWorldHeight,
        TerrainDisplayMode terrainDisplayMode,
        EditorMode editorMode,
        boolean showCourses,
        boolean alwaysShowMainCourse,
        int selectedCourseIndex,
        boolean showObjects,
        boolean showBillboards,
        boolean showGroundBoxes,
        boolean showModelGrid,
        boolean showGroundBoxGrid,
        boolean terrainOccludesObjectAndGroundBoxGrids,
        boolean showSelectionText,
        boolean showWater,
        WaterRenderStyle waterRenderStyle,
        boolean showBackdrop,
        int selectedBoxIndex,
        int cameraWorldX,
        int cameraWorldY,
        int cameraWorldZ,
        float yawDegrees,
        float pitchDegrees,
        float fovDegrees,
        int farClipWorld,
        int terrainMeshStep,
        TerrainGridExtentMode terrainGridExtentMode,
        boolean showColliderBoxes,
        float displayGamma,
        /**
         * Extra 90° steps (0–3) added to terrain texture corner rotation for TV-family maps (TV / Fury³ / Hellbender).
         * Lets you align CLR tiles interactively when file decoding is uncertain.
         */
        int flightTerrainTextureRotationQuarterTurns) {

    public static final int TRACK_WORLD_SIZE = 256 * 64;
    public static final int GRID_CELL_SIZE = 64;

    public ViewportDefinition(int width, int height) {
        this(
                false,
                width,
                height,
                ProjectionMode.TOP_DOWN,
                TRACK_WORLD_SIZE / 2,
                TRACK_WORLD_SIZE / 2,
                TRACK_WORLD_SIZE,
                TRACK_WORLD_SIZE,
                TerrainDisplayMode.TEXTURED,
                EditorMode.FULL,
                true,
                true,
                0,
                true,
                true,
                true,
                true,
                true,
                true,
                true,
                true,
                WaterRenderStyle.TEXTURED_TINT,
                true,
                -1,
                TRACK_WORLD_SIZE / 2,
                TRACK_WORLD_SIZE / 2,
                2048,
                45.0f,
                -25.0f,
                60.0f,
                TRACK_WORLD_SIZE,
                1,
                TerrainGridExtentMode.SQUARE_WORLD_AABB,
                true,
                1.0f,
                0);
    }

    public static ViewportDefinition fullTrack(int width, int height) {
        return new ViewportDefinition(width, height);
    }

    public static ViewportDefinition focusedOnGridSpan(
            int width,
            int height,
            int centerWorldX,
            int centerWorldY,
            int visibleGridSpan,
            boolean showGrid) {
        return focusedOnGridSpan(
                width,
                height,
                centerWorldX,
                centerWorldY,
                visibleGridSpan,
                showGrid ? TerrainDisplayMode.GRID_TEXTURED : TerrainDisplayMode.TEXTURED,
                EditorMode.FULL,
                true,
                true,
                0,
                true,
                true,
                true,
                true,
                true,
                true,
                true,
                true,
                WaterRenderStyle.TEXTURED_TINT,
                true,
                -1,
                TerrainGridExtentMode.SQUARE_WORLD_AABB,
                true,
                false,
                1.0f,
                0);
    }

    public static ViewportDefinition focusedOnGridSpan(
            int width,
            int height,
            int centerWorldX,
            int centerWorldY,
            int visibleGridSpan,
            TerrainDisplayMode terrainDisplayMode,
            EditorMode editorMode,
            boolean showCourses,
            boolean alwaysShowMainCourse,
            int selectedCourseIndex,
            boolean showObjects,
            boolean showBillboards,
            boolean showGroundBoxes,
            boolean showModelGrid,
            boolean showGroundBoxGrid,
            boolean terrainOccludesObjectAndGroundBoxGrids,
            boolean showSelectionText,
            boolean showWater,
            WaterRenderStyle waterRenderStyle,
            boolean showBackdrop,
            int selectedBoxIndex,
            TerrainGridExtentMode terrainGridExtentMode,
            boolean showColliderBoxes,
            boolean showHellbenderUndergroundDefObjects,
            float displayGamma,
            int flightTerrainTextureRotationQuarterTurns) {
        int visibleWorldWidth = Math.max(GRID_CELL_SIZE, visibleGridSpan * GRID_CELL_SIZE);
        int visibleWorldHeight = Math.max(
                GRID_CELL_SIZE,
                Math.round(visibleWorldWidth * (Math.max(1, height) / (float) Math.max(1, width))));
        return new ViewportDefinition(
                showHellbenderUndergroundDefObjects,
                width,
                height,
                ProjectionMode.TOP_DOWN,
                centerWorldX,
                centerWorldY,
                visibleWorldWidth,
                visibleWorldHeight,
                terrainDisplayMode,
                editorMode,
                showCourses,
                alwaysShowMainCourse,
                selectedCourseIndex,
                showObjects,
                showBillboards,
                showGroundBoxes,
                showModelGrid,
                showGroundBoxGrid,
                terrainOccludesObjectAndGroundBoxGrids,
                showSelectionText,
                showWater,
                waterRenderStyle,
                showBackdrop,
                selectedBoxIndex,
                centerWorldX,
                centerWorldY,
                2048,
                45.0f,
                -25.0f,
                60.0f,
                TRACK_WORLD_SIZE,
                1,
                terrainGridExtentMode,
                showColliderBoxes,
                displayGamma,
                flightTerrainTextureRotationQuarterTurns);
    }

    public static ViewportDefinition perspective(
            int width,
            int height,
            int cameraWorldX,
            int cameraWorldY,
            int cameraWorldZ,
            float yawDegrees,
            float pitchDegrees,
            float fovDegrees,
            int farClipWorld,
            boolean showGrid,
            int terrainMeshStep) {
        return perspective(
                width,
                height,
                cameraWorldX,
                cameraWorldY,
                cameraWorldZ,
                yawDegrees,
                pitchDegrees,
                fovDegrees,
                farClipWorld,
                showGrid ? TerrainDisplayMode.GRID_TEXTURED : TerrainDisplayMode.TEXTURED,
                EditorMode.FULL,
                true,
                true,
                0,
                true,
                true,
                true,
                true,
                true,
                true,
                true,
                true,
                WaterRenderStyle.TEXTURED_TINT,
                true,
                -1,
                terrainMeshStep,
                TerrainGridExtentMode.SQUARE_WORLD_AABB,
                true,
                false,
                1.0f,
                0);
    }

    public static ViewportDefinition perspective(
            int width,
            int height,
            int cameraWorldX,
            int cameraWorldY,
            int cameraWorldZ,
            float yawDegrees,
            float pitchDegrees,
            float fovDegrees,
            int farClipWorld,
            TerrainDisplayMode terrainDisplayMode,
            EditorMode editorMode,
            boolean showCourses,
            boolean alwaysShowMainCourse,
            int selectedCourseIndex,
            boolean showObjects,
            boolean showBillboards,
            boolean showGroundBoxes,
            boolean showModelGrid,
            boolean showGroundBoxGrid,
            boolean terrainOccludesObjectAndGroundBoxGrids,
            boolean showSelectionText,
            boolean showWater,
            WaterRenderStyle waterRenderStyle,
            boolean showBackdrop,
            int selectedBoxIndex,
            int terrainMeshStep,
            TerrainGridExtentMode terrainGridExtentMode,
            boolean showColliderBoxes,
            boolean showHellbenderUndergroundDefObjects,
            float displayGamma,
            int flightTerrainTextureRotationQuarterTurns) {
        return new ViewportDefinition(
                showHellbenderUndergroundDefObjects,
                width,
                height,
                ProjectionMode.PERSPECTIVE,
                cameraWorldX,
                cameraWorldY,
                TRACK_WORLD_SIZE,
                TRACK_WORLD_SIZE,
                terrainDisplayMode,
                editorMode,
                showCourses,
                alwaysShowMainCourse,
                selectedCourseIndex,
                showObjects,
                showBillboards,
                showGroundBoxes,
                showModelGrid,
                showGroundBoxGrid,
                terrainOccludesObjectAndGroundBoxGrids,
                showSelectionText,
                showWater,
                waterRenderStyle,
                showBackdrop,
                selectedBoxIndex,
                cameraWorldX,
                cameraWorldY,
                cameraWorldZ,
                yawDegrees,
                pitchDegrees,
                fovDegrees,
                farClipWorld,
                terrainMeshStep,
                terrainGridExtentMode,
                showColliderBoxes,
                displayGamma,
                flightTerrainTextureRotationQuarterTurns);
    }

    public enum ProjectionMode {
        TOP_DOWN,
        PERSPECTIVE
    }

    public enum TerrainDisplayMode {
        GRID_ONLY,
        GRID_TEXTURED,
        TEXTURED
    }

    public enum EditorMode {
        FULL,
        TERRAIN,
        TEXTURES,
        COURSE,
        OBJECTS,
        GROUND_BOXES
    }

    /**
     * How far out terrain is iterated in perspective relative to the camera (see {@link #farClipWorld()}).
     */
    public enum TerrainGridExtentMode {
        /** Axis-aligned square in world X/Y (same footprint as JTraxx before this option; Traxx-style box). */
        SQUARE_WORLD_AABB,
        /** Euclidean radius in world X/Y from the camera; corners of the square are culled. */
        CIRCULAR_XY_RADIUS
    }

    /**
     * How underwater terrain is drawn when {@link #showWater()} is true.
     */
    public enum WaterRenderStyle {
        /** Blend a translucent tint over terrain and textures (JTraxx default). */
        TEXTURED_TINT,
        /** Horizontal water plane with a bright blue grid (classic Traxx-style); perspective only. */
        FLAT_BLUE_GRID
    }
}
