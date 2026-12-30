package com.mtm2.jtraxx.ui.viewport;

import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackDocument.TrackOrigin;
import com.mtm2.jtraxx.domain.track.TrackTerrain;
import com.mtm2.jtraxx.editor.LightingService;
import com.mtm2.jtraxx.prefs.ApplicationPreferences;
import com.mtm2.jtraxx.render.api.MapRenderer;
import com.mtm2.jtraxx.render.api.RenderFrame;
import com.mtm2.jtraxx.render.api.SceneEffects;
import com.mtm2.jtraxx.render.api.ViewportColors;
import com.mtm2.jtraxx.render.api.ViewportDefinition;
import com.mtm2.jtraxx.render.api.ViewportDefinition.TerrainDisplayMode;
import com.mtm2.jtraxx.render.api.ViewportDefinition.TerrainGridExtentMode;
import com.mtm2.jtraxx.render.api.ViewportDefinition.WaterRenderStyle;
import com.mtm2.jtraxx.render.pick.ViewportPicker;
import com.mtm2.jtraxx.ui.panel.RenderViewportPanel;
import java.awt.Component;
import java.awt.GraphicsConfiguration;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.nio.file.Path;
import java.util.function.Consumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

/** Draws the track into the main view and the small map, as the view options ask. */
public final class ViewportPresenter {
    private static final int MAP_SIDE = 180;
    private static final int ANIMATION_MILLIS = 66;

    private final MapRenderer renderer;
    private final RenderViewportPanel view;
    private final RenderViewportPanel map;
    private final CameraController camera;
    private final Supplier<TrackDocument> document;
    private final IntSupplier selectedObject;
    private final Runnable drawn;
    private final Consumer<String> failed;
    private ViewportController tools;

    private final JSlider zoom = new JSlider(60, 240, 60);
    private final JLabel zoomLabel = new JLabel("Zoom 60%");
    private final JSlider gridSize = new JSlider(8, 128, 128);
    private final JLabel gridLabel = new JLabel("Grid size 128");
    private final JPanel panel = new JPanel();
    private final JCheckBox courses = option("Courses", true);
    private final JCheckBox objects = option("Objects", true);
    private final JCheckBox billboards = option("Billboards", true);
    private final JCheckBox groundBoxes = option("Ground boxes", true);
    private final JCheckBox objectGrid = option("Object grid", true);
    private final JCheckBox groundBoxGrid = option("Ground box grid", true);
    private final JCheckBox hiddenGrids = option("Terrain hides grids", true);
    private final JCheckBox collisionBoxes = option("Collision boxes", true);
    private final JCheckBox water = option("Water", true);
    private final JCheckBox backdrop = option("Backdrop", true);
    private final JCheckBox shadows = option("Light and shadows", true);
    private final JCheckBox fog = option("Fog", false);
    private final JCheckBox animation = option("Animate textures", false);
    private final Timer animationTimer = new Timer(ANIMATION_MILLIS, event -> redraw());

    private TerrainDisplayMode terrainMode = TerrainDisplayMode.GRID_TEXTURED;
    private boolean mapMode;
    private boolean redrawAsked;
    private ViewportColors colors = ViewportColors.defaults();
    private boolean selectionText = true;
    private boolean coordinates = true;
    private boolean hellbenderUnderground;
    private WaterRenderStyle waterStyle = WaterRenderStyle.TEXTURED_TINT;
    private TerrainGridExtentMode gridExtent = TerrainGridExtentMode.SQUARE_WORLD_AABB;
    private float gamma = 1;

    /**
     * @param selectedObject the index of the object to mark, or -1
     * @param drawn called after each picture
     * @param failed told why a picture could not be drawn
     */
    public ViewportPresenter(
            MapRenderer renderer, RenderViewportPanel view, RenderViewportPanel map, CameraController camera,
            Supplier<TrackDocument> document, IntSupplier selectedObject, Runnable drawn, Consumer<String> failed) {
        this.renderer = renderer;
        this.view = view;
        this.map = map;
        this.camera = camera;
        this.document = document;
        this.selectedObject = selectedObject;
        this.drawn = drawn;
        this.failed = failed;
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        zoomLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        zoom.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(zoomLabel);
        panel.add(zoom);
        panel.add(Box.createVerticalStrut(6));
        for (JCheckBox option : new JCheckBox[] {courses, objects, billboards, groundBoxes, objectGrid, groundBoxGrid,
            hiddenGrids, collisionBoxes, water, backdrop, shadows, fog, animation}) {
            panel.add(option);
        }
        zoom.addChangeListener(event -> {
            zoomLabel.setText("Zoom " + zoom.getValue() + "%");
            redraw();
        });
        gridSize.addChangeListener(event -> {
            gridLabel.setText("Grid size " + gridSize.getValue());
            camera.setMapCells(gridSize.getValue());
            redraw();
        });
        objects.addItemListener(event -> {
            for (JCheckBox part : new JCheckBox[] {billboards, objectGrid, collisionBoxes}) {
                part.setEnabled(objects.isSelected());
            }
        });
        animation.addItemListener(event -> {
            if (animation.isSelected()) {
                animationTimer.start();
            } else {
                animationTimer.stop();
            }
        });
        view.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent event) {
                redraw();
            }
        });
    }

    private JCheckBox option(String label, boolean on) {
        JCheckBox option = new JCheckBox(label, on);
        option.setAlignmentX(Component.LEFT_ALIGNMENT);
        option.addItemListener(event -> redraw());
        return option;
    }

    /** The tools know which course is shown and which mode the picture is for. */
    public void setTools(ViewportController tools) {
        this.tools = tools;
    }

    public JPanel panel() {
        return panel;
    }

    public JSlider gridSize() {
        return gridSize;
    }

    public JLabel gridLabel() {
        return gridLabel;
    }

    public boolean showsCoordinates() {
        return coordinates;
    }

    public void toggleCourses() {
        courses.doClick();
    }

    public void toggleObjects() {
        objects.doClick();
    }

    public void toggleGroundBoxes() {
        groundBoxes.doClick();
    }

    public void toggleWater() {
        water.doClick();
    }

    public void toggleBackdrop() {
        backdrop.doClick();
    }

    public void zoomBy(int percent) {
        zoom.setValue(zoom.getValue() + percent);
    }

    public void resetZoom() {
        zoom.setValue(zoom.getMinimum());
    }

    /** From wires to textures with wires to textures alone, and round again. */
    public void cycleGrid() {
        terrainMode = switch (terrainMode) {
            case GRID_ONLY -> TerrainDisplayMode.GRID_TEXTURED;
            case GRID_TEXTURED -> TerrainDisplayMode.TEXTURED;
            case TEXTURED -> TerrainDisplayMode.GRID_ONLY;
        };
        redraw();
    }

    public String gridName() {
        return switch (terrainMode) {
            case GRID_ONLY -> "Grid: Wire";
            case GRID_TEXTURED -> "Grid: Textured";
            case TEXTURED -> "Grid: Off";
        };
    }

    public void setMapMode(boolean mapMode) {
        this.mapMode = mapMode;
        camera.setMapMode(mapMode);
        redraw();
    }

    public boolean isMapMode() {
        return mapMode;
    }

    /** Textures or models changed in place, or another track is open. */
    public void contentReplaced() {
        renderer.invalidateTextureArgbCaches();
        redraw();
    }

    public void apply(ApplicationPreferences preferences) {
        zoom.setValue(preferences.zoomPercent());
        courses.setSelected(preferences.showCourses());
        objects.setSelected(preferences.showObjects());
        groundBoxes.setSelected(preferences.showGroundBoxes());
        objectGrid.setSelected(preferences.showModelGrid());
        groundBoxGrid.setSelected(preferences.showGroundBoxGrid());
        hiddenGrids.setSelected(preferences.terrainOccludesObjectAndGroundBoxGrids());
        water.setSelected(preferences.showWater());
        backdrop.setSelected(preferences.showBackdrop());
        collisionBoxes.setSelected(preferences.showColliderBoxes());
        selectionText = preferences.showSelectionText();
        coordinates = preferences.showViewportCoordinateLabel();
        hellbenderUnderground = preferences.effectiveShowHellbenderUndergroundDefObjects();
        waterStyle = preferences.waterRenderStyle();
        gridExtent = preferences.terrainGridExtentMode();
        gamma = Math.max(0.5f, Math.min(2, preferences.displayGamma()));
        colors = new ViewportColors(preferences.colorSkyTop(), preferences.colorSkyBottom(),
                preferences.colorTopDownGrid(), preferences.colorTerrainWire(), preferences.colorObjOutline(),
                preferences.colorCourse());
        renderer.setViewportColors(colors);
        redraw();
    }

    /** These preferences with the options as they are set now. */
    public ApplicationPreferences record(
            ApplicationPreferences old, boolean viewExpanded, boolean cameraExpanded, int brushWidth, int brushHeight,
            LightingService.Settings lighting, Path patternFile) {
        CameraController.Place eye = camera.place();
        return new ApplicationPreferences(
                old.showHellbenderUndergroundDefObjects(),
                old.artFolder(), old.modelsFolder(), old.podFolder(), old.sitFolder(), old.soundFolder(),
                patternFile,
                zoom.getValue(), courses.isSelected(), objects.isSelected(), groundBoxes.isSelected(),
                objectGrid.isSelected(), groundBoxGrid.isSelected(), hiddenGrids.isSelected(),
                selectionText, coordinates, water.isSelected(), backdrop.isSelected(), collisionBoxes.isSelected(),
                waterStyle, gamma, gridExtent,
                eye.x(), eye.y(), eye.z(), eye.yaw(), eye.pitch(), camera.isLocked(), viewExpanded, cameraExpanded,
                camera.moveStep(), camera.turnStep(), camera.acceleration(),
                old.recentTrackPaths(),
                old.autosaveEnabled(), old.autosaveIntervalMinutes(), old.autosaveKeepOriginal(),
                colors.skyTop(), colors.skyBottom(), colors.topDownGrid(), colors.terrainWire(), colors.objOutline(),
                colors.course(), brushWidth, brushHeight,
                lighting.dark(), lighting.bright(), lighting.altitudeBias(), lighting.shadow());
    }

    /** Draws once, after everything that is happening now. */
    public void redraw() {
        if (!redrawAsked) {
            redrawAsked = true;
            SwingUtilities.invokeLater(() -> {
                redrawAsked = false;
                draw();
            });
        }
    }

    private void draw() {
        if (document.get() == null) {
            return;
        }
        try {
            view.setFrame(render());
            drawMap();
            drawn.run();
        } catch (RuntimeException e) {
            failed.accept("Cannot draw the track: " + e);
        }
    }

    /** A picture of the view as it is now. */
    public RenderFrame render() {
        GraphicsConfiguration screen = view.getGraphicsConfiguration();
        renderer.setPixelScale(screen == null ? 1 : (int) Math.ceil(screen.getDefaultTransform().getScaleX()));
        renderer.setEffects(new SceneEffects(
                animation.isSelected() ? System.nanoTime() / 1e9 : 0, fog.isSelected(), shadows.isSelected()));
        return renderer.render(document.get(), definition());
    }

    public ViewportPicker picker() {
        return new ViewportPicker(document.get(), definition());
    }

    private ViewportDefinition definition() {
        TrackDocument track = document.get();
        int width = view.getWidth() > 32 ? Math.max(320, view.getWidth()) : 1024;
        int height = view.getHeight() > 32 ? Math.max(240, view.getHeight()) : 768;
        int quarterTurns = track.getTrackOrigin() == TrackOrigin.TERMINAL_VELOCITY ? 3 : 0;
        boolean mainToo = tools.courses().alwaysShowsMain();
        int course = tools.courses().selectedCourse();
        if (mapMode) {
            return ViewportDefinition.focusedOnGridSpan(
                    width, height, camera.mapX(), camera.mapY(), gridSize.getValue(), terrainMode, tools.mode(),
                    courses.isSelected(), mainToo, course, objects.isSelected(), billboards.isSelected(),
                    groundBoxes.isSelected(), objectGrid.isSelected(), groundBoxGrid.isSelected(),
                    hiddenGrids.isSelected(), selectionText, water.isSelected(), waterStyle, backdrop.isSelected(),
                    selectedObject.getAsInt(), gridExtent, collisionBoxes.isSelected(), hellbenderUnderground, gamma,
                    quarterTurns);
        }
        CameraController.Place eye = camera.place();
        float angle = Math.max(12, Math.min(120, 6000f / zoom.getValue()));
        return ViewportDefinition.perspective(
                width, height, eye.x(), eye.y(), eye.z(), (float) eye.yaw(), (float) eye.pitch(), angle,
                drawDistance(track, eye.z()), terrainMode, tools.mode(), courses.isSelected(), mainToo, course,
                objects.isSelected(), billboards.isSelected(), groundBoxes.isSelected(), objectGrid.isSelected(),
                groundBoxGrid.isSelected(), hiddenGrids.isSelected(), selectionText, water.isSelected(), waterStyle,
                backdrop.isSelected(), selectedObject.getAsInt(), 1, gridExtent, collisionBoxes.isSelected(),
                hellbenderUnderground, gamma, quarterTurns);
    }

    /** The grid size sets how far the 3D view reaches, from 16 cells to all of the track. */
    private int drawDistance(TrackDocument track, int eyeHeight) {
        double top = track.getTerrain().getRawLegacyWholeMax() * (double) ViewportPicker.ALTITUDE_SCALE;
        double all = Math.hypot(track.trackWorldExtent(), top) + eyeHeight + 4096;
        double least = ViewportDefinition.GRID_CELL_SIZE * 16;
        double share = (gridSize.getValue() - gridSize.getMinimum())
                / (double) (gridSize.getMaximum() - gridSize.getMinimum());
        return (int) (least + Math.max(0, all - least) * share);
    }

    private void drawMap() {
        TrackDocument track = document.get();
        TrackTerrain terrain = track.getTerrain();
        int last = terrain.getGridSize() - 1;
        int[] pixels = new int[MAP_SIDE * MAP_SIDE];
        for (int y = 0; y < MAP_SIDE; y++) {
            int cellY = last - y * last / (MAP_SIDE - 1);
            for (int x = 0; x < MAP_SIDE; x++) {
                int cellX = x * last / (MAP_SIDE - 1);
                boolean wet = water.isSelected() && track.getWaterLevel() > 0
                        && terrain.sampleLegacyHeightWholeAt(cellX, cellY) <= track.getWaterLevel();
                int grey = 48 + terrain.sampleHeightByteAt(cellX, cellY) * 192 / 255;
                pixels[x + y * MAP_SIDE] = wet ? 0xFFB8B8B8 : 0xFF000000 | grey * 0x010101;
            }
        }
        map.setFrame(new RenderFrame(MAP_SIDE, MAP_SIDE, pixels));
        CameraController.Place eye = camera.place();
        double scale = (MAP_SIDE - 1.0) / track.trackWorldExtent();
        map.setMarker((int) (eye.x() * scale), MAP_SIDE - 1 - (int) (eye.y() * scale), eye.yaw());
    }

    /** Moves the eye to a pixel of the small map. */
    public void jumpTo(int mapPixelX, int mapPixelY) {
        if (document.get() == null) {
            return;
        }
        double scale = document.get().trackWorldExtent() / (MAP_SIDE - 1.0);
        CameraController.Place eye = camera.place();
        int x = (int) (mapPixelX * scale);
        int y = (int) ((MAP_SIDE - 1 - mapPixelY) * scale);
        camera.centreMap(x, y);
        camera.moveTo(new CameraController.Place(x, y, eye.z(), eye.yaw(), eye.pitch()));
    }
}
