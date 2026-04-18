package com.guitarbill.jtraxx3.render.api;

/**
 * Viewport parameters shared across render backends.
 */
public record ViewportDefinition(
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
        boolean showGroundBoxes,
        boolean showModelGrid,
        boolean showSelectionText,
        boolean showWater,
        boolean showBackdrop,
        int selectedBoxIndex,
        int cameraWorldX,
        int cameraWorldY,
        int cameraWorldZ,
        float yawDegrees,
        float pitchDegrees,
        float fovDegrees,
        int farClipWorld,
        int terrainMeshStep) {

    public static final int TRACK_WORLD_SIZE = 256 * 64;
    public static final int GRID_CELL_SIZE = 64;

    public ViewportDefinition(int width, int height) {
        this(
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
                -1,
                TRACK_WORLD_SIZE / 2,
                TRACK_WORLD_SIZE / 2,
                2048,
                45.0f,
                -25.0f,
                60.0f,
                TRACK_WORLD_SIZE,
                1);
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
                -1);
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
            boolean showGroundBoxes,
            boolean showModelGrid,
            boolean showSelectionText,
            boolean showWater,
            boolean showBackdrop,
            int selectedBoxIndex) {
        int visibleWorldWidth = Math.max(GRID_CELL_SIZE, visibleGridSpan * GRID_CELL_SIZE);
        int visibleWorldHeight = Math.max(
                GRID_CELL_SIZE,
                Math.round(visibleWorldWidth * (Math.max(1, height) / (float) Math.max(1, width))));
        return new ViewportDefinition(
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
                showGroundBoxes,
                showModelGrid,
                showSelectionText,
                showWater,
                showBackdrop,
                selectedBoxIndex,
                centerWorldX,
                centerWorldY,
                2048,
                45.0f,
                -25.0f,
                60.0f,
                TRACK_WORLD_SIZE,
                1);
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
                -1,
                terrainMeshStep);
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
            boolean showGroundBoxes,
            boolean showModelGrid,
            boolean showSelectionText,
            boolean showWater,
            boolean showBackdrop,
            int selectedBoxIndex,
            int terrainMeshStep) {
        return new ViewportDefinition(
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
                showGroundBoxes,
                showModelGrid,
                showSelectionText,
                showWater,
                showBackdrop,
                selectedBoxIndex,
                cameraWorldX,
                cameraWorldY,
                cameraWorldZ,
                yawDegrees,
                pitchDegrees,
                fovDegrees,
                farClipWorld,
                terrainMeshStep);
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
}
