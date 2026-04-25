package com.mtm2.jtraxx.ui;

import com.mtm2.jtraxx.app.TrackDocumentLoader;
import com.mtm2.jtraxx.app.TrackLoadResult;
import com.mtm2.jtraxx.app.TrackViewSupport;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.render.api.RenderFrame;
import com.mtm2.jtraxx.render.api.ViewportDefinition;
import com.mtm2.jtraxx.render.software.SoftwareMapRenderer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Objects;
import javax.swing.AbstractAction;
import javax.swing.ActionMap;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.DefaultListModel;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JList;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JSlider;
import javax.swing.JSpinner;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.JToolBar;
import javax.swing.KeyStroke;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
import javax.swing.JTextArea;
import javax.swing.UIManager;
import javax.swing.WindowConstants;
import javax.swing.SwingWorker;
import javax.swing.event.ChangeListener;
import javax.swing.filechooser.FileNameExtensionFilter;

/**
 * Desktop shell for JTraxx
 */
public final class JTraxxMainWindow extends JFrame {
    /** Fallback render size when the viewport panel has not been laid out yet. */
    private static final int DEFAULT_VIEWPORT_WIDTH = 1024;
    private static final int DEFAULT_VIEWPORT_HEIGHT = 768;
    private final TrackDocumentLoader loader = new TrackDocumentLoader();
    private final SoftwareMapRenderer renderer = new SoftwareMapRenderer();
    private final BufferedImage appIconImage = UiImageSupport.loadAppIcon();

    private final RenderViewportPanel viewportPanel = new RenderViewportPanel(false);
    private final RenderViewportPanel miniMapPanel = new RenderViewportPanel(true);
    private final JLabel statusLabel = new JLabel("Ready");
    private final JProgressBar loadProgressBar = new JProgressBar(0, 100);
    private final JLabel cameraLocationLabel = new JLabel("X 0  Y 0  Z 0");
    private final JLabel controlsLabel = new JLabel(
            "Keys: A/Z height, </> strafe, Arrows move/turn, Page Up/Page Down pitch, Home north");
    private final JLabel trackLabel = new JLabel("No track loaded");
    private final JLabel countsLabel = new JLabel("");
    private final JButton gridModeButton = new JButton();
    private final JCheckBox showCoursesCheckBox = new JCheckBox("Courses", true);
    private final JCheckBox alwaysShowMainCourseCheckBox = new JCheckBox("Always show main", true);
    private final JCheckBox showObjectsCheckBox = new JCheckBox("Objects", true);
    private final JCheckBox showGroundBoxesCheckBox = new JCheckBox("Ground boxes", true);
    private final JCheckBox showModelGridCheckBox = new JCheckBox("Model grid", true);
    private final JCheckBox showGroundBoxGridCheckBox = new JCheckBox("Ground box grid", true);
    private final JCheckBox showColliderBoxesCheckBox = new JCheckBox("Collider boxes (purple)", true);
    private final JCheckBox showWaterCheckBox = new JCheckBox("Water", true);
    private boolean showSelectionText = true;
    private boolean showBackdrop = true;
    private final JSlider visibleGridSlider = new JSlider(8, 128, 64);
    private final JLabel visibleGridLabel = new JLabel("Grid size 64");
    private final JSlider zoomSlider = new JSlider(60, 240, 60);
    private final JLabel zoomValueLabel = new JLabel("60%");
    private final JSpinner cameraXSpinner = new JSpinner(new SpinnerNumberModel(8192, 0, 16384, 32));
    private final JSpinner cameraYSpinner = new JSpinner(new SpinnerNumberModel(8192, 0, 16384, 32));
    private final JSpinner cameraZSpinner = new JSpinner(new SpinnerNumberModel(1800, 64, 8192, 32));
    private final JSpinner yawSpinner = new JSpinner(new SpinnerNumberModel(35.0, -360.0, 360.0, 1.0));
    private final JSpinner pitchSpinner = new JSpinner(new SpinnerNumberModel(-24.0, -89.0, 10.0, 1.0));
    private final JToggleButton perspectiveModeButton = new JToggleButton("3D", true);
    private final JToggleButton topDownModeButton = new JToggleButton("Map");
    private final JToggleButton terrainModeButton = new JToggleButton("Terrain");
    private final JToggleButton texturesModeButton = new JToggleButton("Textures");
    private final JToggleButton courseModeButton = new JToggleButton("Course");
    private final JToggleButton objectsModeButton = new JToggleButton("Objects", true);
    private final JToggleButton groundBoxesModeButton = new JToggleButton("Ground boxes");
    private final LightingDialog lightingDialog = new LightingDialog(this);
    private final DefaultListModel<SceneItem> sceneListModel = new DefaultListModel<>();
    private final JList<SceneItem> sceneList = new JList<>(sceneListModel);
    private final JTextArea inspectorArea = new JTextArea(10, 20);
    private final JPanel propertiesEditorPanel = new JPanel(new BorderLayout());
    private final JButton focusSelectionButton = new JButton("Focus Selected");
    private final JLabel cameraAltitudeLabel = new JLabel("Altitude free");
    private final ButtonGroup courseButtonGroup = new ButtonGroup();
    private final JPanel courseSelectionPanel = new JPanel();
    private JPanel courseSection;
    private JPanel sceneSection;
    private JPanel propertiesSection;
    private SavedLocation savedLocation;
    private boolean lockViewAltitude;

    private TrackDocument currentDocument;
    private Path currentSource;
    private int currentTrackIndex;
    private Integer topDownCenterX;
    private Integer topDownCenterY;
    private ViewportDefinition.TerrainDisplayMode terrainDisplayMode = ViewportDefinition.TerrainDisplayMode.GRID_ONLY;
    private int selectedCourseIndex;
    private ViewportDefinition.WaterRenderStyle waterRenderStyle = ViewportDefinition.WaterRenderStyle.TEXTURED_TINT;
    private ViewportDefinition.TerrainGridExtentMode terrainGridExtentMode = ViewportDefinition.TerrainGridExtentMode.SQUARE_WORLD_AABB;
    private float displayGamma = 1.0f;
    private boolean viewportResizeRerenderPending;

    public JTraxxMainWindow(Path initialPath) {
        super("JTraxx v0.5.5");
        setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        setLayout(new BorderLayout());
        setMinimumSize(new Dimension(1280, 860));
        if (appIconImage != null) {
            setIconImage(appIconImage);
        }

        setJMenuBar(buildMenuBar());
        add(buildToolBar(), BorderLayout.NORTH);
        add(buildContent(), BorderLayout.CENTER);
        add(buildStatusBar(), BorderLayout.SOUTH);

        pack();
        setLocationRelativeTo(null);

        miniMapPanel.setPreferredSize(new Dimension(180, 180));
        miniMapPanel.setMinimumSize(new Dimension(180, 180));
        miniMapPanel.setMaximumSize(new Dimension(180, 180));
        miniMapPanel.setEmptyMessage("Map");
        updateGridModeButtonText();
        updateVisibleGridLabel();
        updateZoomValueLabels();
        bindRenderListeners();
        bindViewportKeyboardControls();
        viewportPanel.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                if (currentDocument == null || viewportResizeRerenderPending) {
                    return;
                }
                viewportResizeRerenderPending = true;
                SwingUtilities.invokeLater(() -> {
                    viewportResizeRerenderPending = false;
                    rerender();
                });
            }
        });
        updateModePanelsVisibility();

        if (initialPath != null) {
            openTrack(initialPath);
        } else {
            refreshLabels();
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

    private JMenuBar buildMenuBar() {
        JMenuBar menuBar = new JMenuBar();

        JMenu file = new JMenu("File");
        file.add(menuItem("Open Track...", event -> chooseAndOpenTrack()));
        file.add(menuItem("Reload Track", event -> reloadTrack()));
        file.add(menuItem("Export View PNG...", event -> exportCurrentViewport()));
        file.addSeparator();
        file.add(menuItem("Exit", event -> dispose()));

        JMenu edit = new JMenu("Edit");
        edit.add(menuItem("Track Components...", event -> showTrackComponentsDialog()));
        edit.addSeparator();
        edit.add(menuItem("Preferences...", event -> showPreferencesDialog()));

        JMenu view = new JMenu("View");
        view.add(menuItem("Perspective View (3D)", event -> setProjectionMode(true)));
        view.add(menuItem("Top Down View (Map)", event -> setProjectionMode(false)));
        view.addSeparator();
        view.add(menuItem("Cycle Grid", event -> cycleTerrainDisplayMode()));
        view.add(menuItem("Zoom In", event -> adjustZoom(10)));
        view.add(menuItem("Zoom Out", event -> adjustZoom(-10)));
        view.add(menuItem("Reset Camera", event -> resetCameraToTrack()));
        view.addSeparator();
        view.add(menuItem("Track Summary", event -> showTrackSummary()));
        JMenu special = new JMenu("Special");
        special.add(menuItem("Lighting...", event -> lightingDialog.setVisible(true)));

        JMenu navigation = new JMenu("Navigation");
        navigation.add(menuItem("Save Location", event -> saveCurrentLocation()));
        navigation.add(menuItem("Return To Location", event -> returnToSavedLocation()));
        JCheckBoxMenuItem lockAltitudeItem = new JCheckBoxMenuItem("Lock View Altitude");
        lockAltitudeItem.addActionListener(event -> lockViewAltitude = lockAltitudeItem.isSelected());
        navigation.add(lockAltitudeItem);

        JMenu help = new JMenu("Help");
        help.add(menuItem("About JTraxx", event -> showAboutDialog()));

        menuBar.add(file);
        menuBar.add(edit);
        menuBar.add(view);
        menuBar.add(special);
        menuBar.add(navigation);
        menuBar.add(help);
        return menuBar;
    }

    private JToolBar buildToolBar() {
        JToolBar toolBar = new JToolBar();
        toolBar.setFloatable(false);
        toolBar.add(toolButton("Open", event -> chooseAndOpenTrack()));
        toolBar.add(toolButton("Reload", event -> reloadTrack()));
        toolBar.addSeparator();
        toolBar.add(toolButton("3D", event -> setProjectionMode(true)));
        toolBar.add(toolButton("Map", event -> setProjectionMode(false)));
        toolBar.addSeparator();
        gridModeButton.setFocusable(false);
        gridModeButton.addActionListener(event -> cycleTerrainDisplayMode());
        toolBar.add(gridModeButton);
        toolBar.addSeparator();
        ButtonGroup modeGroup = new ButtonGroup();
        modeGroup.add(terrainModeButton);
        modeGroup.add(texturesModeButton);
        modeGroup.add(courseModeButton);
        modeGroup.add(objectsModeButton);
        modeGroup.add(groundBoxesModeButton);
        toolBar.add(modeToolbarButton(terrainModeButton));
        toolBar.add(modeToolbarButton(texturesModeButton));
        toolBar.add(modeToolbarButton(courseModeButton));
        toolBar.add(modeToolbarButton(objectsModeButton));
        toolBar.add(modeToolbarButton(groundBoxesModeButton));
        return toolBar;
    }

    private Component buildContent() {
        JPanel root = new JPanel(new BorderLayout());
        root.add(viewportPanel, BorderLayout.CENTER);
        root.add(buildSidebar(), BorderLayout.EAST);
        return root;
    }

    private Component buildSidebar() {
        JPanel root = new JPanel(new BorderLayout(0, 8));
        root.setPreferredSize(new Dimension(240, 720));
        root.add(buildMapArea(), BorderLayout.NORTH);

        JPanel sidebar = new JPanel();
        sidebar.setLayout(new BoxLayout(sidebar, BoxLayout.Y_AXIS));
        sidebar.setBorder(BorderFactory.createEmptyBorder(0, 8, 8, 8));

        sceneSection = collapsibleSection("Scene", buildScenePanel(), false);
        sidebar.add(sceneSection);
        sidebar.add(Box.createVerticalStrut(8));
        propertiesSection = collapsibleSection("Object Properties", buildInspectorPanel(), false);
        sidebar.add(propertiesSection);
        sidebar.add(Box.createVerticalStrut(8));
        courseSection = collapsibleSection("Course", buildCoursePanel(), true);
        sidebar.add(courseSection);
        sidebar.add(Box.createVerticalStrut(8));
        sidebar.add(collapsibleSection("View", buildViewPanel(), true));
        sidebar.add(Box.createVerticalStrut(8));
        sidebar.add(collapsibleSection("Camera", buildCameraPanel(), false));
        sidebar.add(Box.createVerticalGlue());
        JScrollPane scrollPane = new JScrollPane(
                sidebar,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scrollPane.getVerticalScrollBar().setUnitIncrement(16);
        root.add(scrollPane, BorderLayout.CENTER);
        return root;
    }

    private JPanel buildMapArea() {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBorder(BorderFactory.createEmptyBorder(8, 8, 0, 8));
        trackLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        trackLabel.setFont(trackLabel.getFont().deriveFont(Font.BOLD));
        countsLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        miniMapPanel.setAlignmentX(Component.CENTER_ALIGNMENT);
        visibleGridLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        visibleGridSlider.setAlignmentX(Component.CENTER_ALIGNMENT);
        visibleGridSlider.setMaximumSize(new Dimension(180, visibleGridSlider.getPreferredSize().height));
        panel.add(trackLabel);
        panel.add(Box.createVerticalStrut(4));
        panel.add(miniMapPanel);
        panel.add(Box.createVerticalStrut(8));
        panel.add(visibleGridLabel);
        panel.add(visibleGridSlider);
        return panel;
    }

    private JPanel buildScenePanel() {
        JPanel panel = new JPanel(new BorderLayout(6, 6));
        sceneList.setVisibleRowCount(10);
        sceneList.addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting()) {
                updateInspector();
                rerender();
            }
        });
        panel.add(new JScrollPane(sceneList), BorderLayout.CENTER);
        focusSelectionButton.addActionListener(event -> focusSelectedSceneItem());
        panel.add(focusSelectionButton, BorderLayout.SOUTH);
        return panel;
    }

    private JPanel buildInspectorPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        inspectorArea.setEditable(false);
        inspectorArea.setLineWrap(true);
        inspectorArea.setWrapStyleWord(true);
        inspectorArea.setRows(5);
        inspectorArea.setText("Select an item in the scene list to inspect it.");
        JScrollPane summaryScroll = new JScrollPane(inspectorArea);
        summaryScroll.setPreferredSize(new Dimension(200, 110));
        panel.add(summaryScroll, BorderLayout.NORTH);
        propertiesEditorPanel.add(new JLabel("No editable object selected."), BorderLayout.NORTH);
        panel.add(propertiesEditorPanel, BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildViewPanel() {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        JLabel zoomLabel = new JLabel("Zoom");
        zoomValueLabel.setText(zoomSlider.getValue() + "%");
        zoomLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        zoomValueLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        zoomSlider.setAlignmentX(Component.LEFT_ALIGNMENT);
        zoomSlider.setMaximumSize(new Dimension(180, zoomSlider.getPreferredSize().height));
        showCoursesCheckBox.setAlignmentX(Component.LEFT_ALIGNMENT);
        showObjectsCheckBox.setAlignmentX(Component.LEFT_ALIGNMENT);
        showGroundBoxesCheckBox.setAlignmentX(Component.LEFT_ALIGNMENT);
        showModelGridCheckBox.setAlignmentX(Component.LEFT_ALIGNMENT);
        showGroundBoxGridCheckBox.setAlignmentX(Component.LEFT_ALIGNMENT);
        showColliderBoxesCheckBox.setAlignmentX(Component.LEFT_ALIGNMENT);
        showWaterCheckBox.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(zoomLabel);
        panel.add(zoomSlider);
        panel.add(zoomValueLabel);
        panel.add(Box.createVerticalStrut(6));
        panel.add(showCoursesCheckBox);
        panel.add(showObjectsCheckBox);
        panel.add(showGroundBoxesCheckBox);
        panel.add(showModelGridCheckBox);
        panel.add(showGroundBoxGridCheckBox);
        panel.add(showColliderBoxesCheckBox);
        panel.add(showWaterCheckBox);
        return panel;
    }

    private JPanel buildCoursePanel() {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        courseSelectionPanel.setLayout(new BoxLayout(courseSelectionPanel, BoxLayout.Y_AXIS));
        courseSelectionPanel.setAlignmentX(Component.LEFT_ALIGNMENT);
        alwaysShowMainCourseCheckBox.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(courseSelectionPanel);
        panel.add(Box.createVerticalStrut(6));
        panel.add(alwaysShowMainCourseCheckBox);
        rebuildCoursePanel();
        return panel;
    }

    private JPanel buildCameraPanel() {
        JPanel panel = new JPanel(new GridLayout(0, 2, 6, 6));
        panel.add(new JLabel("Camera X"));
        panel.add(cameraXSpinner);
        panel.add(new JLabel("Camera Y"));
        panel.add(cameraYSpinner);
        panel.add(new JLabel("Camera Z"));
        panel.add(cameraZSpinner);
        panel.add(new JLabel("Yaw"));
        panel.add(yawSpinner);
        panel.add(new JLabel("Pitch"));
        panel.add(pitchSpinner);
        JButton reset = new JButton("Reset");
        reset.addActionListener(event -> resetCameraToTrack());
        panel.add(reset);
        updateAltitudeLockLabel();
        panel.add(cameraAltitudeLabel);
        return panel;
    }

    private Component buildStatusBar() {
        JPanel status = new JPanel(new BorderLayout());
        status.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, UIManager.getColor("Separator.foreground")),
                BorderFactory.createEmptyBorder(4, 8, 4, 8)));
        JPanel left = new JPanel(new BorderLayout(8, 0));
        left.setOpaque(false);
        loadProgressBar.setStringPainted(true);
        loadProgressBar.setVisible(false);
        loadProgressBar.setValue(0);
        loadProgressBar.setPreferredSize(new Dimension(150, loadProgressBar.getPreferredSize().height));
        left.add(statusLabel, BorderLayout.WEST);
        left.add(loadProgressBar, BorderLayout.CENTER);
        status.add(left, BorderLayout.WEST);
        cameraLocationLabel.setBorder(BorderFactory.createEmptyBorder(0, 24, 0, 0));
        status.add(cameraLocationLabel, BorderLayout.CENTER);
        status.add(controlsLabel, BorderLayout.EAST);
        return status;
    }

    private JPanel collapsibleSection(String title, Component body, boolean expanded) {
        JPanel section = new JPanel(new BorderLayout());
        section.setBorder(BorderFactory.createEtchedBorder());

        JToggleButton toggle = new JToggleButton();
        toggle.setSelected(expanded);
        toggle.setFocusPainted(false);
        toggle.setHorizontalAlignment(javax.swing.SwingConstants.LEFT);
        toggle.setText(collapsibleTitle(title, expanded));
        toggle.addActionListener(event -> {
            boolean show = toggle.isSelected();
            body.setVisible(show);
            toggle.setText(collapsibleTitle(title, show));
            section.revalidate();
        });

        body.setVisible(expanded);
        section.add(toggle, BorderLayout.NORTH);
        section.add(body, BorderLayout.CENTER);
        return section;
    }

    private void bindRenderListeners() {
        ChangeListener rerenderListener = event -> rerender();
        zoomSlider.addChangeListener(event -> updateZoomValueLabels());
        zoomSlider.addChangeListener(rerenderListener);
        visibleGridSlider.addChangeListener(event -> {
            updateVisibleGridLabel();
            rerender();
        });
        cameraXSpinner.addChangeListener(rerenderListener);
        cameraYSpinner.addChangeListener(rerenderListener);
        cameraZSpinner.addChangeListener(rerenderListener);
        yawSpinner.addChangeListener(rerenderListener);
        pitchSpinner.addChangeListener(rerenderListener);
        showCoursesCheckBox.addActionListener(event -> rerender());
        alwaysShowMainCourseCheckBox.addActionListener(event -> rerender());
        showObjectsCheckBox.addActionListener(event -> rerender());
        showGroundBoxesCheckBox.addActionListener(event -> rerender());
        showModelGridCheckBox.addActionListener(event -> rerender());
        showGroundBoxGridCheckBox.addActionListener(event -> rerender());
        showColliderBoxesCheckBox.addActionListener(event -> rerender());
        showWaterCheckBox.addActionListener(event -> rerender());
        perspectiveModeButton.addActionListener(event -> rerender());
        topDownModeButton.addActionListener(event -> rerender());
        terrainModeButton.addActionListener(event -> onEditorModeChanged());
        texturesModeButton.addActionListener(event -> onEditorModeChanged());
        courseModeButton.addActionListener(event -> onEditorModeChanged());
        objectsModeButton.addActionListener(event -> onEditorModeChanged());
        groundBoxesModeButton.addActionListener(event -> onEditorModeChanged());
    }

    private void bindViewportKeyboardControls() {
        bindViewportAction("typed a", "viewport-a-key", this::onViewportAKey);
        bindViewportAction("typed z", "viewport-z-key", this::onViewportZKey);
        bindViewportKeyStroke(KeyStroke.getKeyStroke(KeyEvent.VK_COMMA, 0), "camera-strafe-left-oem-comma", () ->
                moveCameraRelative(0.0, -1.0, 0.0));
        bindViewportKeyStroke(KeyStroke.getKeyStroke(KeyEvent.VK_PERIOD, 0), "camera-strafe-right-oem-period", () ->
                moveCameraRelative(0.0, 1.0, 0.0));
        bindViewportAction("typed 2", "camera-backward-two", () -> moveCameraRelative(-1.0, 0.0, 0.0));
        bindViewportAction("typed 8", "camera-forward-eight", () -> moveCameraRelative(1.0, 0.0, 0.0));
        bindViewportAction("typed 4", "camera-yaw-left-four", () -> nudgeYaw(-6.0));
        bindViewportAction("typed 6", "camera-yaw-right-six", () -> nudgeYaw(6.0));
        bindViewportAction("typed 3", "camera-pitch-down-three", () -> nudgePitch(-3.0));
        bindViewportAction("typed 9", "camera-pitch-up-nine", () -> nudgePitch(3.0));
        bindViewportAction("typed 5", "camera-level-five", this::levelPitch);
        bindViewportAction("typed 7", "camera-north-seven", this::viewNorth);
        bindViewportAction("UP", "camera-forward-or-map-pan", this::onViewportArrowUp);
        bindViewportAction("DOWN", "camera-backward-or-map-pan", this::onViewportArrowDown);
        bindViewportAction("LEFT", "camera-yaw-left-or-map-pan", this::onViewportArrowLeft);
        bindViewportAction("RIGHT", "camera-yaw-right-or-map-pan", this::onViewportArrowRight);
        bindViewportAction("shift UP", "camera-fast-forward-or-map-pan", this::onViewportShiftArrowUp);
        bindViewportAction("shift DOWN", "camera-fast-backward-or-map-pan", this::onViewportShiftArrowDown);
        bindViewportAction("PAGE_UP", "camera-pitch-up-page", () -> nudgePitch(3.0));
        bindViewportAction("PAGE_DOWN", "camera-pitch-down-page", () -> nudgePitch(-3.0));
        bindViewportAction("HOME", "camera-view-north-home", this::viewNorth);
    }

    private void chooseAndOpenTrack() {
        JFileChooser chooser = new JFileChooser(currentSource != null ? currentSource.getParent().toFile() : null);
        chooser.setFileFilter(new FileNameExtensionFilter("MTM2 tracks (*.pod, *.txx)", "pod", "txx"));
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            openTrack(chooser.getSelectedFile().toPath());
        }
    }

    private void openTrack(Path path) {
        currentDocument = null;
        refreshLabels();
        rebuildCoursePanel();
        rebuildSceneBrowser();
        rerender();
        beginLoadingProgress("Opening " + path.getFileName(), 0);
        new SwingWorker<TrackLoadResult, LoadingProgress>() {
            @Override
            protected TrackLoadResult doInBackground() throws Exception {
                publish(new LoadingProgress("Opening " + path.getFileName(), 5));
                return loader.loadWithReport(path, currentTrackIndex, (message, percent) ->
                        publish(new LoadingProgress(message, percent)));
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
                    updateLoadingProgress("Applying track", 96);
                    TrackLoadResult result = get();
                    applyLoadedTrack(path, result);
                    updateLoadingProgress("Rendering viewport", 99);
                    rerender();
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
                    JOptionPane.showMessageDialog(
                            JTraxxMainWindow.this,
                            "Failed to load track:\n" + ex.getMessage(),
                            "Open Track",
                            JOptionPane.ERROR_MESSAGE);
                    failLoadingProgress("Open failed");
                }
            }
        }.execute();
    }

    private void reloadTrack() {
        if (currentSource == null) {
            showPlaceholder("No track is loaded yet.");
            return;
        }
        openTrack(currentSource);
    }

    private void exportCurrentViewport() {
        if (currentDocument == null) {
            showPlaceholder("Load a track before exporting the viewport.");
            return;
        }
        JFileChooser chooser = new JFileChooser(currentSource != null ? currentSource.getParent().toFile() : null);
        chooser.setSelectedFile(new File((currentSource != null ? currentSource.getFileName().toString() : "viewport") + ".png"));
        chooser.setFileFilter(new FileNameExtensionFilter("PNG image", "png"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }

        try {
            RenderFrame frame = renderer.render(currentDocument, createCurrentViewport());
            javax.imageio.ImageIO.write(toImage(frame), "png", chooser.getSelectedFile());
            statusLabel.setText("Exported " + chooser.getSelectedFile().getName());
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Export View PNG", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void showTrackSummary() {
        if (currentDocument == null) {
            showPlaceholder("No track is loaded yet.");
            return;
        }
        JTextArea area = new JTextArea(buildTrackSummaryText());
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
        close.addActionListener(event -> dialog.dispose());
        south.add(close);
        dialog.add(south, BorderLayout.SOUTH);
        dialog.pack();
        dialog.setLocationRelativeTo(this);
        dialog.setVisible(true);
    }

    private String buildTrackSummaryText() {
        TrackDocument d = currentDocument;
        String location = currentSource != null ? currentSource.toAbsolutePath().normalize().toString() : "(not saved to disk)";
        String type = switch (d.getTrackType()) {
            case CIRCUIT -> "Circuit";
            case RALLY -> "Rally";
            case RUMBLE -> "Rumble";
        };
        byte[] music = d.getMusicData();
        String musicLine = music == null || music.length == 0
                ? "Music: none embedded in track file"
                : "Music: embedded, " + music.length + " bytes";

        int texTotal = d.getTextures().size();
        int texLoaded = countTexturesWithPixels(d.getTextures());
        int modelTexTotal = d.getModelTextures().size();
        int modelTexLoaded = countTexturesWithPixels(d.getModelTextures());
        int modelsTotal = d.getModels().size();
        int modelsLoaded = countModelsWithMesh(d.getModels());
        String backdropLine = d.getBackdrop() != null && d.getBackdrop().getName() != null
                ? "Backdrop model: " + d.getBackdrop().getName()
                : "Backdrop model: none";

        int courseSegments = d.getPrimaryCourse().getSegments().size();
        int extCourses = d.getExtendedCourses().size();
        int extSegments = 0;
        for (TrackDocument.TrackCourse c : d.getExtendedCourses()) {
            extSegments += c.getSegments().size();
        }

        StringBuilder sb = new StringBuilder();
        sb.append("Name: ").append(Objects.toString(d.getTrackName(), "")).append(System.lineSeparator());
        sb.append("Locale: ").append(Objects.toString(d.getLocaleName(), "")).append(System.lineSeparator());
        sb.append("Location: ").append(location).append(System.lineSeparator());
        sb.append("Source file: ").append(Objects.toString(d.getSourceName(), "")).append(System.lineSeparator());
        sb.append("Track type: ").append(type).append(System.lineSeparator());
        sb.append(musicLine).append(System.lineSeparator());
        sb.append("Ambient sound index: ").append(d.getAmbientSound()).append(System.lineSeparator());
        sb.append("Palette: ").append(Objects.toString(d.getPalette().getName(), "(default)")).append(System.lineSeparator());
        sb.append("Water level: ").append(d.getWaterLevel()).append(" / 255").append(System.lineSeparator());
        sb.append(backdropLine).append(System.lineSeparator());
        sb.append(System.lineSeparator());
        sb.append("Textures (terrain list): ").append(texLoaded).append(" loaded / ").append(texTotal).append(" entries")
                .append(System.lineSeparator());
        sb.append("Textures (model materials): ").append(modelTexLoaded).append(" with pixels / ")
                .append(modelTexTotal).append(" entries").append(System.lineSeparator());
        sb.append("Models: ").append(modelsLoaded).append(" decoded / ").append(modelsTotal).append(" entries")
                .append(System.lineSeparator());
        sb.append("Box objects: ").append(d.getBoxes().size()).append(System.lineSeparator());
        sb.append("Ground boxes: ").append(d.getGroundBoxes().size()).append(System.lineSeparator());
        sb.append("Trucks: ").append(d.getTrucks().size()).append(System.lineSeparator());
        sb.append("Sounds: ").append(d.getSounds().size()).append(System.lineSeparator());
        sb.append("Animated textures: ").append(d.getAnimatedTextures().size()).append(System.lineSeparator());
        sb.append("Courses: primary ").append(courseSegments).append(" segments; ")
                .append(extCourses).append(" extra course(s), ").append(extSegments).append(" extra segments")
                .append(System.lineSeparator());
        String comment = Objects.toString(d.getComment(), "").trim();
        if (!comment.isEmpty()) {
            sb.append(System.lineSeparator()).append("Comment: ").append(comment).append(System.lineSeparator());
        }
        return sb.toString();
    }

    private static int countTexturesWithPixels(java.util.List<TrackDocument.TrackTexture> textures) {
        int n = 0;
        for (TrackDocument.TrackTexture t : textures) {
            byte[] data = t.getData();
            if (data != null && data.length > 0) {
                n++;
            }
        }
        return n;
    }

    private static int countModelsWithMesh(java.util.List<TrackDocument.TrackModel> models) {
        int n = 0;
        for (TrackDocument.TrackModel m : models) {
            if (m.getData() != null && m.getData().length > 0 && !m.getPolygons().isEmpty()) {
                n++;
            }
        }
        return n;
    }

    private void showTrackComponentsDialog() {
        if (currentDocument == null) {
            showPlaceholder("No track is loaded yet.");
            return;
        }
        TrackComponentsDialog dialog = new TrackComponentsDialog(this, currentDocument, appIconImage);
        if (dialog.showDialog()) {
            refreshLabels();
            rebuildSceneBrowser(currentSelectedKey());
            rerender();
            statusLabel.setText("Updated track components");
            viewportPanel.requestFocusInWindow();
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

        JTextArea aboutText = new JTextArea("""
JTraxx v0.5.5 (Apr 24 2026) by Kmaster
Inspired by the work of Traxx team
(c)1997 SoftParts
(c)2005 Richard Borchard III
www.mtm2.com
""");
        aboutText.setEditable(false);
        aboutText.setOpaque(false);
        aboutText.setFont(UIManager.getFont("Label.font"));
        panel.add(aboutText, BorderLayout.CENTER);

        JOptionPane.showMessageDialog(this, panel, "About JTraxx", JOptionPane.INFORMATION_MESSAGE);
    }

    private void showPreferencesDialog() {
        JDialog dialog = new JDialog(this, "Preferences", true);
        dialog.setResizable(false);
        dialog.setLayout(new BorderLayout(8, 8));

        JPanel content = new JPanel(new GridLayout(1, 2, 10, 0));
        content.setBorder(BorderFactory.createEmptyBorder(10, 10, 0, 10));

        JPanel viewPanel = new JPanel();
        viewPanel.setLayout(new BoxLayout(viewPanel, BoxLayout.Y_AXIS));
        viewPanel.setAlignmentX(Component.LEFT_ALIGNMENT);
        viewPanel.setBorder(BorderFactory.createTitledBorder("View"));
        JSlider dialogZoomSlider = new JSlider(zoomSlider.getMinimum(), zoomSlider.getMaximum(), zoomSlider.getValue());
        JLabel dialogZoomValueLabel = new JLabel(dialogZoomSlider.getValue() + "%");
        dialogZoomValueLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        dialogZoomSlider.addChangeListener(event -> dialogZoomValueLabel.setText(dialogZoomSlider.getValue() + "%"));
        JCheckBox dialogShowCourses = new JCheckBox("Courses", showCoursesCheckBox.isSelected());
        JCheckBox dialogShowObjects = new JCheckBox("Objects", showObjectsCheckBox.isSelected());
        JCheckBox dialogShowGroundBoxes = new JCheckBox("Ground boxes", showGroundBoxesCheckBox.isSelected());
        JCheckBox dialogShowModelGrid = new JCheckBox("Model grid", showModelGridCheckBox.isSelected());
        JCheckBox dialogShowGroundBoxGrid = new JCheckBox("Ground box grid", showGroundBoxGridCheckBox.isSelected());
        JCheckBox dialogShowSelectionText = new JCheckBox("Selection text", showSelectionText);
        JCheckBox dialogShowWater = new JCheckBox("Water", showWaterCheckBox.isSelected());
        JCheckBox dialogShowBackdrop = new JCheckBox("Backdrop", showBackdrop);
        JCheckBox dialogShowColliderBoxes = new JCheckBox("Collider boxes", showColliderBoxesCheckBox.isSelected());
        JPanel waterStylePanel = new JPanel();
        waterStylePanel.setLayout(new BoxLayout(waterStylePanel, BoxLayout.Y_AXIS));
        waterStylePanel.setBorder(BorderFactory.createTitledBorder("Water (when enabled above)"));
        JRadioButton dialogWaterTint = new JRadioButton("Tint terrain / textures", waterRenderStyle == ViewportDefinition.WaterRenderStyle.TEXTURED_TINT);
        JRadioButton dialogWaterFlat = new JRadioButton("Flat water plane (Traxx-style)", waterRenderStyle == ViewportDefinition.WaterRenderStyle.FLAT_BLUE_GRID);
        ButtonGroup waterStyleGroup = new ButtonGroup();
        waterStyleGroup.add(dialogWaterTint);
        waterStyleGroup.add(dialogWaterFlat);
        waterStylePanel.add(dialogWaterTint);
        waterStylePanel.add(dialogWaterFlat);

        JPanel gammaPanel = new JPanel();
        gammaPanel.setLayout(new BoxLayout(gammaPanel, BoxLayout.Y_AXIS));
        gammaPanel.setBorder(BorderFactory.createTitledBorder("Gamma"));
        int gammaSliderValue = Math.round(displayGamma * 100f);
        gammaSliderValue = Math.max(50, Math.min(200, gammaSliderValue));
        JSlider dialogGammaSlider = new JSlider(50, 200, gammaSliderValue);
        JLabel dialogGammaLabel = new JLabel(String.format(Locale.US, "Gamma %.2f", dialogGammaSlider.getValue() / 100.0));
        dialogGammaLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        dialogGammaSlider.setAlignmentX(Component.LEFT_ALIGNMENT);
        dialogGammaSlider.setMaximumSize(new Dimension(Integer.MAX_VALUE, dialogGammaSlider.getPreferredSize().height));
        dialogGammaSlider.addChangeListener(event ->
                dialogGammaLabel.setText(String.format(Locale.US, "Gamma %.2f", dialogGammaSlider.getValue() / 100.0)));
        gammaPanel.add(dialogGammaLabel);
        gammaPanel.add(dialogGammaSlider);

        JPanel gridExtentPanel = new JPanel();
        gridExtentPanel.setLayout(new BoxLayout(gridExtentPanel, BoxLayout.Y_AXIS));
        gridExtentPanel.setBorder(BorderFactory.createTitledBorder("Terrain draw distance (3D)"));
        JRadioButton dialogGridSquare = new JRadioButton(
                "Square (Traxx-style)", terrainGridExtentMode == ViewportDefinition.TerrainGridExtentMode.SQUARE_WORLD_AABB);
        JRadioButton dialogGridCircle = new JRadioButton(
                "Circular radius", terrainGridExtentMode == ViewportDefinition.TerrainGridExtentMode.CIRCULAR_XY_RADIUS);
        ButtonGroup gridExtentGroup = new ButtonGroup();
        gridExtentGroup.add(dialogGridSquare);
        gridExtentGroup.add(dialogGridCircle);
        gridExtentPanel.add(dialogGridSquare);
        gridExtentPanel.add(dialogGridCircle);

        JLabel zoomLabel = new JLabel("Zoom");
        zoomLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        viewPanel.add(zoomLabel);
        dialogZoomSlider.setAlignmentX(Component.LEFT_ALIGNMENT);
        dialogZoomSlider.setMaximumSize(new Dimension(Integer.MAX_VALUE, dialogZoomSlider.getPreferredSize().height));
        viewPanel.add(dialogZoomSlider);
        viewPanel.add(dialogZoomValueLabel);
        viewPanel.add(dialogShowCourses);
        viewPanel.add(dialogShowObjects);
        viewPanel.add(dialogShowGroundBoxes);
        viewPanel.add(dialogShowModelGrid);
        viewPanel.add(dialogShowGroundBoxGrid);
        viewPanel.add(dialogShowSelectionText);
        viewPanel.add(dialogShowWater);
        waterStylePanel.setAlignmentX(Component.LEFT_ALIGNMENT);
        viewPanel.add(waterStylePanel);
        viewPanel.add(dialogShowBackdrop);
        viewPanel.add(dialogShowColliderBoxes);
        gammaPanel.setAlignmentX(Component.LEFT_ALIGNMENT);
        viewPanel.add(gammaPanel);
        gridExtentPanel.setAlignmentX(Component.LEFT_ALIGNMENT);
        viewPanel.add(gridExtentPanel);
        for (Component child : viewPanel.getComponents()) {
            if (child instanceof JComponent jc) {
                jc.setAlignmentX(Component.LEFT_ALIGNMENT);
            }
        }
        for (Component child : waterStylePanel.getComponents()) {
            if (child instanceof JComponent jc) {
                jc.setAlignmentX(Component.LEFT_ALIGNMENT);
            }
        }
        for (Component child : gammaPanel.getComponents()) {
            if (child instanceof JComponent jc) {
                jc.setAlignmentX(Component.LEFT_ALIGNMENT);
            }
        }
        for (Component child : gridExtentPanel.getComponents()) {
            if (child instanceof JComponent jc) {
                jc.setAlignmentX(Component.LEFT_ALIGNMENT);
            }
        }

        JPanel cameraPanel = new JPanel(new GridLayout(0, 2, 6, 6));
        cameraPanel.setBorder(BorderFactory.createTitledBorder("Camera"));
        JSpinner dialogCameraX = integerSpinner(((Number) cameraXSpinner.getValue()).intValue(), 0, ViewportDefinition.TRACK_WORLD_SIZE, 32);
        JSpinner dialogCameraY = integerSpinner(((Number) cameraYSpinner.getValue()).intValue(), 0, ViewportDefinition.TRACK_WORLD_SIZE, 32);
        JSpinner dialogCameraZ = integerSpinner(((Number) cameraZSpinner.getValue()).intValue(), 64, 8192, 32);
        JSpinner dialogYaw = doubleSpinner(((Number) yawSpinner.getValue()).doubleValue(), -360.0, 360.0, 1.0);
        JSpinner dialogPitch = doubleSpinner(((Number) pitchSpinner.getValue()).doubleValue(), -89.0, 10.0, 1.0);
        JCheckBox dialogLockAltitude = new JCheckBox("Lock View Altitude", lockViewAltitude);
        addFormRow(cameraPanel, "Camera X", dialogCameraX);
        addFormRow(cameraPanel, "Camera Y", dialogCameraY);
        addFormRow(cameraPanel, "Camera Z", dialogCameraZ);
        addFormRow(cameraPanel, "Yaw", dialogYaw);
        addFormRow(cameraPanel, "Pitch", dialogPitch);
        cameraPanel.add(dialogLockAltitude);
        cameraPanel.add(new JLabel(""));

        content.add(viewPanel);
        content.add(cameraPanel);
        dialog.add(content, BorderLayout.CENTER);

        JPanel buttons = new JPanel();
        JButton applyButton = new JButton("Apply");
        JButton okButton = new JButton("OK");
        JButton cancelButton = new JButton("Cancel");
        Runnable applyChanges = () -> {
            zoomSlider.setValue(dialogZoomSlider.getValue());
            showCoursesCheckBox.setSelected(dialogShowCourses.isSelected());
            showObjectsCheckBox.setSelected(dialogShowObjects.isSelected());
            showGroundBoxesCheckBox.setSelected(dialogShowGroundBoxes.isSelected());
            showModelGridCheckBox.setSelected(dialogShowModelGrid.isSelected());
            showGroundBoxGridCheckBox.setSelected(dialogShowGroundBoxGrid.isSelected());
            showSelectionText = dialogShowSelectionText.isSelected();
            showWaterCheckBox.setSelected(dialogShowWater.isSelected());
            waterRenderStyle = dialogWaterFlat.isSelected()
                    ? ViewportDefinition.WaterRenderStyle.FLAT_BLUE_GRID
                    : ViewportDefinition.WaterRenderStyle.TEXTURED_TINT;
            showBackdrop = dialogShowBackdrop.isSelected();
            showColliderBoxesCheckBox.setSelected(dialogShowColliderBoxes.isSelected());
            displayGamma = dialogGammaSlider.getValue() / 100.0f;
            terrainGridExtentMode = dialogGridCircle.isSelected()
                    ? ViewportDefinition.TerrainGridExtentMode.CIRCULAR_XY_RADIUS
                    : ViewportDefinition.TerrainGridExtentMode.SQUARE_WORLD_AABB;
            cameraXSpinner.setValue(dialogCameraX.getValue());
            cameraYSpinner.setValue(dialogCameraY.getValue());
            cameraZSpinner.setValue(dialogCameraZ.getValue());
            yawSpinner.setValue(dialogYaw.getValue());
            pitchSpinner.setValue(dialogPitch.getValue());
            lockViewAltitude = dialogLockAltitude.isSelected();
            updateAltitudeLockLabel();
            rerender();
        };
        applyButton.addActionListener(event -> applyChanges.run());
        okButton.addActionListener(event -> {
            applyChanges.run();
            dialog.dispose();
        });
        cancelButton.addActionListener(event -> dialog.dispose());
        buttons.add(applyButton);
        buttons.add(okButton);
        buttons.add(cancelButton);
        dialog.add(buttons, BorderLayout.SOUTH);

        dialog.pack();
        dialog.setLocationRelativeTo(this);
        dialog.setVisible(true);
    }

    private void refreshLabels() {
        if (currentDocument == null) {
            trackLabel.setText("No track loaded");
            countsLabel.setText("");
            setTitle("JTraxx");
            selectedCourseIndex = 0;
            rebuildCoursePanel();
            sceneListModel.clear();
            inspectorArea.setText("Select an item in the scene list to inspect it.");
            showNoEditableProperties("No editable object selected.");
            focusSelectionButton.setEnabled(false);
            return;
        }
        String trackName = Objects.toString(currentDocument.getTrackName(), "<untitled>");
        String type = switch (currentDocument.getTrackType()) {
            case CIRCUIT -> "Circuit";
            case RALLY -> "Rally";
            case RUMBLE -> "Rumble";
        };
        trackLabel.setText(trackName + " (" + type + ")");
        countsLabel.setText("");
        setTitle(trackName + " - JTraxx");
    }

    private void resetCameraToTrack() {
        if (currentDocument == null) {
            return;
        }
        TrackViewSupport.PerspectiveDefaults defaults = TrackViewSupport.computePerspectiveDefaults(currentDocument);
        int[] center = TrackViewSupport.computeSuggestedCenter(currentDocument);
        topDownCenterX = center[0];
        topDownCenterY = center[1];
        cameraXSpinner.setValue(defaults.cameraX());
        cameraYSpinner.setValue(defaults.cameraY());
        cameraZSpinner.setValue(defaults.cameraZ());
        yawSpinner.setValue((double) defaults.yawDegrees());
        pitchSpinner.setValue((double) defaults.pitchDegrees());
        zoomSlider.setValue(60);
        perspectiveModeButton.setSelected(true);
    }

    private void setProjectionMode(boolean perspective) {
        perspectiveModeButton.setSelected(perspective);
        topDownModeButton.setSelected(!perspective);
        viewportPanel.requestFocusInWindow();
        rerender();
    }

    private void adjustZoom(int delta) {
        zoomSlider.setValue(Math.max(zoomSlider.getMinimum(), Math.min(zoomSlider.getMaximum(), zoomSlider.getValue() + delta)));
    }

    private void cycleTerrainDisplayMode() {
        terrainDisplayMode = switch (terrainDisplayMode) {
            case GRID_ONLY -> ViewportDefinition.TerrainDisplayMode.GRID_TEXTURED;
            case GRID_TEXTURED -> ViewportDefinition.TerrainDisplayMode.TEXTURED;
            case TEXTURED -> ViewportDefinition.TerrainDisplayMode.GRID_ONLY;
        };
        updateGridModeButtonText();
        rerender();
    }

    private void updateGridModeButtonText() {
        String label = switch (terrainDisplayMode) {
            case GRID_ONLY -> "Grid: Wire";
            case GRID_TEXTURED -> "Grid: Textured";
            case TEXTURED -> "Grid: Off";
        };
        gridModeButton.setText(label);
        gridModeButton.setToolTipText("Cycles terrain grid: wire, textured grid, textured only");
    }

    private void updateVisibleGridLabel() {
        visibleGridLabel.setText("Grid size " + visibleGridSlider.getValue());
        visibleGridLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        visibleGridSlider.setAlignmentX(Component.CENTER_ALIGNMENT);
    }

    private void updateZoomValueLabels() {
        zoomValueLabel.setText(zoomSlider.getValue() + "%");
    }

    private void updateAltitudeLockLabel() {
        cameraAltitudeLabel.setText(lockViewAltitude ? "Altitude locked" : "Altitude free");
    }

    private void onEditorModeChanged() {
        updateModePanelsVisibility();
        rerender();
    }

    private void updateModePanelsVisibility() {
        boolean courseMode = currentEditorMode() == ViewportDefinition.EditorMode.COURSE;
        boolean objectsMode = currentEditorMode() == ViewportDefinition.EditorMode.OBJECTS;
        if (courseSection != null) {
            courseSection.setVisible(courseMode);
        }
        if (sceneSection != null) {
            sceneSection.setVisible(objectsMode);
        }
        if (propertiesSection != null) {
            propertiesSection.setVisible(objectsMode);
        }
    }

    private ViewportDefinition.EditorMode currentEditorMode() {
        if (terrainModeButton.isSelected()) {
            return ViewportDefinition.EditorMode.TERRAIN;
        }
        if (texturesModeButton.isSelected()) {
            return ViewportDefinition.EditorMode.TEXTURES;
        }
        if (courseModeButton.isSelected()) {
            return ViewportDefinition.EditorMode.COURSE;
        }
        if (groundBoxesModeButton.isSelected()) {
            return ViewportDefinition.EditorMode.GROUND_BOXES;
        }
        return ViewportDefinition.EditorMode.OBJECTS;
    }

    private int selectedBoxIndex() {
        SceneItem selected = sceneList.getSelectedValue();
        if (selected == null || !selected.key().startsWith("box:")) {
            return -1;
        }
        try {
            return Integer.parseInt(selected.key().substring(4));
        } catch (NumberFormatException ignored) {
            return -1;
        }
    }

    private void onViewportAKey() {
        if (topDownModeButton.isSelected()) {
            nudgeTopDownZoomAltitude(2);
        } else {
            moveCameraRelative(0.0, 0.0, 1.0);
        }
    }

    private void onViewportZKey() {
        if (topDownModeButton.isSelected()) {
            nudgeTopDownZoomAltitude(-2);
        } else {
            moveCameraRelative(0.0, 0.0, -1.0);
        }
    }

    private void onViewportArrowUp() {
        if (topDownModeButton.isSelected()) {
            nudgeTopDownMap(0, 1);
        } else {
            moveCameraRelative(1.0, 0.0, 0.0);
        }
    }

    private void onViewportArrowDown() {
        if (topDownModeButton.isSelected()) {
            nudgeTopDownMap(0, -1);
        } else {
            moveCameraRelative(-1.0, 0.0, 0.0);
        }
    }

    private void onViewportArrowLeft() {
        if (topDownModeButton.isSelected()) {
            nudgeTopDownMap(-1, 0);
        } else {
            nudgeYaw(-6.0);
        }
    }

    private void onViewportArrowRight() {
        if (topDownModeButton.isSelected()) {
            nudgeTopDownMap(1, 0);
        } else {
            nudgeYaw(6.0);
        }
    }

    private void onViewportShiftArrowUp() {
        if (topDownModeButton.isSelected()) {
            nudgeTopDownMap(0, 2);
        } else {
            moveCameraRelative(2.5, 0.0, 0.0);
        }
    }

    private void onViewportShiftArrowDown() {
        if (topDownModeButton.isSelected()) {
            nudgeTopDownMap(0, -2);
        } else {
            moveCameraRelative(-2.5, 0.0, 0.0);
        }
    }

    private void ensureTopDownCenterInitialized() {
        if (currentDocument == null) {
            return;
        }
        if (topDownCenterX == null || topDownCenterY == null) {
            int[] center = TrackViewSupport.computeSuggestedCenter(currentDocument);
            topDownCenterX = center[0];
            topDownCenterY = center[1];
        }
    }

    private int topDownKeyboardPanStep() {
        int cells = Math.max(1, visibleGridSlider.getValue());
        return Math.max(ViewportDefinition.GRID_CELL_SIZE, cells * ViewportDefinition.GRID_CELL_SIZE / 8);
    }

    private void nudgeTopDownMap(int dirX, int dirY) {
        if (currentDocument == null || !topDownModeButton.isSelected()) {
            return;
        }
        ensureTopDownCenterInitialized();
        int step = topDownKeyboardPanStep();
        topDownCenterX = clampInt(topDownCenterX + dirX * step, 0, ViewportDefinition.TRACK_WORLD_SIZE);
        topDownCenterY = clampInt(topDownCenterY + dirY * step, 0, ViewportDefinition.TRACK_WORLD_SIZE);
        rerender();
    }

    /** In map view, A/Z adjust the visible span like camera height: A higher (zoom out), Z lower (zoom in). */
    private void nudgeTopDownZoomAltitude(int deltaCells) {
        if (currentDocument == null || !topDownModeButton.isSelected()) {
            return;
        }
        int next = clampInt(visibleGridSlider.getValue() + deltaCells, visibleGridSlider.getMinimum(), visibleGridSlider.getMaximum());
        visibleGridSlider.setValue(next);
    }

    private void moveCameraRelative(double forwardScale, double strafeScale, double verticalScale) {
        if (currentDocument == null || topDownModeButton.isSelected()) {
            return;
        }

        double yawRadians = Math.toRadians(((Number) yawSpinner.getValue()).doubleValue());
        int movementStep = 96;
        int verticalStep = 64;
        int deltaX = (int) Math.round((Math.sin(yawRadians) * forwardScale + Math.cos(yawRadians) * strafeScale) * movementStep);
        int deltaY = (int) Math.round((Math.cos(yawRadians) * forwardScale - Math.sin(yawRadians) * strafeScale) * movementStep);
        int deltaZ = lockViewAltitude ? 0 : (int) Math.round(verticalScale * verticalStep);

        cameraXSpinner.setValue(clampInt(((Number) cameraXSpinner.getValue()).intValue() + deltaX, 0, ViewportDefinition.TRACK_WORLD_SIZE));
        cameraYSpinner.setValue(clampInt(((Number) cameraYSpinner.getValue()).intValue() + deltaY, 0, ViewportDefinition.TRACK_WORLD_SIZE));
        cameraZSpinner.setValue(clampInt(((Number) cameraZSpinner.getValue()).intValue() + deltaZ, 64, 8192));
    }

    private void nudgeYaw(double deltaDegrees) {
        if (currentDocument == null || topDownModeButton.isSelected()) {
            return;
        }
        yawSpinner.setValue(wrapDegrees(((Number) yawSpinner.getValue()).doubleValue() + deltaDegrees));
    }

    private void nudgePitch(double deltaDegrees) {
        if (currentDocument == null || topDownModeButton.isSelected()) {
            return;
        }
        pitchSpinner.setValue(clampDouble(((Number) pitchSpinner.getValue()).doubleValue() + deltaDegrees, -89.0, 10.0));
    }

    private void levelPitch() {
        if (currentDocument == null || topDownModeButton.isSelected()) {
            return;
        }
        pitchSpinner.setValue(0.0);
    }

    private void viewNorth() {
        if (currentDocument == null || topDownModeButton.isSelected()) {
            return;
        }
        yawSpinner.setValue(0.0);
    }

    private void saveCurrentLocation() {
        savedLocation = new SavedLocation(
                ((Number) cameraXSpinner.getValue()).intValue(),
                ((Number) cameraYSpinner.getValue()).intValue(),
                ((Number) cameraZSpinner.getValue()).intValue(),
                ((Number) yawSpinner.getValue()).doubleValue(),
                ((Number) pitchSpinner.getValue()).doubleValue(),
                topDownCenterX,
                topDownCenterY);
        statusLabel.setText("Saved view location");
    }

    private void returnToSavedLocation() {
        if (savedLocation == null) {
            showPlaceholder("No saved location yet.");
            return;
        }
        cameraXSpinner.setValue(savedLocation.cameraX());
        cameraYSpinner.setValue(savedLocation.cameraY());
        cameraZSpinner.setValue(savedLocation.cameraZ());
        yawSpinner.setValue(savedLocation.yawDegrees());
        pitchSpinner.setValue(savedLocation.pitchDegrees());
        topDownCenterX = savedLocation.topDownCenterX();
        topDownCenterY = savedLocation.topDownCenterY();
        rerender();
        statusLabel.setText("Returned to saved location");
    }

    private void rerender() {
        if (currentDocument == null) {
            viewportPanel.setEmptyMessage("Open a POD or TXX file to begin.");
            miniMapPanel.setEmptyMessage("Map");
            viewportPanel.setSelectionOverlay(null, null, null);
            miniMapPanel.setDirectionOverlay(null, null, null, null);
            return;
        }
        try {
            ViewportDefinition viewport = createCurrentViewport();
            RenderFrame frame = renderer.render(currentDocument, viewport);
            viewportPanel.setFrame(frame);
            miniMapPanel.setFrame(createMiniMapFrame());
            updateMiniMapMarker();
            viewportPanel.setSelectionOverlay(null, null, null);
            updateCameraLocationLabel();
            statusLabel.setText("Viewport updated");
        } catch (Exception ex) {
            statusLabel.setText("Render failed");
        }
    }

    private int viewportRenderWidth() {
        int w = viewportPanel.getWidth();
        return w > 32 ? Math.max(320, w) : DEFAULT_VIEWPORT_WIDTH;
    }

    private int viewportRenderHeight() {
        int h = viewportPanel.getHeight();
        return h > 32 ? Math.max(240, h) : DEFAULT_VIEWPORT_HEIGHT;
    }

    private ViewportDefinition createCurrentViewport() {
        int width = viewportRenderWidth();
        int height = viewportRenderHeight();
        ViewportDefinition.EditorMode editorMode = currentEditorMode();
        int selectedBoxIndex = selectedBoxIndex();

        if (topDownModeButton.isSelected()) {
            int[] center = topDownCenterX != null && topDownCenterY != null
                    ? new int[] { topDownCenterX, topDownCenterY }
                    : TrackViewSupport.computeSuggestedCenter(currentDocument);
            return ViewportDefinition.focusedOnGridSpan(
                    width,
                    height,
                    center[0],
                    center[1],
                    visibleGridSlider.getValue(),
                    terrainDisplayMode,
                    editorMode,
                    showCoursesCheckBox.isSelected(),
                    alwaysShowMainCourseCheckBox.isSelected(),
                    selectedCourseIndex,
                    showObjectsCheckBox.isSelected(),
                    showGroundBoxesCheckBox.isSelected(),
                    showModelGridCheckBox.isSelected(),
                    showGroundBoxGridCheckBox.isSelected(),
                    showSelectionText,
                    showWaterCheckBox.isSelected(),
                    waterRenderStyle,
                    showBackdrop,
                    selectedBoxIndex,
                    terrainGridExtentMode,
                    showColliderBoxesCheckBox.isSelected(),
                    displayGamma);
        }

        float effectiveFov = clamp(60.0f / Math.max(0.1f, zoomSlider.getValue() / 100.0f), 12.0f, 120.0f);
        return ViewportDefinition.perspective(
                width,
                height,
                ((Number) cameraXSpinner.getValue()).intValue(),
                ((Number) cameraYSpinner.getValue()).intValue(),
                ((Number) cameraZSpinner.getValue()).intValue(),
                ((Number) yawSpinner.getValue()).floatValue(),
                ((Number) pitchSpinner.getValue()).floatValue(),
                effectiveFov,
                Math.max(1024, visibleGridSlider.getValue() * ViewportDefinition.GRID_CELL_SIZE),
                terrainDisplayMode,
                editorMode,
                showCoursesCheckBox.isSelected(),
                alwaysShowMainCourseCheckBox.isSelected(),
                selectedCourseIndex,
                showObjectsCheckBox.isSelected(),
                showGroundBoxesCheckBox.isSelected(),
                showModelGridCheckBox.isSelected(),
                showGroundBoxGridCheckBox.isSelected(),
                showSelectionText,
                showWaterCheckBox.isSelected(),
                waterRenderStyle,
                showBackdrop,
                selectedBoxIndex,
                1,
                terrainGridExtentMode,
                showColliderBoxesCheckBox.isSelected(),
                displayGamma);
    }

    private RenderFrame createMiniMapFrame() {
        int width = 180;
        int height = 180;
        int[] pixels = new int[width * height];
        byte[] raw = currentDocument.getTerrain().getRawData();
        int waterLevel = currentDocument.getWaterLevel();
        for (int y = 0; y < height; y++) {
            int gy = 255 - Math.min(255, Math.max(0, Math.round((y / (float) Math.max(1, height - 1)) * 255)));
            for (int x = 0; x < width; x++) {
                int gx = Math.min(255, Math.max(0, Math.round((x / (float) Math.max(1, width - 1)) * 255)));
                int index = gx + gy * 256;
                int altitude = raw != null && index < raw.length ? Byte.toUnsignedInt(raw[index]) : 0;
                int shade = 48 + Math.round((altitude / 255.0f) * 192.0f);
                int color = 0xFF000000 | (shade << 16) | (shade << 8) | shade;
                if (showWaterCheckBox.isSelected() && altitude <= waterLevel && waterLevel > 0) {
                    if (waterRenderStyle == ViewportDefinition.WaterRenderStyle.FLAT_BLUE_GRID) {
                        // One terrain column/row per 64 world units — draw ~1px lines near cell boundaries in map space.
                        double gxF = (x / (double) Math.max(1, width - 1)) * 255.0;
                        double gyF = ((height - 1 - y) / (double) Math.max(1, height - 1)) * 255.0;
                        double pxGx = 255.0 / Math.max(1, width - 1);
                        double pxGy = 255.0 / Math.max(1, height - 1);
                        double thrX = 0.45 * pxGx;
                        double thrY = 0.45 * pxGy;
                        boolean nearCellEdge = fractDistToGridInt(gxF) <= thrX || fractDistToGridInt(gyF) <= thrY;
                        if (nearCellEdge) {
                            int line = 0xFF4A8FD0;
                            int a = (line >>> 24) & 0xFF;
                            int br = (color >> 16) & 0xFF;
                            int bg = (color >> 8) & 0xFF;
                            int bb = color & 0xFF;
                            int lr = (line >> 16) & 0xFF;
                            int lg = (line >> 8) & 0xFF;
                            int lb = line & 0xFF;
                            float t = 0.55f;
                            int r = Math.round(br * (1 - t) + lr * t);
                            int g = Math.round(bg * (1 - t) + lg * t);
                            int b = Math.round(bb * (1 - t) + lb * t);
                            color = (a << 24) | (r << 16) | (g << 8) | b;
                        }
                    } else {
                        color = 0xFFB8B8B8;
                    }
                }
                pixels[y * width + x] = color;
            }
        }
        applyDisplayGammaToArgbPixels(pixels, displayGamma);
        return new RenderFrame(width, height, pixels);
    }

    private static void applyDisplayGammaToArgbPixels(int[] pixels, float gamma) {
        if (gamma <= 0.01f || Math.abs(gamma - 1.0f) < 0.001f) {
            return;
        }
        double invGamma = 1.0 / gamma;
        for (int i = 0; i < pixels.length; i++) {
            int p = pixels[i];
            int a = (p >>> 24) & 0xFF;
            int r = (p >> 16) & 0xFF;
            int g = (p >> 8) & 0xFF;
            int b = p & 0xFF;
            r = clampInt((int) Math.round(255.0 * Math.pow(r / 255.0, invGamma)), 0, 255);
            g = clampInt((int) Math.round(255.0 * Math.pow(g / 255.0, invGamma)), 0, 255);
            b = clampInt((int) Math.round(255.0 * Math.pow(b / 255.0, invGamma)), 0, 255);
            pixels[i] = (a << 24) | (r << 16) | (g << 8) | b;
        }
    }

    private void updateMiniMapMarker() {
        if (currentDocument == null) {
            miniMapPanel.setDirectionOverlay(null, null, null, null);
            return;
        }
        int frameX = Math.round((((Number) cameraXSpinner.getValue()).intValue() / (float) ViewportDefinition.TRACK_WORLD_SIZE) * 179.0f);
        int frameY = 179 - Math.round((((Number) cameraYSpinner.getValue()).intValue() / (float) ViewportDefinition.TRACK_WORLD_SIZE) * 179.0f);
        miniMapPanel.setDirectionOverlay(frameX, frameY, ((Number) yawSpinner.getValue()).doubleValue(), new Color(0, 220, 0));
    }

    private void updateCameraLocationLabel() {
        int x = clampInt(Math.round(((Number) cameraXSpinner.getValue()).intValue() / 64.0f), 0, 256);
        int y = clampInt(Math.round(((Number) cameraYSpinner.getValue()).intValue() / 64.0f), 0, 256);
        int z = clampInt(Math.round((((Number) cameraZSpinner.getValue()).intValue() / 8192.0f) * 768.0f), 0, 768);
        cameraLocationLabel.setText(
                "X " + x + "  Y " + y + "  Z " + z);
    }

    private BufferedImage toImage(RenderFrame frame) {
        BufferedImage image = new BufferedImage(frame.width(), frame.height(), BufferedImage.TYPE_INT_ARGB);
        image.setRGB(0, 0, frame.width(), frame.height(), frame.argbPixels(), 0, frame.width());
        return image;
    }

    private void showPlaceholder(String message) {
        JOptionPane.showMessageDialog(this, message, "JTraxx", JOptionPane.INFORMATION_MESSAGE);
    }

    private void applyLoadedTrack(Path path, TrackLoadResult result) {
        currentDocument = result.document();
        currentSource = path;
        selectedCourseIndex = 0;
        resetCameraToTrack();
        refreshLabels();
        rebuildCoursePanel();
        rebuildSceneBrowser();
    }

    private void beginLoadingProgress(String message, int percent) {
        loadProgressBar.setVisible(true);
        updateLoadingProgress(message, percent);
    }

    private void updateLoadingProgress(String message, int percent) {
        statusLabel.setText(message);
        loadProgressBar.setValue(clampInt(percent, 0, 100));
        loadProgressBar.setString(clampInt(percent, 0, 100) + "%");
    }

    private void finishLoadingProgress(String message) {
        updateLoadingProgress(message, 100);
        loadProgressBar.setVisible(false);
    }

    private void failLoadingProgress(String message) {
        statusLabel.setText(message);
        loadProgressBar.setVisible(false);
    }

    private void rebuildCoursePanel() {
        courseSelectionPanel.removeAll();
        while (courseButtonGroup.getButtonCount() > 0) {
            courseButtonGroup.remove(courseButtonGroup.getElements().nextElement());
        }
        if (currentDocument == null) {
            JLabel empty = new JLabel("No track loaded.");
            empty.setAlignmentX(Component.LEFT_ALIGNMENT);
            courseSelectionPanel.add(empty);
        } else {
            addCourseRadioButton("Main (0)", 0);
            for (int i = 0; i < currentDocument.getExtendedCourses().size(); i++) {
                addCourseRadioButton(Integer.toString(i + 1), i + 1);
            }
        }
        courseSelectionPanel.revalidate();
        courseSelectionPanel.repaint();
    }

    private void addCourseRadioButton(String label, int courseIndex) {
        JRadioButton button = new JRadioButton(label, selectedCourseIndex == courseIndex);
        button.setAlignmentX(Component.LEFT_ALIGNMENT);
        button.addActionListener(event -> {
            selectedCourseIndex = courseIndex;
            rerender();
        });
        courseButtonGroup.add(button);
        courseSelectionPanel.add(button);
    }

    private void rebuildSceneBrowser() {
        rebuildSceneBrowser(currentSelectedKey());
    }

    private void rebuildSceneBrowser(String selectionKey) {
        sceneListModel.clear();
        if (currentDocument == null) {
            updateInspector();
            return;
        }

        if (currentDocument.getBackdrop() != null) {
            TrackDocument.TrackModel backdrop = currentDocument.getBackdrop();
            sceneListModel.addElement(new SceneItem(
                    "backdrop",
                    "Backdrop",
                    Objects.toString(backdrop.getName(), "<unnamed backdrop>"),
                    "Backdrop shell (" + backdrop.getPolygons().size() + " polygons)",
                    null,
                    backdrop));
        }

        for (int i = 0; i < currentDocument.getBoxes().size(); i++) {
            TrackDocument.TrackBox box = currentDocument.getBoxes().get(i);
            sceneListModel.addElement(new SceneItem(
                    "box:" + i,
                    "Box",
                    "#" + i + " " + Objects.toString(box.getModelName(), "<no model>"),
                    "Type " + box.getType() + ", " + formatPosition(box.getPosition()),
                    new int[] { box.getPosition()[0], box.getPosition()[1], box.getPosition()[2] },
                    box));
        }

        for (int i = 0; i < currentDocument.getGroundBoxes().size(); i++) {
            TrackDocument.TrackGroundBox box = currentDocument.getGroundBoxes().get(i);
            sceneListModel.addElement(new SceneItem(
                    "groundBox:" + i,
                    "Ground Box",
                    "#" + i + " " + box.getWidth() + "x" + box.getHeight(),
                    formatPosition(box.getMidX(), box.getMidY(), box.getMidZ()),
                    new int[] { box.getMidX(), box.getMidY(), box.getMidZ() },
                    box));
        }

        for (int i = 0; i < currentDocument.getTrucks().size(); i++) {
            TrackDocument.TrackTruck truck = currentDocument.getTrucks().get(i);
            sceneListModel.addElement(new SceneItem(
                    "truck:" + i,
                    "Truck",
                    "#" + i + " " + Objects.toString(truck.getName(), "<unnamed truck>"),
                    "Course " + truck.getCourse() + ", " + formatPosition(truck.getPosition()),
                    new int[] { truck.getPosition()[0], truck.getPosition()[1], truck.getPosition()[2] },
                    truck));
        }

        for (int i = 0; i < currentDocument.getModels().size(); i++) {
            TrackDocument.TrackModel model = currentDocument.getModels().get(i);
            sceneListModel.addElement(new SceneItem(
                    "model:" + i,
                    "Model",
                    "#" + i + " " + Objects.toString(model.getName(), "<unnamed model>"),
                    model.getFormat() + ", polygons " + model.getPolygons().size(),
                    null,
                    model));
        }

        for (int i = 0; i < currentDocument.getSounds().size(); i++) {
            TrackDocument.TrackSound sound = currentDocument.getSounds().get(i);
            sceneListModel.addElement(new SceneItem(
                    "sound:" + i,
                    "Sound",
                    "#" + i + " " + Objects.toString(sound.getName(), "<unnamed sound>"),
                    "Flags " + sound.getFlags(),
                    null,
                    sound));
        }

        if (selectionKey != null && selectSceneItemByKey(selectionKey)) {
            return;
        }
        if (!sceneListModel.isEmpty()) {
            sceneList.setSelectedIndex(0);
        } else {
            updateInspector();
        }
    }

    private void updateInspector() {
        SceneItem selected = sceneList.getSelectedValue();
        if (selected == null) {
            inspectorArea.setText("Select an item in the scene list to inspect it.");
            focusSelectionButton.setEnabled(false);
            return;
        }

        StringBuilder details = new StringBuilder();
        details.append(selected.type()).append(System.lineSeparator());
        details.append(selected.title()).append(System.lineSeparator());
        details.append(System.lineSeparator());
        details.append(selected.summary()).append(System.lineSeparator());

        if (selected.focusPosition() != null) {
            details.append(System.lineSeparator());
            details.append("Focus point: ").append(formatPosition(selected.focusPosition()));
        }

        inspectorArea.setText(details.toString());
        inspectorArea.setCaretPosition(0);
        focusSelectionButton.setEnabled(selected.focusPosition() != null);
        rebuildPropertiesEditor(selected);
    }

    private void focusSelectedSceneItem() {
        SceneItem selected = sceneList.getSelectedValue();
        if (selected == null || selected.focusPosition() == null) {
            return;
        }

        int[] position = selected.focusPosition();
        topDownCenterX = position[0];
        topDownCenterY = position[1];
        if (perspectiveModeButton.isSelected()) {
            double yawRadians = Math.toRadians(((Number) yawSpinner.getValue()).doubleValue());
            int orbitDistance = 1152;
            int targetCameraX = position[0] - (int) Math.round(Math.sin(yawRadians) * orbitDistance);
            int targetCameraY = position[1] - (int) Math.round(Math.cos(yawRadians) * orbitDistance);
            cameraXSpinner.setValue(clampInt(targetCameraX, 0, ViewportDefinition.TRACK_WORLD_SIZE));
            cameraYSpinner.setValue(clampInt(targetCameraY, 0, ViewportDefinition.TRACK_WORLD_SIZE));
            cameraZSpinner.setValue(clampInt(position[2] + 512, 64, 8192));
        }
        statusLabel.setText("Focused " + selected.title());
        viewportPanel.requestFocusInWindow();
        rerender();
    }

    private void rebuildPropertiesEditor(SceneItem selected) {
        propertiesEditorPanel.removeAll();
        if (selected == null) {
            showNoEditableProperties("No editable object selected.");
            return;
        }

        Object target = selected.target();
        if (target instanceof TrackDocument.TrackBox box) {
            propertiesEditorPanel.add(buildBoxPropertiesPanel(selected, box), BorderLayout.CENTER);
        } else if (target instanceof TrackDocument.TrackTruck truck) {
            propertiesEditorPanel.add(buildTruckPropertiesPanel(selected, truck), BorderLayout.CENTER);
        } else if (target instanceof TrackDocument.TrackGroundBox groundBox) {
            propertiesEditorPanel.add(buildGroundBoxPropertiesPanel(selected, groundBox), BorderLayout.CENTER);
        } else {
            showNoEditableProperties("Editable properties are not wired yet for " + selected.type().toLowerCase() + ".");
        }
        propertiesEditorPanel.revalidate();
        propertiesEditorPanel.repaint();
    }

    private JPanel buildBoxPropertiesPanel(SceneItem selected, TrackDocument.TrackBox box) {
        JPanel panel = new JPanel(new BorderLayout(0, 6));
        JPanel form = new JPanel(new GridLayout(0, 2, 6, 6));
        JTextField modelNameField = new JTextField(Objects.toString(box.getModelName(), ""));
        JSpinner xSpinner = integerSpinner(box.getPosition()[0], 0, ViewportDefinition.TRACK_WORLD_SIZE, 16);
        JSpinner ySpinner = integerSpinner(box.getPosition()[1], 0, ViewportDefinition.TRACK_WORLD_SIZE, 16);
        JSpinner zSpinner = integerSpinner(box.getPosition()[2], -4096, 8192, 16);
        JSpinner lengthSpinner = integerSpinner(box.getLength(), 1, 4096, 1);
        JSpinner widthSpinner = integerSpinner(box.getWidth(), 1, 4096, 1);
        JSpinner heightSpinner = integerSpinner(box.getHeight(), 1, 4096, 1);
        JSpinner typeSpinner = integerSpinner(box.getType(), 0, 4096, 1);
        JSpinner thetaSpinner = doubleSpinner(box.getTheta(), -360.0, 360.0, 1.0);
        JSpinner phiSpinner = doubleSpinner(box.getPhi(), -360.0, 360.0, 1.0);
        JSpinner psiSpinner = doubleSpinner(box.getPsi(), -360.0, 360.0, 1.0);

        addFormRow(form, "Model", modelNameField);
        addFormRow(form, "X", xSpinner);
        addFormRow(form, "Y", ySpinner);
        addFormRow(form, "Z", zSpinner);
        addFormRow(form, "Length", lengthSpinner);
        addFormRow(form, "Width", widthSpinner);
        addFormRow(form, "Height", heightSpinner);
        addFormRow(form, "Type", typeSpinner);
        addFormRow(form, "Theta", thetaSpinner);
        addFormRow(form, "Phi", phiSpinner);
        addFormRow(form, "Psi", psiSpinner);
        panel.add(form, BorderLayout.CENTER);

        JButton apply = new JButton("Apply");
        apply.addActionListener(event -> {
            box.setModelName(blankToNull(modelNameField.getText()));
            box.setPosition(new int[] {
                ((Number) xSpinner.getValue()).intValue(),
                ((Number) ySpinner.getValue()).intValue(),
                ((Number) zSpinner.getValue()).intValue()
            });
            box.setLength(((Number) lengthSpinner.getValue()).intValue());
            box.setWidth(((Number) widthSpinner.getValue()).intValue());
            box.setHeight(((Number) heightSpinner.getValue()).intValue());
            box.setType(((Number) typeSpinner.getValue()).intValue());
            box.setTheta(((Number) thetaSpinner.getValue()).floatValue());
            box.setPhi(((Number) phiSpinner.getValue()).floatValue());
            box.setPsi(((Number) psiSpinner.getValue()).floatValue());
            applyObjectChanges(selected.key(), "Updated box properties");
        });
        panel.add(apply, BorderLayout.SOUTH);
        return panel;
    }

    private JPanel buildTruckPropertiesPanel(SceneItem selected, TrackDocument.TrackTruck truck) {
        JPanel panel = new JPanel(new BorderLayout(0, 6));
        JPanel form = new JPanel(new GridLayout(0, 2, 6, 6));
        JTextField nameField = new JTextField(Objects.toString(truck.getName(), ""));
        JSpinner xSpinner = integerSpinner(truck.getPosition()[0], 0, ViewportDefinition.TRACK_WORLD_SIZE, 16);
        JSpinner ySpinner = integerSpinner(truck.getPosition()[1], 0, ViewportDefinition.TRACK_WORLD_SIZE, 16);
        JSpinner zSpinner = integerSpinner(truck.getPosition()[2], -4096, 8192, 16);
        JSpinner courseSpinner = integerSpinner(truck.getCourse(), 0, 255, 1);
        JSpinner thetaSpinner = doubleSpinner(truck.getTheta(), -360.0, 360.0, 1.0);
        JSpinner phiSpinner = doubleSpinner(truck.getPhi(), -360.0, 360.0, 1.0);
        JSpinner psiSpinner = doubleSpinner(truck.getPsi(), -360.0, 360.0, 1.0);

        addFormRow(form, "Name", nameField);
        addFormRow(form, "X", xSpinner);
        addFormRow(form, "Y", ySpinner);
        addFormRow(form, "Z", zSpinner);
        addFormRow(form, "Course", courseSpinner);
        addFormRow(form, "Theta", thetaSpinner);
        addFormRow(form, "Phi", phiSpinner);
        addFormRow(form, "Psi", psiSpinner);
        panel.add(form, BorderLayout.CENTER);

        JButton apply = new JButton("Apply");
        apply.addActionListener(event -> {
            truck.setName(blankToNull(nameField.getText()));
            truck.setPosition(new int[] {
                ((Number) xSpinner.getValue()).intValue(),
                ((Number) ySpinner.getValue()).intValue(),
                ((Number) zSpinner.getValue()).intValue()
            });
            truck.setCourse(((Number) courseSpinner.getValue()).intValue());
            truck.setTheta(((Number) thetaSpinner.getValue()).floatValue());
            truck.setPhi(((Number) phiSpinner.getValue()).floatValue());
            truck.setPsi(((Number) psiSpinner.getValue()).floatValue());
            applyObjectChanges(selected.key(), "Updated truck properties");
        });
        panel.add(apply, BorderLayout.SOUTH);
        return panel;
    }

    private JPanel buildGroundBoxPropertiesPanel(SceneItem selected, TrackDocument.TrackGroundBox groundBox) {
        JPanel panel = new JPanel(new BorderLayout(0, 6));
        JPanel form = new JPanel(new GridLayout(0, 2, 6, 6));
        JSpinner xSpinner = integerSpinner(groundBox.getX(), 0, ViewportDefinition.TRACK_WORLD_SIZE, 16);
        JSpinner ySpinner = integerSpinner(groundBox.getY(), 0, ViewportDefinition.TRACK_WORLD_SIZE, 16);
        JSpinner widthSpinner = integerSpinner(groundBox.getWidth(), 1, 4096, 1);
        JSpinner heightSpinner = integerSpinner(groundBox.getHeight(), 1, 4096, 1);
        JSpinner lowerSpinner = integerSpinner(groundBox.getLower(), -4096, 8192, 16);
        JSpinner upperSpinner = integerSpinner(groundBox.getUpper(), -4096, 8192, 16);

        addFormRow(form, "X", xSpinner);
        addFormRow(form, "Y", ySpinner);
        addFormRow(form, "Width", widthSpinner);
        addFormRow(form, "Height", heightSpinner);
        addFormRow(form, "Lower", lowerSpinner);
        addFormRow(form, "Upper", upperSpinner);
        panel.add(form, BorderLayout.CENTER);

        JButton apply = new JButton("Apply");
        apply.addActionListener(event -> {
            int x = ((Number) xSpinner.getValue()).intValue();
            int y = ((Number) ySpinner.getValue()).intValue();
            int width = ((Number) widthSpinner.getValue()).intValue();
            int height = ((Number) heightSpinner.getValue()).intValue();
            int lower = ((Number) lowerSpinner.getValue()).intValue();
            int upper = ((Number) upperSpinner.getValue()).intValue();
            groundBox.setX(x);
            groundBox.setY(y);
            groundBox.setWidth(width);
            groundBox.setHeight(height);
            groundBox.setLower(lower);
            groundBox.setUpper(upper);
            groundBox.setMidX(x + width / 2);
            groundBox.setMidY(y + height / 2);
            groundBox.setMidZ((lower + upper) / 2);
            applyObjectChanges(selected.key(), "Updated ground box properties");
        });
        panel.add(apply, BorderLayout.SOUTH);
        return panel;
    }

    private void applyObjectChanges(String selectionKey, String statusMessage) {
        refreshLabels();
        rebuildSceneBrowser(selectionKey);
        rerender();
        statusLabel.setText(statusMessage);
    }

    private void showNoEditableProperties(String message) {
        propertiesEditorPanel.removeAll();
        propertiesEditorPanel.add(new JLabel(message), BorderLayout.NORTH);
        propertiesEditorPanel.revalidate();
        propertiesEditorPanel.repaint();
    }

    private boolean selectSceneItemByKey(String selectionKey) {
        for (int i = 0; i < sceneListModel.size(); i++) {
            if (sceneListModel.get(i).key().equals(selectionKey)) {
                sceneList.setSelectedIndex(i);
                return true;
            }
        }
        return false;
    }

    private String currentSelectedKey() {
        SceneItem selected = sceneList.getSelectedValue();
        return selected != null ? selected.key() : null;
    }

    private JMenuItem menuItem(String label, java.awt.event.ActionListener listener) {
        JMenuItem item = new JMenuItem(label);
        item.addActionListener(listener);
        return item;
    }

    private void bindViewportAction(String keystroke, String actionKey, Runnable runnable) {
        viewportPanel.getInputMap(javax.swing.JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke(keystroke), actionKey);
        ActionMap actionMap = viewportPanel.getActionMap();
        actionMap.put(actionKey, new AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent event) {
                runnable.run();
            }
        });
    }

    private void bindViewportKeyStroke(KeyStroke keyStroke, String actionKey, Runnable runnable) {
        if (keyStroke == null) {
            return;
        }
        viewportPanel.getInputMap(javax.swing.JComponent.WHEN_FOCUSED).put(keyStroke, actionKey);
        ActionMap actionMap = viewportPanel.getActionMap();
        actionMap.put(actionKey, new AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent event) {
                runnable.run();
            }
        });
    }

    private JButton toolButton(String label, java.awt.event.ActionListener listener) {
        JButton button = new JButton(label);
        button.setFocusable(false);
        button.setMargin(new Insets(4, 8, 4, 8));
        button.addActionListener(listener);
        return button;
    }

    /** Distance from {@code v} to the nearest integer; 0 on cell boundaries in continuous map space. */
    private static double fractDistToGridInt(double v) {
        double f = v - Math.floor(v);
        return Math.min(f, 1.0 - f);
    }

    private static void addFormRow(JPanel form, String label, JComponent component) {
        form.add(new JLabel(label));
        form.add(component);
    }

    private static JSpinner integerSpinner(int value, int min, int max, int step) {
        return new JSpinner(new SpinnerNumberModel(value, min, max, step));
    }

    private static JSpinner doubleSpinner(double value, double min, double max, double step) {
        return new JSpinner(new SpinnerNumberModel(value, min, max, step));
    }

    private JToggleButton modeToolbarButton(JToggleButton button) {
        button.setFocusable(false);
        return button;
    }

    private static void applySystemLookAndFeel() {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
            // Default look and feel is acceptable for the first shell.
        }
    }

    private static float clamp(float value, float min, float max) {
        if (value < min) {
            return min;
        }
        if (value > max) {
            return max;
        }
        return value;
    }

    private static int clampInt(int value, int min, int max) {
        if (value < min) {
            return min;
        }
        if (value > max) {
            return max;
        }
        return value;
    }

    private static double clampDouble(double value, double min, double max) {
        if (value < min) {
            return min;
        }
        if (value > max) {
            return max;
        }
        return value;
    }

    private static double wrapDegrees(double value) {
        double wrapped = value % 360.0;
        if (wrapped <= -180.0) {
            wrapped += 360.0;
        } else if (wrapped > 180.0) {
            wrapped -= 360.0;
        }
        return wrapped;
    }

    private static String formatPosition(int[] position) {
        if (position == null || position.length < 3) {
            return "<no position>";
        }
        return formatPosition(position[0], position[1], position[2]);
    }

    private static String formatPosition(int x, int y, int z) {
        return "X " + x + ", Y " + y + ", Z " + z;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private static String collapsibleTitle(String title, boolean expanded) {
        return (expanded ? "[-] " : "[+] ") + title;
    }

    private record SceneItem(String key, String type, String title, String summary, int[] focusPosition, Object target) {
        @Override
        public String toString() {
            return type + ": " + title;
        }
    }

    private record SavedLocation(
            int cameraX,
            int cameraY,
            int cameraZ,
            double yawDegrees,
            double pitchDegrees,
            Integer topDownCenterX,
            Integer topDownCenterY) {
    }

    private record LoadingProgress(String message, int percent) {
    }
}
