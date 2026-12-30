package com.mtm2.jtraxx.ui.window;

import com.mtm2.jtraxx.app.OpenedTrackPod;
import com.mtm2.jtraxx.app.TrackDocumentLoader;
import com.mtm2.jtraxx.app.TrackFileService.ExtractionResult;
import com.mtm2.jtraxx.app.TrackFileService.PodTrackChoice;
import com.mtm2.jtraxx.app.TrackFileService;
import com.mtm2.jtraxx.app.TrackLoadPolicy;
import com.mtm2.jtraxx.app.TrackLoadResult;
import com.mtm2.jtraxx.domain.track.TrackBox;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackGroundBox;
import com.mtm2.jtraxx.domain.track.TrackIntegrity;
import com.mtm2.jtraxx.domain.track.TrackTerrain;
import com.mtm2.jtraxx.domain.track.TrackTruck;
import com.mtm2.jtraxx.editor.EditorSession;
import com.mtm2.jtraxx.editor.LightingService;
import com.mtm2.jtraxx.editor.ObjectEditService;
import com.mtm2.jtraxx.editor.TerrainGenerator;
import com.mtm2.jtraxx.prefs.ApplicationPreferences;
import com.mtm2.jtraxx.render.MapRenderers;
import com.mtm2.jtraxx.render.api.RenderFrame;
import com.mtm2.jtraxx.render.api.ViewportDefinition.EditorMode;
import com.mtm2.jtraxx.render.api.ViewportDefinition;
import com.mtm2.jtraxx.render.pick.ViewportPicker;
import com.mtm2.jtraxx.ui.TrackRaceTypeUi;
import com.mtm2.jtraxx.ui.TrackSummary;
import com.mtm2.jtraxx.ui.action.MainMenuBuilder;
import com.mtm2.jtraxx.ui.action.MainToolbarBuilder;
import com.mtm2.jtraxx.ui.dialog.CloneTrackDialog;
import com.mtm2.jtraxx.ui.dialog.HelpWindow;
import com.mtm2.jtraxx.ui.dialog.LightingDialog;
import com.mtm2.jtraxx.ui.dialog.ModelsWindow;
import com.mtm2.jtraxx.ui.dialog.ObjectPropertiesDialog;
import com.mtm2.jtraxx.ui.dialog.PaletteEditorDialog;
import com.mtm2.jtraxx.ui.dialog.PatternsWindow;
import com.mtm2.jtraxx.ui.dialog.PreferencesDialog;
import com.mtm2.jtraxx.ui.dialog.RandomTerrainDialog;
import com.mtm2.jtraxx.ui.dialog.TexturesWindow;
import com.mtm2.jtraxx.ui.dialog.TrackComponentsDialog;
import com.mtm2.jtraxx.ui.dialog.TrackStatisticsDialog;
import com.mtm2.jtraxx.ui.dialog.TrackWindow;
import com.mtm2.jtraxx.ui.dialog.TransitionsWindow;
import com.mtm2.jtraxx.ui.dialog.TruckPropertiesDialog;
import com.mtm2.jtraxx.ui.dialog.WeatherMaskDialog;
import com.mtm2.jtraxx.ui.panel.MainStatusBarPanel;
import com.mtm2.jtraxx.ui.panel.MapAreaPanel;
import com.mtm2.jtraxx.ui.panel.Pointer;
import com.mtm2.jtraxx.ui.panel.RenderViewportPanel;
import com.mtm2.jtraxx.ui.panel.UiImageSupport;
import com.mtm2.jtraxx.ui.viewport.CameraController;
import com.mtm2.jtraxx.ui.viewport.EditorHost;
import com.mtm2.jtraxx.ui.viewport.PicturePrinter;
import com.mtm2.jtraxx.ui.viewport.SceneBrowserPanel;
import com.mtm2.jtraxx.ui.viewport.ViewportController;
import com.mtm2.jtraxx.ui.viewport.ViewportPresenter;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagLayout;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.image.BufferedImage;
import java.awt.print.PrinterException;
import java.awt.print.PrinterJob;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import javax.swing.AbstractAction;
import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JToggleButton;
import javax.swing.JToolBar;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.Timer;
import javax.swing.UIManager;
import javax.swing.WindowConstants;
import javax.swing.filechooser.FileNameExtensionFilter;

/** The program's window: menus, side bar, files and the windows opened from them. */
public final class JTraxxMainWindow extends JFrame {
    private static final String APP_NAME = "JTraxx";
    private static final String APP_VERSION = "0.7.5";
    private static final int PREFERENCES_DELAY_MILLIS = 400;

    private final EditorSession session = new EditorSession(new EditorSession.Listener() {
        @Override
        public void documentRestored() {
            presenter.contentReplaced();
            refreshLabels();
            scene.rebuild(document());
            tools.hoverAgain();
        }

        @Override
        public void stateChanged() {
            updateHistoryUiState();
            windows.values().forEach(TrackWindow::trackChanged);
        }
    });
    private final TrackFileService fileService = new TrackFileService();
    private final ObjectEditService objectEditService = new ObjectEditService();
    private final BufferedImage appIconImage = UiImageSupport.loadAppIcon();
    private ApplicationPreferences preferences = ApplicationPreferences.load();
    private TrackDocumentLoader loader = new TrackDocumentLoader(preferences);
    private final Timer preferencesTimer = new Timer(PREFERENCES_DELAY_MILLIS, event -> storePreferences());
    private Timer autosaveTimer;
    private int currentTrackIndex;
    private Path patternFile = preferences.patternFile();
    private final Map<Class<?>, TrackWindow> windows = new HashMap<>();
    private String paintTextureName;

    private final JLabel statusLabel = new JLabel("Ready");
    private final JProgressBar loadProgressBar = new JProgressBar(0, 100);
    private final JLabel cameraLocationLabel = new JLabel("X 0  Y 0  Z 0");
    private final JLabel trackLabel = new JLabel("No track loaded");

    private final RenderViewportPanel viewportPanel = new RenderViewportPanel(false);
    private final RenderViewportPanel miniMapPanel = new RenderViewportPanel(true);
    private final SceneBrowserPanel scene = new SceneBrowserPanel(this::sceneSelectionChanged, this::focusOn);
    private final CameraController camera =
            new CameraController(viewportPanel, this::document, this::viewMoved, this::showMoreOfTheMap);
    private final ViewportPresenter presenter = new ViewportPresenter(
            MapRenderers.create(), viewportPanel, miniMapPanel, camera, this::document, scene::selectedObjectIndex,
            this::updateCameraLocationLabel, this::showStatus);
    private final EditorHost host = new Host();
    private final ViewportController tools = new ViewportController(host, viewportPanel);
    private LightingService.Settings lighting = new LightingService.Settings(preferences.lightDark(),
            preferences.lightBright(), preferences.lightAltitudeBias(), preferences.lightShadow());
    private TerrainGenerator.Settings terrainSettings = TerrainGenerator.Settings.DEFAULT;

    private final JButton gridModeButton = new JButton();
    private final JButton perspectiveButton = new JButton("3D");
    private final JButton mapButton = new JButton("Map");
    private final Map<EditorMode, JToggleButton> modeButtons = new EnumMap<>(EditorMode.class);
    private final Map<EditorMode, JPanel> modeSections = new EnumMap<>(EditorMode.class);
    private JPanel sceneSection;
    private JPanel cameraSection;
    private JToggleButton viewToggle;
    private JToggleButton cameraToggle;
    private JMenu recentTracksMenu;
    private MainMenuBuilder.BarItems barItems;
    private HelpWindow help;
    private JCheckBoxMenuItem lockAltitudeMenuItem;
    private JMenuItem undoMenuItem;
    private JMenuItem redoMenuItem;
    private JMenuItem saveMenuItem;

    private record LoadingProgress(String message, int percent) {
    }

    public JTraxxMainWindow(Path initialPath) {
        super(APP_NAME + " v" + APP_VERSION);
        setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent event) {
                exitApplication();
            }
        });
        presenter.setTools(tools);
        preferencesTimer.setRepeats(false);
        setLayout(new BorderLayout());
        setMinimumSize(new Dimension(1280, 860));
        if (appIconImage != null) {
            setIconImage(appIconImage);
        }
        modeButtons.put(EditorMode.TERRAIN, new JToggleButton("Terrain"));
        modeButtons.put(EditorMode.TEXTURES, new JToggleButton("Textures"));
        modeButtons.put(EditorMode.COURSE, new JToggleButton("Course"));
        modeButtons.put(EditorMode.OBJECTS, new JToggleButton("Objects", true));
        modeButtons.put(EditorMode.GROUND_BOXES, new JToggleButton("Ground boxes"));
        modeButtons.forEach((mode, button) -> button.addActionListener(event -> setMode(mode)));

        setJMenuBar(buildMenuBar());
        JToolBar toolBar = buildToolBar();
        Component sidebar = buildSidebar();
        add(toolBar, BorderLayout.NORTH);
        add(viewportPanel, BorderLayout.CENTER);
        add(sidebar, BorderLayout.EAST);
        MainStatusBarPanel statusBar = new MainStatusBarPanel(statusLabel, loadProgressBar, cameraLocationLabel, new JLabel(
                "Keys: A/Z height, </> strafe, arrows move and turn, PgUp/PgDn pitch, Home north, Shift faster"));
        add(statusBar, BorderLayout.SOUTH);
        barItems.show("Tool Bar", toolBar);
        barItems.show("Status Bar", statusBar);
        barItems.show("Side Bar", sidebar);
        miniMapPanel.setMaximumSize(new Dimension(180, 180));
        miniMapPanel.setEmptyMessage("Map");
        miniMapPanel.setMouseHandler(new MapJump());
        bindFunctionKeys();
        camera.onLockChanged(() -> {
            lockAltitudeMenuItem.setSelected(camera.isLocked());
            preferencesTimer.restart();
        });
        applyPreferences();
        refocusAfterButtons(getContentPane());
        pack();
        setLocationRelativeTo(null);
        applyShellFontMatchingMenuBar();
        showSectionsForMode();
        refreshLabels();
        updateEditingUiState();
        if (initialPath != null) {
            openTrack(initialPath, false);
        }
    }

    public static void launch(Path initialPath) {
        SwingUtilities.invokeLater(() -> {
            applySystemLookAndFeel();
            JTraxxMainWindow window = new JTraxxMainWindow(initialPath);
            window.setVisible(true);
            window.viewportPanel.requestFocusInWindow();
        });
    }

    private TrackDocument document() {
        return session.document();
    }

    private void showStatus(String text) {
        statusLabel.setText(text);
    }

    /** What the tools ask of this window. */
    private final class Host implements EditorHost {
        @Override
        public TrackDocument document() {
            return session.document();
        }

        @Override
        public boolean isEditable() {
            return session.isEditable();
        }

        @Override
        public boolean edit(String description, BooleanSupplier change) {
            return JTraxxMainWindow.this.edit(description, change);
        }

        @Override
        public boolean begin(String description) {
            if (!session.begin(description)) {
                showStatus("This track is view-only.");
                return false;
            }
            return true;
        }

        @Override
        public void commit() {
            session.commit();
        }

        @Override
        public ViewportPicker picker() {
            return presenter.picker();
        }

        @Override
        public void redraw() {
            presenter.redraw();
        }

        @Override
        public void sceneChanged() {
            scene.rebuild(session.document());
            presenter.redraw();
        }

        @Override
        public Object selected() {
            return scene.selected();
        }

        @Override
        public void select(Object target) {
            scene.select(target);
        }

        @Override
        public int textureToPaint() {
            int index = chosenTexture();
            if (index < 0) {
                tell("Choose a texture in the Textures window first.");
            }
            return index;
        }

        @Override
        public int chosenTexture() {
            return paintTextureIndex();
        }

        @Override
        public void chooseTexture(int index) {
            choosePaintTexture(session.document().getTextures().get(index).getName());
            showStatus("Selected texture " + paintTextureName);
        }

        @Override
        public void texturesChanged() {
            presenter.contentReplaced();
        }

        @Override
        public Path artFolder() {
            return preferences.artFolder();
        }

        @Override
        public Path modelsFolder() {
            return preferences.modelsFolder();
        }

        @Override
        public void status(String text) {
            showStatus(text);
        }

        @Override
        public void tell(String message) {
            showMessage(message);
        }

        @Override
        public boolean showsCoordinates() {
            return presenter.showsCoordinates();
        }

        @Override
        public JComponent view() {
            return viewportPanel;
        }

        @Override
        public void showTextures() {
            showTextureViewer();
        }

        @Override
        public void showModels() {
            showModelViewer();
        }

        @Override
        public void showPatterns() {
            showPatternsDialog();
        }

        @Override
        public void showProperties() {
            showSelectedProperties();
        }
    }

    /** A double click on the small map takes the eye there. */
    private final class MapJump implements RenderViewportPanel.MouseHandler {
        @Override
        public void moved(Pointer pointer) {
        }

        @Override
        public void pressed(Pointer pointer) {
        }

        @Override
        public void dragged(Pointer pointer, int dx, int dy) {
        }

        @Override
        public void released() {
        }

        @Override
        public void doubleClicked(Pointer pointer) {
            presenter.jumpTo(pointer.x(), pointer.y());
            refocusViewportLater();
        }

        @Override
        public void menuAsked(Pointer pointer, int panelX, int panelY) {
        }
    }

    private JMenuBar buildMenuBar() {
        MainMenuBuilder.Components components = new MainMenuBuilder(this::refocusViewportLater).build(
                new MainMenuBuilder.Actions(
                        () -> newTrack(true),
                        () -> newTrack(false),
                        this::chooseAndOpenTrack,
                        this::reloadTrack,
                        () -> saveTxx(session.saveTarget()),
                        () -> saveTxx(null),
                        this::writePodFile,
                        this::exportCurrentViewport,
                        this::printView,
                        this::exitApplication,
                        this::showTrackComponentsDialog,
                        this::extractModelsAndArt,
                        this::showPreferencesDialog,
                        () -> setMapMode(false),
                        () -> setMapMode(true),
                        this::showTextureViewer,
                        this::showModelViewer,
                        this::showPatternsDialog,
                        this::cycleGrid,
                        () -> presenter.zoomBy(10),
                        () -> presenter.zoomBy(-10),
                        this::resetCamera,
                        this::showTrackSummary,
                        this::changeLighting,
                        this::editWeatherMask,
                        this::generateRandomTerrain,
                        tools.terrain()::copyBitmap,
                        tools.terrain()::pasteBitmap,
                        this::saveLocation,
                        this::returnToLocation,
                        camera::setLocked,
                        () -> showHelp(HelpWindow.FIRST_PAGE),
                        () -> showHelp("keyboard"),
                        this::showAboutDialog,
                        this::cloneSitTrack,
                        this::showTrackStatistics,
                        this::undo,
                        this::redo,
                        this::showPaletteEditor,
                        this::showTextureTransitions));
        recentTracksMenu = components.recentTracksMenu();
        barItems = components.barItems();
        lockAltitudeMenuItem = components.lockAltitudeItem();
        undoMenuItem = components.undoItem();
        redoMenuItem = components.redoItem();
        saveMenuItem = components.saveItem();
        return components.menuBar();
    }

    private JToolBar buildToolBar() {
        perspectiveButton.setEnabled(false);
        gridModeButton.setToolTipText("Wires, textures with wires, or textures alone");
        gridModeButton.setText(presenter.gridName());
        return new MainToolbarBuilder(this::refocusViewportLater).build(
                new MainToolbarBuilder.Controls(
                        perspectiveButton, mapButton, gridModeButton,
                        modeButtons.get(EditorMode.TERRAIN), modeButtons.get(EditorMode.TEXTURES),
                        modeButtons.get(EditorMode.COURSE), modeButtons.get(EditorMode.OBJECTS),
                        modeButtons.get(EditorMode.GROUND_BOXES)),
                new MainToolbarBuilder.Actions(
                        () -> newTrack(true),
                        this::chooseAndOpenTrack,
                        () -> saveTxx(session.saveTarget()),
                        this::showTrackComponentsDialog,
                        this::writePodFile,
                        () -> setMapMode(false),
                        () -> setMapMode(true),
                        this::cycleGrid));
    }

    private Component buildSidebar() {
        SidebarScrollContent sections = new SidebarScrollContent();
        sections.setLayout(new BoxLayout(sections, BoxLayout.Y_AXIS));
        sections.setBorder(BorderFactory.createEmptyBorder(0, 8, 8, 8));
        JPanel viewSection = section("View", presenter.panel(), preferences.sidebarViewExpanded());
        viewToggle = toggleOf(viewSection);
        cameraSection = section("Camera", camera.panel(), preferences.sidebarCameraExpanded());
        cameraToggle = toggleOf(cameraSection);
        sceneSection = section("Scene", scene, true);
        sections.add(viewSection);
        sections.add(cameraSection);
        sections.add(sceneSection);
        Map<EditorMode, String> titles = Map.of(
                EditorMode.TERRAIN, "Terrain", EditorMode.TEXTURES, "Paint",
                EditorMode.COURSE, "Course", EditorMode.GROUND_BOXES, "Ground Boxes");
        for (EditorMode mode : modeButtons.keySet()) {
            if (tools.panel(mode) != null) {
                JPanel section = section(titles.get(mode), tools.panel(mode), true);
                modeSections.put(mode, section);
                sections.add(section);
            }
        }
        JScrollPane scroll = new JScrollPane(sections,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        scroll.getViewport().setBackground(sections.getBackground());
        scroll.setBorder(BorderFactory.createEmptyBorder());
        JPanel sidebar = new JPanel(new BorderLayout(0, 8));
        sidebar.setPreferredSize(new Dimension(260, 720));
        sidebar.add(new MapAreaPanel(trackLabel, miniMapPanel, presenter.gridLabel(), presenter.gridSize()),
                BorderLayout.NORTH);
        sidebar.add(scroll, BorderLayout.CENTER);
        return sidebar;
    }

    private JPanel section(String title, Component body, boolean expanded) {
        JPanel section = new JPanel(new BorderLayout()) {
            @Override
            public Dimension getMaximumSize() {
                return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
            }
        };
        section.setAlignmentX(Component.LEFT_ALIGNMENT);
        section.setBorder(BorderFactory.createEtchedBorder());
        JToggleButton toggle = new JToggleButton(sectionTitle(title, expanded), expanded);
        toggle.setFocusPainted(false);
        toggle.setHorizontalAlignment(SwingConstants.LEFT);
        toggle.addItemListener(event -> {
            body.setVisible(toggle.isSelected());
            toggle.setText(sectionTitle(title, toggle.isSelected()));
            section.revalidate();
            preferencesTimer.restart();
        });
        body.setVisible(expanded);
        section.add(toggle, BorderLayout.NORTH);
        section.add(body, BorderLayout.CENTER);
        return section;
    }

    private static JToggleButton toggleOf(JPanel section) {
        return (JToggleButton) section.getComponent(0);
    }

    private static String sectionTitle(String title, boolean expanded) {
        return (expanded ? "\u25BE " : "\u25B8 ") + title;
    }

    private void bindFunctionKeys() {
        bind(KeyEvent.VK_F1, () -> showHelp(HelpWindow.FIRST_PAGE));
        bind(KeyEvent.VK_F2, this::saveLocation);
        bind(KeyEvent.VK_F3, this::returnToLocation);
        bind(KeyEvent.VK_F4, () -> camera.setLocked(!camera.isLocked()));
        bind(KeyEvent.VK_F5, presenter::toggleCourses);
        bind(KeyEvent.VK_F6, presenter::toggleObjects);
        bind(KeyEvent.VK_F7, presenter::toggleGroundBoxes);
        bind(KeyEvent.VK_F8, presenter::toggleWater);
        bind(KeyEvent.VK_F9, presenter::toggleBackdrop);
    }

    private void bind(int key, Runnable action) {
        String name = "key " + key;
        viewportPanel.getInputMap().put(KeyStroke.getKeyStroke(key, 0), name);
        viewportPanel.getActionMap().put(name, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent event) {
                action.run();
            }
        });
    }

    private void setMode(EditorMode mode) {
        modeButtons.get(mode).setSelected(true);
        if (tools.mode() != mode) {
            scene.select(null);
            tools.setMode(mode);
        }
        showSectionsForMode();
        presenter.redraw();
    }

    private void setMapMode(boolean map) {
        presenter.setMapMode(map);
        tools.setEnabled(!map);
        perspectiveButton.setEnabled(map);
        mapButton.setEnabled(!map);
        modeButtons.values().forEach(button -> button.setEnabled(!map));
        showSectionsForMode();
        refocusViewportLater();
    }

    private void showSectionsForMode() {
        boolean map = presenter.isMapMode();
        cameraSection.setVisible(!map);
        sceneSection.setVisible(!map && tools.mode() != EditorMode.TERRAIN && tools.mode() != EditorMode.TEXTURES);
        modeSections.forEach((mode, section) -> section.setVisible(!map && mode == tools.mode()));
    }

    private void cycleGrid() {
        presenter.cycleGrid();
        gridModeButton.setText(presenter.gridName());
    }

    private void viewMoved() {
        presenter.redraw();
        if (tools != null) {
            tools.hoverAgain();
        }
        preferencesTimer.restart();
    }

    private void showMoreOfTheMap(int cells) {
        presenter.gridSize().setValue(presenter.gridSize().getValue() + cells);
    }

    private void resetCamera() {
        presenter.resetZoom();
        camera.resetToTrack();
    }

    private void saveLocation() {
        camera.saveLocation();
        showStatus("Saved this location (F3 returns to it)");
    }

    private void returnToLocation() {
        showStatus(camera.returnToSavedLocation() ? "Returned to the saved location" : "No location saved yet (F2)");
    }

    private void updateCameraLocationLabel() {
        CameraController.Place eye = camera.place();
        cameraLocationLabel.setText("X " + eye.x() / ViewportDefinition.GRID_CELL_SIZE
                + "  Y " + eye.y() / ViewportDefinition.GRID_CELL_SIZE
                + "  Z " + eye.z() / ViewportPicker.ALTITUDE_SCALE);
    }

    private void changeLighting() {
        edit("Lighting", () -> {
            LightingDialog dialog = new LightingDialog(
                    this, lighting, LightingService.Sun.of(document().getSunVector()));
            if (!dialog.showDialog()) {
                return false;
            }
            lighting = dialog.settings();
            preferencesTimer.restart();
            new LightingService().bake(document(), lighting, dialog.sun());
            trackChanged("Changed the lighting");
            return true;
        });
    }

    private void sceneSelectionChanged() {
        if (tools != null) {
            tools.selectionChanged();
            presenter.redraw();
        }
    }

    /** Looks at something from the scene list, in the mode that edits it. */
    private void focusOn(SceneBrowserPanel.Item item) {
        Object target = item.target();
        EditorMode mode = target instanceof TrackGroundBox ? EditorMode.GROUND_BOXES
                : target instanceof TrackTruck ? EditorMode.COURSE : EditorMode.OBJECTS;
        setMode(mode);
        scene.select(target);
        if (item.position() != null) {
            int[] at = item.position();
            int away = target instanceof TrackBox box
                    ? Math.max(192, Math.min(768, 4 * Math.max(box.getLength(), box.getWidth()))) : 512;
            CameraController.Place eye = camera.place();
            double heading = Math.toRadians(eye.yaw());
            camera.centreMap(at[0], at[1]);
            camera.moveTo(new CameraController.Place(
                    at[0] - (int) (Math.sin(heading) * away), at[1] - (int) (Math.cos(heading) * away),
                    at[2] * ViewportPicker.ALTITUDE_SCALE + away / 2, eye.yaw(), -24));
        }
        refocusViewportLater();
    }

    private int paintTextureIndex() {
        if (document() != null && paintTextureName != null) {
            for (int i = 0; i < document().getTextures().size(); i++) {
                if (paintTextureName.equalsIgnoreCase(document().getTextures().get(i).getName())) {
                    return i;
                }
            }
        }
        return -1;
    }

    private void choosePaintTexture(String name) {
        paintTextureName = name;
        tools.textures().showTextureName(name);
        windows.values().forEach(TrackWindow::trackChanged);
    }

    private void showPreferencesDialog() {
        new PreferencesDialog(this, currentPreferences(), edited -> {
            preferences = edited;
            loader = new TrackDocumentLoader(preferences);
            applyPreferences();
            try {
                preferences.save();
                showStatus("Saved preferences to " + ApplicationPreferences.preferencesPath());
            } catch (IOException e) {
                showMessage("The preferences are in use but could not be saved:\n" + e.getMessage());
            }
        }).setVisible(true);
    }

    private ApplicationPreferences currentPreferences() {
        return presenter.record(preferences, viewToggle.isSelected(), cameraToggle.isSelected(),
                tools.terrain().brushWidth(), tools.terrain().brushHeight(), lighting, patternFile);
    }

    private void applyPreferences() {
        camera.setSpeeds(
                preferences.cameraMoveStep(), preferences.cameraTurnStep(), preferences.cameraAcceleration());
        camera.setLocked(preferences.lockViewAltitude());
        camera.moveTo(new CameraController.Place(preferences.cameraX(), preferences.cameraY(), preferences.cameraZ(),
                preferences.yawDegrees(), preferences.pitchDegrees()));
        tools.terrain().setBrushSize(preferences.terrainBrushWidth(), preferences.terrainBrushHeight());
        presenter.apply(preferences);
        applyAutosaveTimer();
        refreshRecentTracksMenu();
    }

    /** Keeps the view options for the next start. */
    private void storePreferences() {
        storePreferences(currentPreferences());
    }

    private void storePreferences(ApplicationPreferences changed) {
        preferences = changed;
        loader = new TrackDocumentLoader(preferences);
        try {
            preferences.save();
        } catch (IOException e) {
            showStatus("Cannot save the preferences: " + e.getMessage());
        }
    }

    private void applyAutosaveTimer() {
        if (autosaveTimer != null) {
            autosaveTimer.stop();
        }
        autosaveTimer = new Timer(
                60_000 * Math.max(1, Math.min(30, preferences.autosaveIntervalMinutes())), event -> performAutosave());
        if (preferences.autosaveEnabled()) {
            autosaveTimer.start();
        }
    }

    /** Makes {@code document} the open track and forgets everything that referred to the one before. */
    private void openInEditor(TrackDocument document, TrackLoadPolicy policy, Path source, int trackIndex) {
        session.open(document, policy, source);
        currentTrackIndex = trackIndex;
        choosePaintTexture(null);
        tools.trackOpened();
        camera.forgetSavedLocation();
        scene.select(null);
        scene.rebuild(document);
        presenter.contentReplaced();
        resetCamera();
        refreshLabels();
        updateEditingUiState();
    }

    private void applyLoadedTrack(Path path, TrackLoadResult result, int trackIndex, boolean convertToMtm2) {
        if (convertToMtm2) {
            result.document().setTrackOrigin(TrackDocument.TrackOrigin.MTM2);
        }
        openInEditor(result.document(), result.loadPolicy(), path, trackIndex);
        recordRecentTrackPath(path);
    }

    private void newTrack(boolean mtm2) {
        if (confirmDiscardChanges()) {
            openInEditor(fileService.createNewTrack(mtm2),
                    TrackLoadPolicy.editable(TrackLoadPolicy.SourceKind.TXX), null, 0);
            showStatus(mtm2 ? "New track created" : "New MTM1 track created");
        }
    }

    /** A full redraw after a window changed the track. */
    private void trackChanged(String what) {
        presenter.contentReplaced();
        refreshLabels();
        scene.rebuild(document());
        showStatus(what);
        refocusViewportLater();
    }

    private void showSelectedProperties() {
        if (scene.selected() instanceof TrackBox box) {
            browse("Object Properties", () -> {
                if (new ObjectPropertiesDialog(this, document(), box, objectEditService, preferences.soundFolder(),
                        presenter::redraw).showDialog()) {
                    trackChanged("Changed object properties");
                }
            });
        } else if (scene.selected() instanceof TrackTruck truck) {
            browse("Truck Properties", () -> {
                if (new TruckPropertiesDialog(this, truck).showDialog()) {
                    trackChanged("Changed truck properties");
                }
            });
        }
    }

    /** Shows one of the windows that stay open; it is made the first time. */
    private <T extends TrackWindow> void showWindow(Class<T> type, Supplier<T> make) {
        if (document() == null) {
            showMessage("No track is loaded yet.");
            return;
        }
        windows.computeIfAbsent(type, key -> make.get()).open();
    }

    private void showTextureViewer() {
        showWindow(TexturesWindow.class,
                () -> new TexturesWindow(this, host, () -> tools.textures().paintArea()));
    }

    private void showModelViewer() {
        showWindow(ModelsWindow.class, () -> new ModelsWindow(this, host, MapRenderers.createModelPreview()));
    }

    private void showPatternsDialog() {
        Path file = preferences.patternFile() != null
                ? preferences.patternFile() : ApplicationPreferences.dataFolder().resolve("Patterns.txp");
        showWindow(PatternsWindow.class, () -> new PatternsWindow(this, host, file, chosen -> {
            patternFile = chosen;
            preferencesTimer.restart();
        }, tools.textures()::usePattern, tools.textures()::buildPattern));
    }

    private void showTextureTransitions() {
        showWindow(TransitionsWindow.class,
                () -> new TransitionsWindow(this, host, tools.textures()::applyTransition));
    }

    private void showPaletteEditor() {
        browse("Palette", () -> {
            if (new PaletteEditorDialog(this, document(), preferences.artFolder(), session.isEditable()).showDialog()) {
                trackChanged("Changed the palette");
            }
        });
    }

    private void showTrackComponentsDialog() {
        browse("Track Components", () -> {
            if (new TrackComponentsDialog(this, document(), preferences, session.isEditable()).showDialog()) {
                trackChanged("Updated track components");
            }
        });
    }

    private void editWeatherMask() {
        browse("Weather Mask", () -> {
            WeatherMaskDialog dialog =
                    new WeatherMaskDialog(this, document().getWeatherMask(), session.isEditable());
            if (dialog.showDialog()) {
                document().setWeatherMask(dialog.mask());
                showStatus("Updated weather mask");
            }
        });
    }

    private void generateRandomTerrain() {
        edit("Generate Terrain", () -> {
            RandomTerrainDialog dialog = new RandomTerrainDialog(this, terrainSettings);
            if (!dialog.showDialog()) {
                return false;
            }
            terrainSettings = dialog.settings();
            TrackTerrain terrain = document().getTerrain();
            terrain.setRawData(dialog.terrain());
            TrackTerrain.applyBlobInference(terrain, terrain.getClrData(), terrain.getLteData());
            trackChanged("Generated random terrain");
            return true;
        });
    }

    private void refreshLabels() {
        trackLabel.setText(document() == null ? "No track loaded"
                : Objects.toString(document().getTrackName(), "<untitled>")
                        + " (" + TrackRaceTypeUi.displayName(document()) + ")");
        updateWindowTitle();
    }

    private void showMessage(String message) {
        JOptionPane.showMessageDialog(this, message, APP_NAME, JOptionPane.INFORMATION_MESSAGE);
    }

    private void updateEditingUiState() {
        boolean hasTrack = document() != null;
        boolean editable = session.isEditable();
        setButtonEnabledByText("Save", editable && session.policy().canSaveTxx());
        setButtonEnabledByText("Components", hasTrack);
        setButtonEnabledByText("Write POD", editable && session.policy().canWritePod());
        setMenuItemEnabledByText("Save TXX As...", editable && session.policy().canSaveTxx());
        setMenuItemEnabledByText("Track Components...", hasTrack);
        setMenuItemEnabledByText("Write POD File...", editable && session.policy().canWritePod());
        setMenuItemEnabledByText("Weather Mask...", hasTrack);
        setMenuItemEnabledByText("Random Terrain...", editable);
        setMenuItemEnabledByText("Palette...", hasTrack);
        setMenuItemEnabledByText("Texture Transitions...", hasTrack);
        setMenuItemEnabledByText("Paste Terrain Bitmap", editable);
    }

    /** Buttons and boxes of the side bar give the keys back to the view. */
    private void refocusAfterButtons(Component component) {
        if (component instanceof AbstractButton button) {
            button.addActionListener(event -> refocusViewportLater());
        } else if (component instanceof Container container) {
            for (Component child : container.getComponents()) {
                refocusAfterButtons(child);
            }
        }
    }

    private void refreshRecentTracksMenu() {
        if (recentTracksMenu == null) {
            return;
        }
        recentTracksMenu.removeAll();
        List<Path> recents = preferences.recentTrackPaths();
        if (recents.isEmpty()) {
            JMenuItem none = new JMenuItem("(none)");
            none.setEnabled(false);
            recentTracksMenu.add(none);
            return;
        }
        for (Path path : recents) {
            String name = path.getFileName().toString();
            JMenuItem item = new JMenuItem(name);
            item.setToolTipText(path.toString());
            Path toOpen = path;
            item.addActionListener(event -> {
                openRecentTrack(toOpen);
                refocusViewportLater();
            });
            recentTracksMenu.add(item);
        }
    }

    private void openRecentTrack(Path path) {
        if (!Files.isRegularFile(path)) {
            JOptionPane.showMessageDialog(
                    this,
                    "File no longer exists:\n" + path,
                    "Open Track",
                    JOptionPane.WARNING_MESSAGE);
            storePreferences(currentPreferences().withoutRecentTrack(path));
            refreshRecentTracksMenu();
            return;
        }
        openTrack(path, false);
    }

    private void recordRecentTrackPath(Path path) {
        if (path == null) {
            return;
        }
        String lower = path.getFileName().toString().toLowerCase(Locale.ROOT);
        if (!lower.endsWith(".pod") && !lower.endsWith(".txx") && !lower.endsWith(".sit")) {
            return;
        }
        storePreferences(currentPreferences().withRecentTrackLoaded(path));
        refreshRecentTracksMenu();
    }

    private void chooseAndOpenTrack() {
        JFileChooser chooser = new JFileChooser(folderOrNull(session.source() != null ? session.source().getParent() : preferences.podFolder()));
        chooser.setFileFilter(new FileNameExtensionFilter("MTM tracks (*.pod, *.txx, *.sit)", "pod", "txx", "sit"));
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            openTrack(chooser.getSelectedFile().toPath(), false);
        }
    }

    private void cloneSitTrack() {
        Path initialFolder = session.source() != null ? session.source().getParent() : preferences.podFolder();
        CloneTrackDialog dlg = new CloneTrackDialog(this, initialFolder);
        dlg.setVisible(true);
        Path sitPath = dlg.selectedPath();
        if (sitPath == null) {
            return;
        }
        openTrack(sitPath, false, dlg.convertToMtm2());
    }

    /**
     * @param reusePodTrackIndexIfSameFile when true and {@code path} is the same as the loaded source, skip the
     *     multi-track picker and keep {@link #currentTrackIndex} (used by Reload).
     */
    private void openTrack(Path path, boolean reusePodTrackIndexIfSameFile) {
        openTrack(path, reusePodTrackIndexIfSameFile, false);
    }

    private void openTrack(Path path, boolean reusePodTrackIndexIfSameFile, boolean convertToMtm2) {
        if (!confirmDiscardChanges()) {
            return;
        }
        OpenedTrackPod openedPod = null;
        String pathLower = path.getFileName().toString().toLowerCase(Locale.ROOT);
        if (pathLower.endsWith(".pod")) {
            try {
                openedPod = fileService.openPod(path);
            } catch (IOException ex) {
                JOptionPane.showMessageDialog(
                        this,
                        "Failed to read POD:\n" + ex.getMessage(),
                        "Open Track",
                        JOptionPane.ERROR_MESSAGE);
                return;
            }
        }
        final int loadIndex;
        try {
            loadIndex = resolveTrackIndexForOpen(path, reusePodTrackIndexIfSameFile, openedPod);
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(
                    this,
                    "Failed to read POD:\n" + ex.getMessage(),
                    "Open Track",
                    JOptionPane.ERROR_MESSAGE);
            return;
        }
        if (loadIndex < 0) {
            return;
        }

        // The open track stays until the new one has loaded; no input reaches it meanwhile.
        setEnabled(false);
        beginLoadingProgress("Opening " + path.getFileName(), 0);
        final OpenedTrackPod openedPodForWorker = openedPod;
        new SwingWorker<TrackLoadResult, LoadingProgress>() {
            @Override
            protected TrackLoadResult doInBackground() throws Exception {
                publish(new LoadingProgress("Opening " + path.getFileName(), 5));
                return loader.loadWithReport(
                        path,
                        loadIndex,
                        (message, percent) -> publish(new LoadingProgress(message, percent)),
                        openedPodForWorker);
            }

            @Override
            protected void process(java.util.List<LoadingProgress> chunks) {
                if (!chunks.isEmpty()) {
                    LoadingProgress latest = chunks.get(chunks.size() - 1);
                    updateLoadingProgress(latest.message(), latest.percent());
                }
            }

            @Override
            protected void done() {
                setEnabled(true);
                try {
                    TrackLoadResult result = get();
                    updateLoadingProgress("Applying track", 96);
                    applyLoadedTrack(path, result, loadIndex, convertToMtm2);
                    viewportPanel.requestFocusInWindow();
                    finishLoadingProgress("Loaded " + path.getFileName());
                    if (!result.warnings().isEmpty()) {
                        JOptionPane.showMessageDialog(
                                JTraxxMainWindow.this,
                                "Some external assets could not be loaded:\n\n" + String.join("\n", result.warnings()),
                                "Missing TXX assets",
                                JOptionPane.ERROR_MESSAGE);
                    }
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    JOptionPane.showMessageDialog(
                            JTraxxMainWindow.this,
                            "Failed to load track:\n" + Objects.toString(cause.getMessage(), cause.toString()),
                            "Open Track",
                            JOptionPane.ERROR_MESSAGE);
                    failLoadingProgress("Open failed");
                }
            }
        }.execute();
    }

    /**
     * Chooses embedded track index for POD opens. Multiple entries show a picker unless {@code reusePodTrackIndexIfSameFile}
     * and the path matches the already-loaded source (Reload).
     */
    private int resolveTrackIndexForOpen(Path path, boolean reusePodTrackIndexIfSameFile, OpenedTrackPod openedPod)
            throws IOException {
        String lower = path.getFileName().toString().toLowerCase(Locale.ROOT);
        if (!lower.endsWith(".pod")) {
            return 0;
        }
        if (openedPod == null) {
            throw new IllegalStateException("POD must be opened before resolving track index");
        }
        List<PodTrackChoice> choices = fileService.listPodTrackChoices(openedPod);
        if (choices.isEmpty()) {
            throw new IOException("No tracks found in POD archive");
        }
        if (choices.size() == 1) {
            return 0;
        }
        if (reusePodTrackIndexIfSameFile && session.source() != null) {
            try {
                if (Files.isSameFile(path, session.source())
                        && currentTrackIndex >= 0
                        && currentTrackIndex < choices.size()) {
                    return currentTrackIndex;
                }
            } catch (IOException ignored) {
            }
        }
        Integer picked = promptSelectPodSitTrack(choices);
        return picked == null ? -1 : picked;
    }

    private Integer promptSelectPodSitTrack(List<PodTrackChoice> choices) {
        PodTrackChoice[] array = choices.toArray(PodTrackChoice[]::new);
        JList<PodTrackChoice> list = new JList<>(array);
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.setSelectedIndex(0);
        list.setCellRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(
                    JList<?> list, Object value, int index, boolean isSelected, boolean cellHasFocus) {
                super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                if (value instanceof PodTrackChoice c) {
                    setText(c.listLabel());
                }
                return this;
            }
        });
        Font menuFont = UIManager.getFont("Menu.font");
        if (menuFont == null) {
            menuFont = UIManager.getFont("MenuBar.font");
        }
        if (menuFont != null) {
            list.setFont(menuFont);
        }
        JScrollPane scroll = new JScrollPane(list);
        scroll.setPreferredSize(new Dimension(720, 380));

        int option = JOptionPane.showConfirmDialog(
                this,
                scroll,
                "Select level",
                JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE);
        if (option != JOptionPane.OK_OPTION) {
            return null;
        }
        PodTrackChoice selected = list.getSelectedValue();
        return selected != null ? selected.trackIndex() : null;
    }

    private void reloadTrack() {
        if (session.source() == null) {
            showMessage("No track is loaded yet.");
            return;
        }
        openTrack(session.source(), true);
    }

    private void extractModelsAndArt() {
        JFileChooser podChooser = new JFileChooser(folderOrNull(session.source() != null ? session.source().getParent() : preferences.podFolder()));
        podChooser.setFileFilter(new FileNameExtensionFilter("POD archives (*.pod)", "pod"));
        if (session.source() != null && session.source().getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".pod")) {
            podChooser.setSelectedFile(session.source().toFile());
        }
        if (podChooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }

        JFileChooser outputChooser = new JFileChooser(folderOrNull(preferences.podFolder()));
        outputChooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        outputChooser.setDialogTitle("Choose Extraction Folder");
        if (outputChooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }

        Path podPath = podChooser.getSelectedFile().toPath();
        Path outputFolder = outputChooser.getSelectedFile().toPath();
        beginLoadingProgress("Extracting assets from " + podPath.getFileName(), 0);
        new SwingWorker<ExtractionResult, LoadingProgress>() {
            @Override
            protected ExtractionResult doInBackground() throws Exception {
                publish(new LoadingProgress("Reading POD archive", 10));
                ExtractionResult result = fileService.extractModelsAndArt(podPath, outputFolder);
                publish(new LoadingProgress("Writing extracted files", 95));
                return result;
            }

            @Override
            protected void process(java.util.List<LoadingProgress> chunks) {
                if (!chunks.isEmpty()) {
                    LoadingProgress latest = chunks.get(chunks.size() - 1);
                    updateLoadingProgress(latest.message(), latest.percent());
                }
            }

            @Override
            protected void done() {
                try {
                    ExtractionResult result = get();
                    finishLoadingProgress("Extracted " + result.extractedEntries() + " assets");
                    JOptionPane.showMessageDialog(
                            JTraxxMainWindow.this,
                            "Extracted " + result.extractedEntries() + " ART/MODELS entries ("
                                    + result.bytesWritten() + " bytes).\n"
                                    + "Skipped " + result.skippedEntries() + " non-asset entries.\n\n"
                                    + "Output folder:\n" + result.outputFolder(),
                            "Extract Models and Art",
                            JOptionPane.INFORMATION_MESSAGE);
                    viewportPanel.requestFocusInWindow();
                } catch (Exception ex) {
                    failLoadingProgress("Extraction failed");
                    JOptionPane.showMessageDialog(
                            JTraxxMainWindow.this,
                            "Failed to extract assets:\n" + ex.getMessage(),
                            "Extract Models and Art",
                            JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    /** Saves to {@code target}, or asks where when it is null. Returns whether the track was saved. */
    private boolean saveTxx(Path target) {
        if (document() == null) {
            showMessage("Load a track before saving a TXX file.");
            return false;
        }
        if (!session.policy().canSaveTxx()) {
            showMessage("This track is view-only. Tracks opened from a POD cannot be saved.");
            return false;
        }
        Path path = target;
        if (path == null) {
            path = chooseSaveFile("Traxx working file (*.txx)", "txx", "Save TXX");
            if (path == null) {
                return false;
            }
        }
        try {
            fileService.saveTxx(document(), path);
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Save TXX", JOptionPane.ERROR_MESSAGE);
            return false;
        }
        session.markSaved(path);
        currentTrackIndex = 0;
        recordRecentTrackPath(path);
        updateWindowTitle();
        statusLabel.setText("Saved " + path.getFileName());
        return true;
    }

    /** Asks for a file to write, forcing the extension and confirming before one is replaced. */
    private Path chooseSaveFile(String description, String extension, String title) {
        JFileChooser chooser = new JFileChooser(
                folderOrNull(session.source() != null ? session.source().getParent() : preferences.podFolder()));
        String baseName = session.source() != null ? session.source().getFileName().toString() : document().getPrefix();
        int dot = baseName.lastIndexOf('.');
        if (dot > 0) {
            baseName = baseName.substring(0, dot);
        }
        chooser.setSelectedFile(new File(baseName + "." + extension));
        chooser.setFileFilter(new FileNameExtensionFilter(description, extension));
        while (chooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            Path path = chooser.getSelectedFile().toPath();
            if (!path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith("." + extension)) {
                path = path.resolveSibling(path.getFileName() + "." + extension);
            }
            if (!Files.exists(path) || JOptionPane.showConfirmDialog(
                    this,
                    path.getFileName() + " already exists.\nDo you want to replace it?",
                    title,
                    JOptionPane.YES_NO_OPTION,
                    JOptionPane.WARNING_MESSAGE) == JOptionPane.YES_OPTION) {
                return path;
            }
        }
        return null;
    }

    /** Offers to save a modified track. Returns false when the user wants to stay with it. */
    private boolean confirmDiscardChanges() {
        if (!session.isModified()) {
            return true;
        }
        int choice = JOptionPane.showConfirmDialog(
                this,
                "Save changes to " + Objects.toString(document().getTrackName(), "this track") + "?",
                "JTraxx",
                JOptionPane.YES_NO_CANCEL_OPTION,
                JOptionPane.WARNING_MESSAGE);
        return choice == JOptionPane.NO_OPTION
                || (choice == JOptionPane.YES_OPTION && saveTxx(session.saveTarget()));
    }

    private void exitApplication() {
        if (confirmDiscardChanges()) {
            dispose();
            System.exit(0);
        }
    }

    private void writePodFile() {
        if (document() == null) {
            showMessage("Load a track before writing a POD file.");
            return;
        }
        if (!session.policy().canWritePod()) {
            showMessage("This track is view-only. POD-loaded tracks cannot be rewritten.");
            return;
        }
        List<String> missing = TrackIntegrity.check(document());
        if (!missing.isEmpty() && !confirmIncompleteTrack(missing)) {
            return;
        }
        Path path = chooseSaveFile("POD archive (*.pod)", "pod", "Write POD File");
        if (path == null) {
            return;
        }
        try {
            // A TXX track's textures live in the ART folder; one opened from a POD carries its own.
            Path artFolder = session.policy().sourceKind() == TrackLoadPolicy.SourceKind.TXX ? preferences.artFolder() : null;
            List<String> problems = fileService.writePod(document(), path, artFolder);
            statusLabel.setText("Wrote " + path.getFileName());
            if (!problems.isEmpty()) {
                JOptionPane.showMessageDialog(
                        this,
                        "The POD was written, but:\n\n" + String.join("\n", problems.subList(0, Math.min(20, problems.size())))
                                + (problems.size() > 20 ? "\n(" + (problems.size() - 20) + " more)" : ""),
                        "Write POD File",
                        JOptionPane.WARNING_MESSAGE);
            }
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Write POD File", JOptionPane.ERROR_MESSAGE);
        }
    }

    /** Lists what the track lacks. Returns true to write the POD anyway. */
    private boolean confirmIncompleteTrack(List<String> missing) {
        JTextArea list = new JTextArea(String.join("\n", missing), 16, 48);
        list.setEditable(false);
        list.setCaretPosition(0);
        JPanel panel = new JPanel(new BorderLayout(0, 8));
        panel.add(new JLabel("The track is not complete. The game may refuse it or stop while loading it."), BorderLayout.NORTH);
        panel.add(new JScrollPane(list), BorderLayout.CENTER);
        String[] options = {"Write Anyway", "Cancel"};
        return JOptionPane.showOptionDialog(
                this, panel, "Incomplete Track", JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null, options, options[1]) == 0;
    }

    private void exportCurrentViewport() {
        if (document() == null) {
            showMessage("Load a track before exporting the viewport.");
            return;
        }
        JFileChooser chooser = new JFileChooser(folderOrNull(session.source() != null ? session.source().getParent() : preferences.podFolder()));
        chooser.setSelectedFile(new File((session.source() != null ? session.source().getFileName().toString() : "viewport") + ".png"));
        chooser.setFileFilter(new FileNameExtensionFilter("PNG image", "png"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }

        try {
            RenderFrame frame = presenter.render();
            javax.imageio.ImageIO.write(toImage(frame), "png", chooser.getSelectedFile());
            statusLabel.setText("Exported " + chooser.getSelectedFile().getName());
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Export View PNG", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void showTrackSummary() {
        if (document() == null) {
            showMessage("No track is loaded yet.");
            return;
        }
        JTextArea area = new JTextArea(TrackSummary.text(document(), session.source()));
        area.setEditable(false);
        area.setRows(22);
        area.setColumns(52);
        area.setFont(UIManager.getFont("Label.font"));
        area.setCaretPosition(0);
        JScrollPane scroll = new JScrollPane(area);

        JDialog dialog = new JDialog(this, "Track Summary", true);
        dialog.setLayout(new BorderLayout(8, 8));
        dialog.add(scroll, BorderLayout.CENTER);
        JPanel south = new JPanel();
        JButton close = new JButton("Close");
        close.addActionListener(event -> {
            dialog.dispose();
            refocusViewportLater();
        });
        south.add(close);
        dialog.add(south, BorderLayout.SOUTH);
        dialog.pack();
        dialog.setLocationRelativeTo(this);
        dialog.setVisible(true);
    }

    private void showTrackStatistics() {
        if (document() == null) {
            showMessage("No track is loaded yet.");
            return;
        }
        new TrackStatisticsDialog(this, document()).setVisible(true);
    }

    /** Runs {@code change} as one undoable edit, or says why it cannot. */
    private void edit(String description, Runnable change) {
        edit(description, () -> {
            change.run();
            return true;
        });
    }

    private boolean edit(String description, BooleanSupplier change) {
        if (document() == null) {
            showMessage("No track is loaded yet.");
            return false;
        }
        if (!session.isEditable()) {
            statusLabel.setText("This track is view-only.");
            return false;
        }
        return session.edit(description, change);
    }

    /** Opens a window that shows the track; what it changes is one edit, and is undone on a view-only track. */
    private void browse(String description, Runnable window) {
        if (document() == null) {
            showMessage("No track is loaded yet.");
            return;
        }
        session.browse(description, window);
    }

    private void undo() {
        String what = session.undoDescription();
        if (session.canUndo()) {
            session.undo();
            statusLabel.setText("Undid: " + what);
        }
    }

    private void updateHistoryUiState() {
        if (undoMenuItem != null) {
            undoMenuItem.setEnabled(session.canUndo());
            undoMenuItem.setText(session.canUndo() ? "Undo " + session.undoDescription() : "Undo");
            redoMenuItem.setEnabled(session.canRedo());
            redoMenuItem.setText(session.canRedo() ? "Redo " + session.redoDescription() : "Redo");
        }
        if (saveMenuItem != null) {
            saveMenuItem.setEnabled(session.isEditable());
        }
        updateWindowTitle();
    }

    private void redo() {
        String what = session.redoDescription();
        if (session.canRedo()) {
            session.redo();
            statusLabel.setText("Redid: " + what);
        }
    }

    private void showAboutDialog() {
        JPanel panel = new JPanel(new BorderLayout(12, 0));
        panel.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        JLabel iconLabel = new JLabel();
        if (appIconImage != null) {
            iconLabel.setIcon(UiImageSupport.scaledIcon(appIconImage, 96, 96));
        }
        panel.add(iconLabel, BorderLayout.WEST);

        JTextArea aboutText = new JTextArea(String.format(
                "%s BETA v%s (December 29 2026) by Kmaster%nBased on the work of Traxx team%n(c)1997 SoftParts%n(c)2005 Richard Borchard III%nwww.mtm2.com%n",
                APP_NAME,
                APP_VERSION));
        aboutText.setEditable(false);
        aboutText.setOpaque(false);
        aboutText.setFont(UIManager.getFont("Label.font"));
        panel.add(aboutText, BorderLayout.CENTER);

        JOptionPane.showMessageDialog(this, panel, "About JTraxx", JOptionPane.INFORMATION_MESSAGE);
    }

    private void showHelp(String page) {
        if (help == null) {
            help = new HelpWindow(this);
        }
        help.open(page);
    }

    private void printView() {
        if (document() == null) {
            showMessage("No track is loaded yet.");
            return;
        }
        PrinterJob job = PrinterJob.getPrinterJob();
        job.setJobName(APP_NAME + " " + trackLabel.getText());
        job.setPrintable(new PicturePrinter(toImage(presenter.render())), PicturePrinter.landscape(job));
        if (!job.printDialog()) {
            return;
        }
        try {
            job.print();
            showStatus("Sent the view to the printer");
        } catch (PrinterException e) {
            showMessage("The view could not be printed:\n" + e.getMessage());
        }
    }

    private void updateWindowTitle() {
        if (document() == null) {
            setTitle("JTraxx");
            return;
        }
        String origin = switch (document().getTrackOrigin()) {
            case CPR -> "CPR";
            case MTM2 -> "MTM2";
            case MTM1 -> "MTM1";
            case TERMINAL_VELOCITY -> "TV / Fury³";
            case HELLBENDER -> "Hellbender";
            case UNKNOWN -> "Unknown";
        };
        Path file = session.source();
        setTitle((session.isModified() ? "*" : "")
                + Objects.toString(document().getTrackName(), "<untitled>") + " (" + origin + ")"
                + (file != null ? " - " + file.getFileName() : "")
                + (session.isEditable() ? "" : " [view only]") + " - JTraxx");
    }

    private BufferedImage toImage(RenderFrame frame) {
        BufferedImage image = new BufferedImage(frame.pixelWidth(), frame.pixelHeight(), BufferedImage.TYPE_INT_ARGB);
        image.setRGB(0, 0, frame.pixelWidth(), frame.pixelHeight(), frame.argbPixels(), 0, frame.pixelWidth());
        return image;
    }

    private void beginLoadingProgress(String message, int percent) {
        loadProgressBar.setVisible(true);
        updateLoadingProgress(message, percent);
    }

    private void updateLoadingProgress(String message, int percent) {
        statusLabel.setText(message);
        loadProgressBar.setValue(percent);
        loadProgressBar.setString(percent + "%");
    }

    private void finishLoadingProgress(String message) {
        updateLoadingProgress(message, 100);
        loadProgressBar.setVisible(false);
    }

    private void failLoadingProgress(String message) {
        statusLabel.setText(message);
        loadProgressBar.setVisible(false);
    }

    private static File folderOrNull(Path path) {
        return path != null ? path.toFile() : null;
    }

    private void performAutosave() {
        Path target = session.autosaveTarget(preferences.autosaveKeepOriginal(), ApplicationPreferences.dataFolder().resolve("autosave"));
        if (target == null) {
            return;
        }
        try {
            Files.createDirectories(target.toAbsolutePath().getParent());
            fileService.saveTxx(document(), target);
            statusLabel.setText("Autosaved to " + target);
        } catch (IOException ex) {
            statusLabel.setText("Autosave failed: " + ex.getMessage());
        }
    }

    private void setButtonEnabledByText(String text, boolean enabled) {
        setButtonEnabledByText(this, text, enabled);
    }

    private void setButtonEnabledByText(Component component, String text, boolean enabled) {
        if (component instanceof JButton button && text.equals(button.getText())) {
            button.setEnabled(enabled);
        }
        if (component instanceof Container container) {
            for (Component child : container.getComponents()) {
                setButtonEnabledByText(child, text, enabled);
            }
        }
    }

    private void setMenuItemEnabledByText(String text, boolean enabled) {
        JMenuBar menuBar = getJMenuBar();
        if (menuBar == null) {
            return;
        }
        for (int i = 0; i < menuBar.getMenuCount(); i++) {
            JMenu menu = menuBar.getMenu(i);
            if (menu != null) {
                setMenuItemEnabledByText(menu, text, enabled);
            }
        }
    }

    private void setMenuItemEnabledByText(JMenu menu, String text, boolean enabled) {
        for (Component component : menu.getMenuComponents()) {
            if (component instanceof JMenuItem item && text.equals(item.getText())) {
                item.setEnabled(enabled);
            }
            if (component instanceof JMenu subMenu) {
                setMenuItemEnabledByText(subMenu, text, enabled);
            }
        }
    }

    private void refocusViewportLater() {
        SwingUtilities.invokeLater(() -> {
            if (viewportPanel.isDisplayable()) {
                viewportPanel.requestFocusInWindow();
            }
        });
    }

    private static void applySystemLookAndFeel() {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
            // Default look and feel is acceptable for the first shell.
        }
        applyMenuFontGlobally();
    }

    private static void applyMenuFontGlobally() {
        Font menuFont = UIManager.getFont("Menu.font");
        if (menuFont == null) {
            menuFont = UIManager.getFont("MenuBar.font");
        }
        if (menuFont == null) {
            return;
        }
        String[] keys = {
            "Button.font", "CheckBox.font", "CheckBoxMenuItem.font",
            "ComboBox.font", "EditorPane.font", "FormattedTextField.font",
            "Label.font", "List.font", "Menu.font", "MenuBar.font",
            "MenuItem.font", "OptionPane.buttonFont", "OptionPane.messageFont",
            "Panel.font", "PasswordField.font", "PopupMenu.font",
            "ProgressBar.font", "RadioButton.font", "RadioButtonMenuItem.font",
            "ScrollPane.font", "Slider.font", "Spinner.font",
            "TabbedPane.font", "Table.font", "TableHeader.font",
            "TextArea.font", "TextField.font", "TextPane.font",
            "TitledBorder.font", "ToggleButton.font", "ToolBar.font",
            "ToolTip.font", "Tree.font"
        };
        for (String key : keys) {
            UIManager.getDefaults().put(key, menuFont);
        }
    }

    /**
     * Keeps toolbar, sidebar, viewport chrome, and status text aligned with the menu bar size.
     * On Windows the menubar often uses the OS caption font while other controls inherit a larger UI font.
     */
    private void applyShellFontMatchingMenuBar() {
        Font base = UIManager.getFont("Menu.font");
        if (base == null) {
            base = UIManager.getFont("MenuBar.font");
        }
        if (base == null && getJMenuBar() != null) {
            base = getJMenuBar().getFont();
        }
        if (base == null) {
            return;
        }
        Container content = getContentPane();
        for (int i = 0; i < content.getComponentCount(); i++) {
            applyFontTree(content.getComponent(i), base);
        }
        trackLabel.setFont(base.deriveFont(Font.BOLD));
    }

    private static void applyFontTree(Component c, Font font) {
        if (c instanceof JComponent jc) {
            jc.setFont(font);
        } else {
            c.setFont(font);
        }
        if (c instanceof Container container) {
            for (Component child : container.getComponents()) {
                applyFontTree(child, font);
            }
        }
    }

    /**
     * Fills the scroll viewport width so accordion sections align with the vertical scrollbar
     * instead of leaving a blank strip when content is narrower than the viewport.
     */
    private static final class SidebarScrollContent extends JPanel implements Scrollable {
        SidebarScrollContent() {
            super(new GridBagLayout());
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) {
            return 16;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) {
            return orientation == javax.swing.SwingConstants.VERTICAL ? visibleRect.height : visibleRect.width;
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return false;
        }
    }
}
