package com.mtm2.jtraxx.ui;

import com.mtm2.jtraxx.app.TrackDocumentLoader;
import com.mtm2.jtraxx.app.TrackLoadResult;
import com.mtm2.jtraxx.app.TrackViewSupport;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.io.pod.PodAssetExtractor;
import com.mtm2.jtraxx.io.pod.PodTrackExporter;
import com.mtm2.jtraxx.io.txx.TxxTrackWriter;
import com.mtm2.jtraxx.prefs.ApplicationPreferences;
import com.mtm2.jtraxx.render.api.RenderFrame;
import com.mtm2.jtraxx.render.api.ViewportDefinition;
import com.mtm2.jtraxx.render.software.SoftwareMapRenderer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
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
import javax.swing.Scrollable;
import javax.swing.JPopupMenu;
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
import javax.swing.Timer;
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
    private static final String APP_NAME = "JTraxx";
    private static final String APP_VERSION = "0.5.6";
    /** Fallback render size when the viewport panel has not been laid out yet. */
    private static final int DEFAULT_VIEWPORT_WIDTH = 1024;
    private static final int DEFAULT_VIEWPORT_HEIGHT = 768;
    private final SoftwareMapRenderer renderer = new SoftwareMapRenderer();
    private final PodAssetExtractor assetExtractor = new PodAssetExtractor();
    private final PodTrackExporter podTrackExporter = new PodTrackExporter();
    private final TxxTrackWriter txxTrackWriter = new TxxTrackWriter();
    private final BufferedImage appIconImage = UiImageSupport.loadAppIcon();
    private ApplicationPreferences preferences = ApplicationPreferences.load();
    private TrackDocumentLoader loader = new TrackDocumentLoader(preferences);

    private final RenderViewportPanel viewportPanel = new RenderViewportPanel(false);
    private final RenderViewportPanel miniMapPanel = new RenderViewportPanel(true);
    private final JLabel statusLabel = new JLabel("Ready");
    private final JProgressBar loadProgressBar = new JProgressBar(0, 100);
    private final JLabel cameraLocationLabel = new JLabel("X 0  Y 0  Z 0");
    private final JLabel controlsLabel = new JLabel(
            "Keys: A/Z height, </> strafe, Arrows move/turn, PgUp/PgDn pitch, Home north");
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
    private boolean showViewportCoordinateLabel = true;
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
    private final JCheckBox paintModeCheckBox = new JCheckBox("Paint Mode");
    private final JSpinner paintWidthSpinner = new JSpinner(new SpinnerNumberModel(1, 1, 16, 1));
    private final JSpinner paintHeightSpinner = new JSpinner(new SpinnerNumberModel(1, 1, 16, 1));
    private final JLabel paintTextureLabel = new JLabel("Texture: <none>");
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
    private final JPanel propertiesEditorPanel = new JPanel(new BorderLayout());
    private final JButton focusSelectionButton = new JButton("Focus Selected");
    private final JLabel cameraAltitudeLabel = new JLabel("Altitude free");
    private final ButtonGroup courseButtonGroup = new ButtonGroup();
    private final JPanel courseSelectionPanel = new JPanel();
    private JPanel courseSection;
    private JPanel sceneSection;
    private JPanel paintSection;
    private SavedLocation savedLocation;
    private boolean lockViewAltitude;

    private TrackDocument currentDocument;
    private Path currentSource;
    private JMenu recentTracksMenu;
    private JToggleButton sidebarViewToggle;
    private JToggleButton sidebarCameraToggle;
    private Component sidebarViewBody;
    private Component sidebarCameraBody;
    private Timer preferencesFlushTimer;
    private Path currentPatternPath;
    private int currentTrackIndex;
    private Integer topDownCenterX;
    private Integer topDownCenterY;
    private ViewportDefinition.TerrainDisplayMode terrainDisplayMode = ViewportDefinition.TerrainDisplayMode.GRID_ONLY;
    private int selectedCourseIndex;
    private ViewportDefinition.WaterRenderStyle waterRenderStyle = ViewportDefinition.WaterRenderStyle.TEXTURED_TINT;
    private ViewportDefinition.TerrainGridExtentMode terrainGridExtentMode = ViewportDefinition.TerrainGridExtentMode.SQUARE_WORLD_AABB;
    private float displayGamma = 1.0f;
    private boolean viewportResizeRerenderPending;
    private PickOverlay currentPickOverlay;
    private TerrainPick lastTerrainPick;
    private TerrainPick pendingCourseStartPick;
    private String selectedPaintTextureName;
    private int[] textureAreaClipboard;
    private int textureAreaClipboardWidth;
    private int textureAreaClipboardHeight;
    private TrackDocument.TrackBox objectClipboard;

    public JTraxxMainWindow(Path initialPath) {
        super(APP_NAME + " v" + APP_VERSION);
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
        applyPreferencesToControls();
        updateGridModeButtonText();
        updateVisibleGridLabel();
        updateZoomValueLabels();
        bindRenderListeners();
        bindViewportKeyboardControls();
        viewportPanel.setFrameClickListener(this::handleViewportClick);
        viewportPanel.setFrameHoverListener(this::handleViewportHover);
        viewportPanel.setFramePopupListener(this::showViewportPopup);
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
        file.add(disabledMenuItem("New"));
        file.add(menuItem("Open Track...", event -> chooseAndOpenTrack()));
        recentTracksMenu = new JMenu("Load recent tracks");
        file.add(recentTracksMenu);
        refreshRecentTracksMenu();
        file.add(menuItem("Reload Track", event -> reloadTrack()));
        file.add(menuItem("Save TXX As...", event -> saveTxxAs()));
        file.addSeparator();
        file.add(menuItem("Write POD File...", event -> writePodFile()));
        file.addSeparator();
        file.add(menuItem("Export View PNG...", event -> exportCurrentViewport()));
        file.addSeparator();
        file.add(menuItem("Exit", event -> dispose()));

        JMenu edit = new JMenu("Edit");
        edit.add(menuItem("Track Components...", event -> showTrackComponentsDialog()));
        edit.addSeparator();
        edit.add(menuItem("Extract Models and Art...", event -> extractModelsAndArt()));
        edit.addSeparator();
        edit.add(menuItem("Preferences...", event -> showPreferencesDialog()));

        JMenu view = new JMenu("View");
        view.add(menuItem("Perspective View (3D)", event -> setProjectionMode(true)));
        view.add(menuItem("Top Down View (Map)", event -> setProjectionMode(false)));
        view.addSeparator();
        view.add(menuItem("Textures...", event -> showTextureViewer()));
        view.add(menuItem("Models...", event -> showModelViewer()));
        view.add(menuItem("Patterns...", event -> showPatternsDialog()));
        view.addSeparator();
        view.add(menuItem("Cycle Grid", event -> cycleTerrainDisplayMode()));
        view.add(menuItem("Zoom In", event -> adjustZoom(10)));
        view.add(menuItem("Zoom Out", event -> adjustZoom(-10)));
        view.add(menuItem("Reset Camera", event -> resetCameraToTrack()));
        view.addSeparator();
        view.add(menuItem("Track Summary", event -> showTrackSummary()));
        JMenu special = new JMenu("Special");
        special.add(menuItem("Lighting...", event -> lightingDialog.setVisible(true)));
        special.add(menuItem("Weather Mask...", event -> editWeatherMask()));
        special.add(menuItem("Random Terrain...", event -> generateRandomTerrain()));

        JMenu navigation = new JMenu("Navigation");
        navigation.add(menuItem("Save Location", event -> saveCurrentLocation()));
        navigation.add(menuItem("Return To Location", event -> returnToSavedLocation()));
        JCheckBoxMenuItem lockAltitudeItem = new JCheckBoxMenuItem("Lock View Altitude");
        lockAltitudeItem.addActionListener(event -> lockViewAltitude = lockAltitudeItem.isSelected());
        navigation.add(lockAltitudeItem);

        JMenu help = new JMenu("Help");
        help.add(menuItem("Keyboard Shortcuts", event -> showKeyboardShortcutsDialog()));
        help.addSeparator();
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
        JButton newTrackButton = new JButton("New");
        newTrackButton.setFocusable(false);
        newTrackButton.setMargin(new Insets(4, 8, 4, 8));
        newTrackButton.setEnabled(false);
        newTrackButton.setToolTipText("New empty TXX (not implemented yet)");
        toolBar.add(newTrackButton);
        toolBar.add(toolButton("Open", event -> chooseAndOpenTrack()));
        toolBar.add(toolButton("Save", event -> saveTxxAs()));
        toolBar.addSeparator();
        toolBar.add(toolButton("Components", event -> showTrackComponentsDialog()));
        toolBar.add(toolButton("Write POD", event -> writePodFile()));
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

        SidebarScrollContent sidebar = new SidebarScrollContent();
        sidebar.setBorder(BorderFactory.createEmptyBorder(0, 8, 8, 8));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridwidth = GridBagConstraints.REMAINDER;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        gbc.anchor = GridBagConstraints.NORTH;
        int row = 0;

        java.awt.Insets sectionGap = new java.awt.Insets(0, 0, 8, 0);
        JPanel viewSection = collapsibleSection(
                "View", buildViewPanel(), preferences.sidebarViewExpanded(), this::scheduleSidebarPreferencesSave);
        gbc.gridy = row++;
        gbc.insets = sectionGap;
        sidebar.add(viewSection, gbc);
        sidebarViewToggle = (JToggleButton) ((BorderLayout) viewSection.getLayout()).getLayoutComponent(BorderLayout.NORTH);
        sidebarViewBody = ((BorderLayout) viewSection.getLayout()).getLayoutComponent(BorderLayout.CENTER);
        JPanel cameraSection = collapsibleSection(
                "Camera", buildCameraPanel(), preferences.sidebarCameraExpanded(), this::scheduleSidebarPreferencesSave);
        gbc.gridy = row++;
        gbc.insets = sectionGap;
        sidebar.add(cameraSection, gbc);
        sidebarCameraToggle = (JToggleButton) ((BorderLayout) cameraSection.getLayout()).getLayoutComponent(BorderLayout.NORTH);
        sidebarCameraBody = ((BorderLayout) cameraSection.getLayout()).getLayoutComponent(BorderLayout.CENTER);
        sceneSection = collapsibleSection("Scene", buildScenePanel(), false, null, new Color(45, 83, 126));
        gbc.gridy = row++;
        gbc.insets = sectionGap;
        sidebar.add(sceneSection, gbc);
        courseSection = collapsibleSection("Course", buildCoursePanel(), true, null, new Color(45, 83, 126));
        gbc.gridy = row++;
        gbc.insets = sectionGap;
        sidebar.add(courseSection, gbc);
        paintSection = collapsibleSection("Paint", buildPaintPanel(), true, null, new Color(45, 83, 126));
        gbc.gridy = row++;
        gbc.insets = sectionGap;
        sidebar.add(paintSection, gbc);
        gbc.gridy = row++;
        gbc.weighty = 1.0;
        gbc.fill = GridBagConstraints.BOTH;
        gbc.insets = new java.awt.Insets(0, 0, 0, 0);
        sidebar.add(Box.createVerticalGlue(), gbc);

        JScrollPane scrollPane = new JScrollPane(
                sidebar,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scrollPane.getVerticalScrollBar().setUnitIncrement(16);
        scrollPane.setBorder(BorderFactory.createEmptyBorder());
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
        propertiesEditorPanel.add(new JLabel("No editable object selected."), BorderLayout.NORTH);
        panel.add(propertiesEditorPanel, BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildPaintPanel() {
        JPanel panel = new JPanel(new GridLayout(0, 2, 6, 6));
        paintModeCheckBox.addActionListener(event -> {
            if (!paintModeCheckBox.isSelected()) {
                viewportPanel.setCellOverlay(null, null, null, null);
            }
        });
        panel.add(paintModeCheckBox);
        panel.add(new JLabel(""));
        panel.add(new JLabel("Width"));
        panel.add(paintWidthSpinner);
        panel.add(new JLabel("Height"));
        panel.add(paintHeightSpinner);
        paintTextureLabel.setToolTipText("Texture selected from View > Textures or the texture context menu.");
        panel.add(paintTextureLabel);
        JButton choose = new JButton("Textures...");
        choose.addActionListener(event -> showTextureViewer());
        panel.add(choose);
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
        return collapsibleSection(title, body, expanded, null);
    }

    private JPanel collapsibleSection(String title, Component body, boolean expanded, Runnable onExpansionChanged) {
        return collapsibleSection(title, body, expanded, onExpansionChanged, null);
    }

    private JPanel collapsibleSection(
            String title,
            Component body,
            boolean expanded,
            Runnable onExpansionChanged,
            Color headerColor) {
        JPanel section = new JPanel(new BorderLayout());
        section.setBorder(BorderFactory.createEtchedBorder());

        JToggleButton toggle = new JToggleButton();
        toggle.setSelected(expanded);
        toggle.setFocusPainted(false);
        toggle.setHorizontalAlignment(javax.swing.SwingConstants.LEFT);
        if (headerColor != null) {
            toggle.setBackground(headerColor);
            toggle.setForeground(Color.WHITE);
            toggle.setOpaque(true);
        }
        toggle.setText(collapsibleTitle(title, expanded));
        toggle.addActionListener(event -> {
            boolean show = toggle.isSelected();
            body.setVisible(show);
            toggle.setText(collapsibleTitle(title, show));
            section.revalidate();
            if (onExpansionChanged != null) {
                onExpansionChanged.run();
            }
        });

        body.setVisible(expanded);
        section.add(toggle, BorderLayout.NORTH);
        section.add(body, BorderLayout.CENTER);
        return section;
    }

    private void scheduleSidebarPreferencesSave() {
        if (preferencesFlushTimer == null) {
            preferencesFlushTimer = new Timer(400, event -> flushPreferencesSnapshotQuietly());
            preferencesFlushTimer.setRepeats(false);
        }
        preferencesFlushTimer.restart();
    }

    private void flushPreferencesSnapshotQuietly() {
        try {
            preferences = buildPreferencesSnapshotFromMainWindow(
                    preferences.artFolder(),
                    preferences.modelsFolder(),
                    preferences.podFolder(),
                    preferences.sitFolder(),
                    preferences.soundFolder());
            preferences.save();
            loader = new TrackDocumentLoader(preferences);
        } catch (Exception ignored) {
        }
    }

    private ApplicationPreferences buildPreferencesSnapshotFromMainWindow(
            Path artFolder,
            Path modelsFolder,
            Path podFolder,
            Path sitFolder,
            Path soundFolder) {
        return new ApplicationPreferences(
                artFolder,
                modelsFolder,
                podFolder,
                sitFolder,
                soundFolder,
                zoomSlider.getValue(),
                showCoursesCheckBox.isSelected(),
                showObjectsCheckBox.isSelected(),
                showGroundBoxesCheckBox.isSelected(),
                showModelGridCheckBox.isSelected(),
                showGroundBoxGridCheckBox.isSelected(),
                showSelectionText,
                showViewportCoordinateLabel,
                showWaterCheckBox.isSelected(),
                showBackdrop,
                showColliderBoxesCheckBox.isSelected(),
                waterRenderStyle,
                displayGamma,
                terrainGridExtentMode,
                ((Number) cameraXSpinner.getValue()).intValue(),
                ((Number) cameraYSpinner.getValue()).intValue(),
                ((Number) cameraZSpinner.getValue()).intValue(),
                ((Number) yawSpinner.getValue()).doubleValue(),
                ((Number) pitchSpinner.getValue()).doubleValue(),
                lockViewAltitude,
                readSidebarViewExpandedForPersist(),
                readSidebarCameraExpandedForPersist(),
                preferences.recentTrackPaths());
    }

    private boolean readSidebarViewExpandedForPersist() {
        return sidebarViewToggle == null || sidebarViewToggle.isSelected();
    }

    private boolean readSidebarCameraExpandedForPersist() {
        return sidebarCameraToggle != null && sidebarCameraToggle.isSelected();
    }

    private void syncSidebarSectionFromPreferences(
            JToggleButton toggle, Component body, boolean expanded, String title) {
        if (toggle == null || body == null) {
            return;
        }
        toggle.setSelected(expanded);
        body.setVisible(expanded);
        toggle.setText(collapsibleTitle(title, expanded));
        if (body.getParent() instanceof JPanel section) {
            section.revalidate();
        }
    }

    private void bindRenderListeners() {
        ChangeListener rerenderListener = event -> rerender();
        zoomSlider.addChangeListener(event -> updateZoomValueLabels());
        zoomSlider.addChangeListener(rerenderListener);
        zoomSlider.addChangeListener(event -> scheduleSidebarPreferencesSave());
        visibleGridSlider.addChangeListener(event -> {
            updateVisibleGridLabel();
            rerender();
        });
        cameraXSpinner.addChangeListener(rerenderListener);
        cameraXSpinner.addChangeListener(event -> scheduleSidebarPreferencesSave());
        cameraYSpinner.addChangeListener(rerenderListener);
        cameraYSpinner.addChangeListener(event -> scheduleSidebarPreferencesSave());
        cameraZSpinner.addChangeListener(rerenderListener);
        cameraZSpinner.addChangeListener(event -> scheduleSidebarPreferencesSave());
        yawSpinner.addChangeListener(rerenderListener);
        yawSpinner.addChangeListener(event -> scheduleSidebarPreferencesSave());
        pitchSpinner.addChangeListener(rerenderListener);
        pitchSpinner.addChangeListener(event -> scheduleSidebarPreferencesSave());
        showCoursesCheckBox.addActionListener(event -> rerender());
        showCoursesCheckBox.addActionListener(event -> scheduleSidebarPreferencesSave());
        alwaysShowMainCourseCheckBox.addActionListener(event -> rerender());
        showObjectsCheckBox.addActionListener(event -> rerender());
        showObjectsCheckBox.addActionListener(event -> scheduleSidebarPreferencesSave());
        showGroundBoxesCheckBox.addActionListener(event -> rerender());
        showGroundBoxesCheckBox.addActionListener(event -> scheduleSidebarPreferencesSave());
        showModelGridCheckBox.addActionListener(event -> rerender());
        showModelGridCheckBox.addActionListener(event -> scheduleSidebarPreferencesSave());
        showGroundBoxGridCheckBox.addActionListener(event -> rerender());
        showGroundBoxGridCheckBox.addActionListener(event -> scheduleSidebarPreferencesSave());
        showColliderBoxesCheckBox.addActionListener(event -> rerender());
        showColliderBoxesCheckBox.addActionListener(event -> scheduleSidebarPreferencesSave());
        showWaterCheckBox.addActionListener(event -> rerender());
        showWaterCheckBox.addActionListener(event -> scheduleSidebarPreferencesSave());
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
        bindObjectEditKeys();
        bindViewportKeyStroke(KeyStroke.getKeyStroke(KeyEvent.VK_COMMA, 0), "camera-strafe-left-oem-comma", () ->
                moveCameraRelative(0.0, -1.0, 0.0));
        bindViewportKeyStroke(KeyStroke.getKeyStroke(KeyEvent.VK_PERIOD, 0), "camera-strafe-right-oem-period", () ->
                moveCameraRelative(0.0, 1.0, 0.0));
        bindViewportAction("typed 1", "object-resize-one", () -> resizeSelectedBoxOrNoop(0, -1));
        bindViewportAction("typed 2", "object-resize-two-or-camera", () -> {
            if (!resizeSelectedBoxOrNoop(0, 1)) {
                moveCameraRelative(-1.0, 0.0, 0.0);
            }
        });
        bindViewportAction("typed 8", "camera-forward-eight", () -> moveCameraRelative(1.0, 0.0, 0.0));
        bindViewportAction("typed 4", "object-resize-four-or-camera", () -> {
            if (!resizeSelectedBoxOrNoop(1, 1)) {
                nudgeYaw(-6.0);
            }
        });
        bindViewportAction("typed 6", "object-resize-six-or-camera", () -> {
            if (!resizeSelectedBoxOrNoop(2, 1)) {
                nudgeYaw(6.0);
            }
        });
        bindViewportAction("typed 3", "object-resize-three-or-camera", () -> {
            if (!resizeSelectedBoxOrNoop(1, -1)) {
                nudgePitch(-3.0);
            }
        });
        bindViewportAction("typed 9", "camera-pitch-up-nine", () -> nudgePitch(3.0));
        bindViewportAction("typed 5", "object-resize-five-or-camera", () -> {
            if (!resizeSelectedBoxOrNoop(2, -1)) {
                levelPitch();
            }
        });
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

    private void bindObjectEditKeys() {
        bindObjectKey(KeyEvent.VK_S, "object-raise", () -> nudgeSelectedObjectZ(objectVerticalStep(), 1));
        bindObjectKey(KeyEvent.VK_X, "object-lower", () -> nudgeSelectedObjectZ(objectVerticalStep(), -1));
        bindObjectKey(KeyEvent.VK_D, "object-move-left", () -> nudgeSelectedObjectXY(-objectMoveStep(), 0));
        bindObjectKey(KeyEvent.VK_F, "object-move-right", () -> nudgeSelectedObjectXY(objectMoveStep(), 0));
        bindObjectKey(KeyEvent.VK_C, "object-move-back", () -> nudgeSelectedObjectXY(0, -objectMoveStep()));
        bindObjectKey(KeyEvent.VK_V, "object-move-forward", () -> nudgeSelectedObjectXY(0, objectMoveStep()));
        bindObjectKey(KeyEvent.VK_G, "object-tilt-theta-plus", () -> nudgeSelectedBoxAngle("theta", objectAngleStep()));
        bindObjectKey(KeyEvent.VK_H, "object-tilt-theta-minus", () -> nudgeSelectedBoxAngle("theta", -objectAngleStep()));
        bindObjectKey(KeyEvent.VK_B, "object-tilt-phi-plus", () -> nudgeSelectedBoxAngle("phi", objectAngleStep()));
        bindObjectKey(KeyEvent.VK_N, "object-tilt-phi-minus", () -> nudgeSelectedBoxAngle("phi", -objectAngleStep()));
        bindObjectKey(KeyEvent.VK_R, "object-rotate-left", () -> nudgeSelectedBoxAngle("psi", -objectRotateStep()));
        bindObjectKey(KeyEvent.VK_T, "object-rotate-right", () -> nudgeSelectedBoxAngle("psi", objectRotateStep()));
        bindObjectKey(KeyEvent.VK_OPEN_BRACKET, "object-oem-raise", () -> nudgeSelectedObjectZ(objectVerticalStep(), 1));
        bindObjectKey(KeyEvent.VK_CLOSE_BRACKET, "object-oem-lower", () -> nudgeSelectedObjectZ(objectVerticalStep(), -1));
        bindObjectKey(KeyEvent.VK_EQUALS, "object-plus-raise", () -> nudgeSelectedObjectZ(objectVerticalStep(), 1));
        bindObjectKey(KeyEvent.VK_MINUS, "object-minus-lower", () -> nudgeSelectedObjectZ(objectVerticalStep(), -1));
        bindViewportKeyStroke(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "object-properties-enter", this::showSelectedObjectProperties);
        bindViewportKeyStroke(KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0), "object-delete", this::deleteSelectedObjectOrGroundBox);
        bindObjectResizeKey(KeyEvent.VK_1, 0, -1);
        bindObjectResizeKey(KeyEvent.VK_2, 0, 1);
        bindObjectResizeKey(KeyEvent.VK_3, 1, -1);
        bindObjectResizeKey(KeyEvent.VK_4, 1, 1);
        bindObjectResizeKey(KeyEvent.VK_5, 2, -1);
        bindObjectResizeKey(KeyEvent.VK_6, 2, 1);
    }

    private void bindObjectKey(int keyCode, String name, Runnable action) {
        bindViewportKeyStroke(KeyStroke.getKeyStroke(keyCode, 0), name, action);
        bindViewportKeyStroke(KeyStroke.getKeyStroke(keyCode, KeyEvent.SHIFT_DOWN_MASK), name + "-shift", action);
        bindViewportKeyStroke(KeyStroke.getKeyStroke(keyCode, KeyEvent.CTRL_DOWN_MASK), name + "-ctrl", action);
        bindViewportKeyStroke(
                KeyStroke.getKeyStroke(keyCode, KeyEvent.CTRL_DOWN_MASK | KeyEvent.SHIFT_DOWN_MASK),
                name + "-ctrl-shift",
                action);
    }

    private void bindObjectResizeKey(int keyCode, int dimension, int direction) {
        bindViewportKeyStroke(
                KeyStroke.getKeyStroke(keyCode, KeyEvent.SHIFT_DOWN_MASK),
                "object-resize-" + keyCode + "-shift",
                () -> resizeSelectedBox(dimension, direction, 10));
        bindViewportKeyStroke(
                KeyStroke.getKeyStroke(keyCode, KeyEvent.CTRL_DOWN_MASK | KeyEvent.SHIFT_DOWN_MASK),
                "object-resize-" + keyCode + "-ctrl-shift",
                () -> resizeSelectedBox(dimension, direction, 25));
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
            item.addActionListener(event -> openRecentTrack(toOpen));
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
            try {
                preferences = buildPreferencesSnapshotFromMainWindow(
                                preferences.artFolder(),
                                preferences.modelsFolder(),
                                preferences.podFolder(),
                                preferences.sitFolder(),
                                preferences.soundFolder())
                        .withoutRecentTrack(path);
                preferences.save();
                loader = new TrackDocumentLoader(preferences);
            } catch (Exception ignored) {
            }
            refreshRecentTracksMenu();
            return;
        }
        openTrack(path);
    }

    private void recordRecentTrackPath(Path path) {
        if (path == null) {
            return;
        }
        String lower = path.getFileName().toString().toLowerCase(Locale.ROOT);
        if (!lower.endsWith(".pod") && !lower.endsWith(".txx") && !lower.endsWith(".sit")) {
            return;
        }
        try {
            preferences = buildPreferencesSnapshotFromMainWindow(
                            preferences.artFolder(),
                            preferences.modelsFolder(),
                            preferences.podFolder(),
                            preferences.sitFolder(),
                            preferences.soundFolder())
                    .withRecentTrackLoaded(path);
            preferences.save();
            loader = new TrackDocumentLoader(preferences);
        } catch (Exception ignored) {
        }
        refreshRecentTracksMenu();
    }

    private void chooseAndOpenTrack() {
        JFileChooser chooser = new JFileChooser(folderOrNull(currentSource != null ? currentSource.getParent() : preferences.podFolder()));
        chooser.setFileFilter(new FileNameExtensionFilter("MTM tracks (*.pod, *.txx, *.sit)", "pod", "txx", "sit"));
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

    private void extractModelsAndArt() {
        JFileChooser podChooser = new JFileChooser(folderOrNull(currentSource != null ? currentSource.getParent() : preferences.podFolder()));
        podChooser.setFileFilter(new FileNameExtensionFilter("POD archives (*.pod)", "pod"));
        if (currentSource != null && currentSource.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".pod")) {
            podChooser.setSelectedFile(currentSource.toFile());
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
        new SwingWorker<PodAssetExtractor.ExtractionResult, LoadingProgress>() {
            @Override
            protected PodAssetExtractor.ExtractionResult doInBackground() throws Exception {
                publish(new LoadingProgress("Reading POD archive", 10));
                PodAssetExtractor.ExtractionResult result = assetExtractor.extractModelsAndArt(podPath, outputFolder);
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
                    PodAssetExtractor.ExtractionResult result = get();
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

    private void saveTxxAs() {
        if (currentDocument == null) {
            showPlaceholder("Load a track before saving a TXX file.");
            return;
        }
        JFileChooser chooser = new JFileChooser(folderOrNull(currentSource != null ? currentSource.getParent() : preferences.podFolder()));
        String baseName = currentSource != null ? currentSource.getFileName().toString() : "track";
        int dot = baseName.lastIndexOf('.');
        if (dot >= 0) {
            baseName = baseName.substring(0, dot);
        }
        chooser.setSelectedFile(new File(baseName + ".txx"));
        chooser.setFileFilter(new FileNameExtensionFilter("Traxx working file (*.txx)", "txx"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        try {
            txxTrackWriter.write(currentDocument, chooser.getSelectedFile().toPath());
            statusLabel.setText("Saved " + chooser.getSelectedFile().getName());
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Save TXX", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void writePodFile() {
        if (currentDocument == null) {
            showPlaceholder("Load a track before writing a POD file.");
            return;
        }
        JFileChooser chooser = new JFileChooser(folderOrNull(currentSource != null ? currentSource.getParent() : preferences.podFolder()));
        String baseName = currentSource != null ? currentSource.getFileName().toString() : "track";
        int dot = baseName.lastIndexOf('.');
        if (dot >= 0) {
            baseName = baseName.substring(0, dot);
        }
        chooser.setSelectedFile(new File(baseName + ".pod"));
        chooser.setFileFilter(new FileNameExtensionFilter("POD archive (*.pod)", "pod"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        try {
            podTrackExporter.write(currentDocument, chooser.getSelectedFile().toPath());
            statusLabel.setText("Wrote " + chooser.getSelectedFile().getName());
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Write POD File", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void exportCurrentViewport() {
        if (currentDocument == null) {
            showPlaceholder("Load a track before exporting the viewport.");
            return;
        }
        JFileChooser chooser = new JFileChooser(folderOrNull(currentSource != null ? currentSource.getParent() : preferences.podFolder()));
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

    private void editWeatherMask() {
        if (currentDocument == null) {
            showPlaceholder("Load a track before editing the weather mask.");
            return;
        }
        WeatherMaskDialog dialog = new WeatherMaskDialog(this, currentDocument.getWeatherMask());
        if (dialog.showDialog()) {
            currentDocument.setWeatherMask(dialog.mask());
            statusLabel.setText("Updated weather mask");
            viewportPanel.requestFocusInWindow();
        }
    }

    private void generateRandomTerrain() {
        if (currentDocument == null) {
            showPlaceholder("Load a track before generating terrain.");
            return;
        }
        RandomTerrainDialog dialog = new RandomTerrainDialog(this);
        if (dialog.showDialog()) {
            currentDocument.getTerrain().setRawData(dialog.terrain());
            statusLabel.setText("Generated random terrain");
            rerender();
            viewportPanel.requestFocusInWindow();
        }
    }

    private void insertBoxAtLastPick() {
        if (currentDocument == null) {
            showPlaceholder("Load a track before inserting a box.");
            return;
        }
        if (lastTerrainPick == null) {
            showPlaceholder("Click a terrain cell in the viewport first.");
            return;
        }
        TrackDocument.TrackBox box = new TrackDocument.TrackBox();
        box.setPosition(new int[] { lastTerrainPick.worldX(), lastTerrainPick.worldY(), lastTerrainPick.altitude() });
        box.setLength(64);
        box.setWidth(64);
        box.setHeight(64);
        box.setMass(1.0f);
        box.setType(0);
        box.setPriority(0);
        currentDocument.getBoxes().add(box);
        String key = "box:" + (currentDocument.getBoxes().size() - 1);
        rebuildSceneBrowser(key);
        objectsModeButton.setSelected(true);
        updateModePanelsVisibility();
        rerender();
        statusLabel.setText("Inserted box at " + lastTerrainPick.label());
    }

    private void insertGroundBoxAtLastPick() {
        if (currentDocument == null) {
            showPlaceholder("Load a track before inserting a ground box.");
            return;
        }
        if (lastTerrainPick == null) {
            showPlaceholder("Click a terrain cell in the viewport first.");
            return;
        }
        TrackDocument.TrackGroundBox groundBox = new TrackDocument.TrackGroundBox();
        groundBox.setX(lastTerrainPick.gridX());
        groundBox.setY(lastTerrainPick.gridY());
        groundBox.setWidth(1);
        groundBox.setHeight(1);
        groundBox.setLower(lastTerrainPick.altitude());
        groundBox.setUpper(Math.min(255, lastTerrainPick.altitude() + 32));
        groundBox.setFaceTexture(new int[6]);
        updateGroundBoxDerivedFields(groundBox);
        currentDocument.getGroundBoxes().add(groundBox);
        String key = "groundBox:" + (currentDocument.getGroundBoxes().size() - 1);
        rebuildSceneBrowser(key);
        groundBoxesModeButton.setSelected(true);
        updateModePanelsVisibility();
        rerender();
        statusLabel.setText("Inserted ground box at " + lastTerrainPick.label());
    }

    private void deleteSelectedObject() {
        SceneItem selected = sceneList.getSelectedValue();
        if (selected == null || currentDocument == null) {
            return;
        }
        if (selected.key().startsWith("box:")) {
            int index = parseSceneIndex(selected.key());
            if (index >= 0 && index < currentDocument.getBoxes().size()) {
                currentDocument.getBoxes().remove(index);
                rebuildSceneBrowser(null);
                rerender();
                statusLabel.setText("Deleted box #" + index);
            }
        } else if (selected.key().startsWith("truck:")) {
            int index = parseSceneIndex(selected.key());
            if (index >= 0 && index < currentDocument.getTrucks().size()) {
                currentDocument.getTrucks().remove(index);
                rebuildSceneBrowser(null);
                rerender();
                statusLabel.setText("Deleted truck #" + index);
            }
        }
    }

    private void showSelectedObjectProperties() {
        SceneItem selected = sceneList.getSelectedValue();
        if (selected == null) {
            return;
        }
        if (selected.target() instanceof TrackDocument.TrackBox box) {
            ObjectPropertiesDialog dialog = new ObjectPropertiesDialog(this, box);
            if (dialog.showDialog()) {
                applyObjectChanges(selected.key(), "Updated object properties");
            }
        } else if (selected.target() instanceof TrackDocument.TrackGroundBox) {
            showPlaceholder("Ground box properties window is not restored yet.");
        } else {
            showPlaceholder("No object properties are available for " + selected.title() + ".");
        }
    }

    private void copySelectedObject() {
        SceneItem selected = sceneList.getSelectedValue();
        if (selected != null && selected.target() instanceof TrackDocument.TrackBox box) {
            objectClipboard = copyBox(box);
            statusLabel.setText("Copied " + selected.title());
        }
    }

    private void pasteObjectAtLastPick() {
        if (currentDocument == null || objectClipboard == null || lastTerrainPick == null) {
            return;
        }
        TrackDocument.TrackBox copy = copyBox(objectClipboard);
        copy.setPosition(new int[] { lastTerrainPick.worldX(), lastTerrainPick.worldY(), lastTerrainPick.altitude() });
        currentDocument.getBoxes().add(copy);
        String key = "box:" + (currentDocument.getBoxes().size() - 1);
        rebuildSceneBrowser(key);
        rerender();
        statusLabel.setText("Pasted object at " + lastTerrainPick.label());
    }

    private void deleteSelectedObjectOrGroundBox() {
        SceneItem selected = sceneList.getSelectedValue();
        if (selected != null && selected.target() instanceof TrackDocument.TrackGroundBox) {
            int index = parseSceneIndex(selected.key());
            if (index >= 0 && index < currentDocument.getGroundBoxes().size()) {
                currentDocument.getGroundBoxes().remove(index);
                rebuildSceneBrowser(null);
                rerender();
                statusLabel.setText("Deleted ground box #" + index);
            }
            return;
        }
        deleteSelectedObject();
    }

    private boolean nudgeSelectedObjectXY(int dx, int dy) {
        SceneItem selected = sceneList.getSelectedValue();
        if (selected == null) {
            return false;
        }
        if (selected.target() instanceof TrackDocument.TrackBox box) {
            int[] position = box.getPosition();
            box.setPosition(new int[] {
                clampInt(position[0] + dx, 0, ViewportDefinition.TRACK_WORLD_SIZE),
                clampInt(position[1] + dy, 0, ViewportDefinition.TRACK_WORLD_SIZE),
                position[2]
            });
            applyObjectChanges(selected.key(), "Moved " + selected.title());
            return true;
        }
        if (selected.target() instanceof TrackDocument.TrackGroundBox groundBox) {
            int cellDx = Integer.compare(dx, 0);
            int cellDy = Integer.compare(dy, 0);
            groundBox.setX(clampInt(groundBox.getX() + cellDx, 0, 255));
            groundBox.setY(clampInt(groundBox.getY() + cellDy, 0, 255));
            updateGroundBoxDerivedFields(groundBox);
            applyObjectChanges(selected.key(), "Moved " + selected.title());
            return true;
        }
        return false;
    }

    private boolean nudgeSelectedObjectZ(int step, int direction) {
        SceneItem selected = sceneList.getSelectedValue();
        if (selected == null) {
            return false;
        }
        int delta = step * direction;
        if (selected.target() instanceof TrackDocument.TrackBox box) {
            int[] position = box.getPosition();
            box.setPosition(new int[] { position[0], position[1], clampInt(position[2] + delta, -4096, 8192) });
            applyObjectChanges(selected.key(), "Changed altitude for " + selected.title());
            return true;
        }
        if (selected.target() instanceof TrackDocument.TrackGroundBox groundBox) {
            groundBox.setLower(clampInt(groundBox.getLower() + delta, -4096, 8192));
            groundBox.setUpper(clampInt(groundBox.getUpper() + delta, -4096, 8192));
            updateGroundBoxDerivedFields(groundBox);
            applyObjectChanges(selected.key(), "Changed altitude for " + selected.title());
            return true;
        }
        return false;
    }

    private boolean nudgeSelectedBoxAngle(String axis, double delta) {
        SceneItem selected = sceneList.getSelectedValue();
        if (selected == null || !(selected.target() instanceof TrackDocument.TrackBox box)) {
            return false;
        }
        if ("theta".equals(axis)) {
            box.setTheta((float) normalizeDegrees(box.getTheta() + delta));
        } else if ("phi".equals(axis)) {
            box.setPhi((float) normalizeDegrees(box.getPhi() + delta));
        } else {
            box.setPsi((float) normalizeDegrees(box.getPsi() + delta));
        }
        applyObjectChanges(selected.key(), "Rotated " + selected.title());
        return true;
    }

    private boolean resizeSelectedBoxOrNoop(int dimension, int direction) {
        return resizeSelectedBox(dimension, direction, 1);
    }

    private boolean resizeSelectedBox(int dimension, int direction, int multiplier) {
        SceneItem selected = sceneList.getSelectedValue();
        if (selected == null || !(selected.target() instanceof TrackDocument.TrackBox box)) {
            return false;
        }
        int delta = direction * Math.max(1, multiplier);
        if (dimension == 0) {
            box.setLength(Math.max(1, box.getLength() + delta));
        } else if (dimension == 1) {
            box.setWidth(Math.max(1, box.getWidth() + delta));
        } else {
            box.setHeight(Math.max(1, box.getHeight() + delta));
        }
        applyObjectChanges(selected.key(), "Resized " + selected.title());
        return true;
    }

    private int objectVerticalStep() {
        int modifiers = currentKeyModifiers();
        if ((modifiers & KeyEvent.CTRL_DOWN_MASK) != 0 && (modifiers & KeyEvent.SHIFT_DOWN_MASK) != 0) {
            return 2;
        }
        if ((modifiers & KeyEvent.SHIFT_DOWN_MASK) != 0) {
            return 64;
        }
        return 16;
    }

    private int objectMoveStep() {
        int modifiers = currentKeyModifiers();
        if ((modifiers & KeyEvent.CTRL_DOWN_MASK) != 0 && (modifiers & KeyEvent.SHIFT_DOWN_MASK) != 0) {
            return 128;
        }
        if ((modifiers & KeyEvent.SHIFT_DOWN_MASK) != 0) {
            return 64;
        }
        return 16;
    }

    private double objectAngleStep() {
        int modifiers = currentKeyModifiers();
        if ((modifiers & KeyEvent.CTRL_DOWN_MASK) != 0 && (modifiers & KeyEvent.SHIFT_DOWN_MASK) != 0) {
            return 0.25;
        }
        if ((modifiers & KeyEvent.SHIFT_DOWN_MASK) != 0) {
            return 1.0;
        }
        return 2.0;
    }

    private double objectRotateStep() {
        int modifiers = currentKeyModifiers();
        if ((modifiers & KeyEvent.CTRL_DOWN_MASK) != 0 && (modifiers & KeyEvent.SHIFT_DOWN_MASK) != 0) {
            return 0.25;
        }
        if ((modifiers & KeyEvent.CTRL_DOWN_MASK) != 0) {
            return 1.0;
        }
        if ((modifiers & KeyEvent.SHIFT_DOWN_MASK) != 0) {
            return 15.0;
        }
        return 5.0;
    }

    private static int currentKeyModifiers() {
        java.awt.AWTEvent event = java.awt.EventQueue.getCurrentEvent();
        if (event instanceof KeyEvent keyEvent) {
            return keyEvent.getModifiersEx();
        }
        if (event instanceof java.awt.event.ActionEvent actionEvent) {
            int oldModifiers = actionEvent.getModifiers();
            int modifiers = 0;
            if ((oldModifiers & java.awt.event.ActionEvent.SHIFT_MASK) != 0) {
                modifiers |= KeyEvent.SHIFT_DOWN_MASK;
            }
            if ((oldModifiers & java.awt.event.ActionEvent.CTRL_MASK) != 0) {
                modifiers |= KeyEvent.CTRL_DOWN_MASK;
            }
            return modifiers;
        }
        return 0;
    }

    private static double normalizeDegrees(double value) {
        double result = value % 360.0;
        if (result > 180.0) {
            result -= 360.0;
        } else if (result < -180.0) {
            result += 360.0;
        }
        return result;
    }

    private void paintLastPickWithSelectedTexture() {
        if (currentDocument == null) {
            showPlaceholder("Load a track before painting terrain.");
            return;
        }
        if (lastTerrainPick == null) {
            showPlaceholder("Click a terrain cell in the viewport first.");
            return;
        }
        int textureIndex = selectedPaintTextureIndex();
        if (textureIndex < 0) {
            showPlaceholder("Select a texture in the Textures viewer first.");
            return;
        }
        paintTextureArea(lastTerrainPick.gridX(), lastTerrainPick.gridY(), paintWidth(), paintHeight(), textureIndex);
        texturesModeButton.setSelected(true);
        rerender();
        statusLabel.setText("Painted " + lastTerrainPick.label() + " with " + selectedPaintTextureName);
    }

    private void paintTextureArea(int startX, int startY, int areaWidth, int areaHeight, int textureIndex) {
        byte[] clr = currentDocument.getTerrain().getClrData();
        if (clr == null || clr.length < 256 * 256 * 2) {
            clr = new byte[256 * 256 * 2];
            currentDocument.getTerrain().setClrData(clr);
        }
        for (int y = 0; y < areaHeight; y++) {
            for (int x = 0; x < areaWidth; x++) {
                int gridX = startX + x;
                int gridY = startY + y;
                if (gridX < 0 || gridX > 255 || gridY < 0 || gridY > 255) {
                    continue;
                }
                int offset = (gridX + gridY * 256) * 2;
                int previous = Byte.toUnsignedInt(clr[offset]) | (Byte.toUnsignedInt(clr[offset + 1]) << 8);
                int next = (previous & 0xF000) | (textureIndex & 0x0FFF);
                clr[offset] = (byte) (next & 0xFF);
                clr[offset + 1] = (byte) ((next >>> 8) & 0xFF);
            }
        }
    }

    private void showTextureViewer() {
        if (currentDocument == null) {
            showPlaceholder("No track is loaded yet.");
            return;
        }
        TextureViewerDialog dialog = new TextureViewerDialog(
                this, currentDocument, preferences.artFolder(), selectedPaintTextureName, renderer::invalidateTextureArgbCaches);
        if (dialog.showDialog()) {
            selectedPaintTextureName = dialog.appliedTextureName();
            updatePaintTextureLabel();
            refreshLabels();
            rerender();
            statusLabel.setText("Updated textures");
            viewportPanel.requestFocusInWindow();
        }
    }

    private void showModelViewer() {
        if (currentDocument == null) {
            showPlaceholder("No track is loaded yet.");
            return;
        }
        ModelViewerDialog dialog = new ModelViewerDialog(this, currentDocument, preferences.modelsFolder(), preferences.artFolder());
        if (dialog.showDialog()) {
            String appliedModel = dialog.appliedModelName();
            SceneItem selected = sceneList.getSelectedValue();
            if (appliedModel != null && selected != null && selected.target() instanceof TrackDocument.TrackBox box) {
                box.setModelName(appliedModel);
                applyObjectChanges(selected.key(), "Assigned " + appliedModel + " to box");
            } else {
                refreshLabels();
                rebuildSceneBrowser(currentSelectedKey());
                rerender();
                statusLabel.setText("Updated models");
            }
            viewportPanel.requestFocusInWindow();
        }
    }

    private void showPatternsDialog() {
        PatternsDialog dialog = new PatternsDialog(this, currentPatternPath != null ? currentPatternPath : defaultPatternPath());
        dialog.showDialog();
        if (dialog.currentPath() != null) {
            currentPatternPath = dialog.currentPath();
        }
        viewportPanel.requestFocusInWindow();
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
                "%s v%s (Apr 24 2026) by Kmaster%nInspired by the work of Traxx team%n(c)1997 SoftParts%n(c)2005 Richard Borchard III%nwww.mtm2.com%n",
                APP_NAME,
                APP_VERSION));
        aboutText.setEditable(false);
        aboutText.setOpaque(false);
        aboutText.setFont(UIManager.getFont("Label.font"));
        panel.add(aboutText, BorderLayout.CENTER);

        JOptionPane.showMessageDialog(this, panel, "About JTraxx", JOptionPane.INFORMATION_MESSAGE);
    }

    private void showKeyboardShortcutsDialog() {
        JTextArea area = new JTextArea("""
                View
                  A / Z: zoom in / out
                  Arrow keys: move camera or pan map
                  Shift + Arrow keys: faster move or pan
                  Page Up / Page Down: pitch camera up / down
                  Home or 7: face north
                  2 / 8: move backward / forward
                  4 / 6: yaw left / right
                  3 / 9: pitch down / up
                  5: level pitch
                  , / .: strafe left / right

                Object editing
                  Right-click object/terrain: object context menu
                  Enter: object properties
                  Delete: delete selected object or ground box
                  S / X: raise / lower object
                  D / F / C / V: move object
                  G / H / B / N: tilt object
                  R / T: rotate object
                  1 / 2: shrink / grow length
                  3 / 4: shrink / grow width
                  5 / 6: shrink / grow height
                  Shift: faster move/rotate or 10x resize
                  Ctrl + Shift: fine raise/lower/tilt, faster move, or 25x resize
                  [ / ] or + / -: raise / lower object or ground box

                Texture editing
                  Texture mode enables Paint Mode by default
                  Left-click terrain: paint selected texture
                  Right-click terrain: texture edit menu
                  Ctrl+R: rotate single texture
                  Ctrl+M: mirror single texture
                  R: rotate paint area
                  M: mirror paint area
                  Ctrl+V: paste copied texture area

                Course editing
                  Click terrain once: set segment start
                  Click terrain again: add segment end
                """);
        area.setEditable(false);
        area.setLineWrap(false);
        area.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        JScrollPane scroll = new JScrollPane(area);
        scroll.setPreferredSize(new Dimension(520, 520));
        JOptionPane.showMessageDialog(this, scroll, "Keyboard Shortcuts", JOptionPane.INFORMATION_MESSAGE);
    }

    private void showPreferencesDialog() {
        JDialog dialog = new JDialog(this, "Preferences", true);
        dialog.setResizable(false);
        dialog.setLayout(new BorderLayout(8, 8));

        JPanel content = new JPanel(new GridLayout(1, 3, 10, 0));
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
        JCheckBox dialogShowViewportCoordinateLabel =
                new JCheckBox("Show cell coordinates (3D viewport)", showViewportCoordinateLabel);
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
        viewPanel.add(dialogShowViewportCoordinateLabel);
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

        JPanel foldersPanel = new JPanel(new GridLayout(0, 3, 6, 6));
        foldersPanel.setBorder(BorderFactory.createTitledBorder("Folders"));
        JTextField artFolderField = pathField(preferences.artFolder());
        JTextField modelsFolderField = pathField(preferences.modelsFolder());
        JTextField podFolderField = pathField(preferences.podFolder());
        JTextField sitFolderField = pathField(preferences.sitFolder());
        JTextField soundFolderField = pathField(preferences.soundFolder());
        addFolderRow(foldersPanel, "ART", artFolderField);
        addFolderRow(foldersPanel, "MODELS", modelsFolderField);
        addFolderRow(foldersPanel, "POD", podFolderField);
        addFolderRow(foldersPanel, "SIT", sitFolderField);
        addFolderRow(foldersPanel, "Sound", soundFolderField);

        content.add(viewPanel);
        content.add(cameraPanel);
        content.add(foldersPanel);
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
            showViewportCoordinateLabel = dialogShowViewportCoordinateLabel.isSelected();
            viewportPanel.setSelectionOverlayVisible(showViewportCoordinateLabel);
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
            preferences = preferencesFromControls(
                    artFolderField,
                    modelsFolderField,
                    podFolderField,
                    sitFolderField,
                    soundFolderField);
            loader = new TrackDocumentLoader(preferences);
            try {
                preferences.save();
                statusLabel.setText("Saved preferences to " + ApplicationPreferences.preferencesPath());
            } catch (IOException ex) {
                JOptionPane.showMessageDialog(
                        this,
                        "Preferences were applied but could not be saved:\n" + ex.getMessage(),
                        "Preferences",
                        JOptionPane.ERROR_MESSAGE);
            }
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
        if (currentEditorMode() == ViewportDefinition.EditorMode.TEXTURES) {
            paintModeCheckBox.setSelected(true);
        } else {
            viewportPanel.setCellOverlay(null, null, null, null);
        }
        updateModePanelsVisibility();
        rerender();
    }

    private void updateModePanelsVisibility() {
        boolean courseMode = currentEditorMode() == ViewportDefinition.EditorMode.COURSE;
        boolean objectsMode = currentEditorMode() == ViewportDefinition.EditorMode.OBJECTS;
        boolean texturesMode = currentEditorMode() == ViewportDefinition.EditorMode.TEXTURES;
        if (courseSection != null) {
            courseSection.setVisible(courseMode);
        }
        if (sceneSection != null) {
            sceneSection.setVisible(objectsMode);
        }
        if (paintSection != null) {
            paintSection.setVisible(texturesMode);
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

    private void handleViewportClick(int frameX, int frameY) {
        if (currentDocument == null) {
            return;
        }
        ViewportDefinition viewport = createCurrentViewport();
        PickResult scenePick = pickSceneItem(viewport, frameX, frameY);
        if (scenePick != null) {
            selectSceneItemByKey(scenePick.selectionKey());
            currentPickOverlay = new PickOverlay(frameX, frameY, scenePick.label());
            viewportPanel.setSelectionOverlay(frameX, frameY, scenePick.label());
            statusLabel.setText("Selected " + scenePick.label());
            return;
        }

        TerrainPick terrainPick = pickTerrain(viewport, frameX, frameY);
            if (terrainPick != null) {
            lastTerrainPick = terrainPick;
            currentPickOverlay = new PickOverlay(frameX, frameY, terrainPick.label());
            viewportPanel.setSelectionOverlay(frameX, frameY, terrainPick.label());
            statusLabel.setText(terrainPick.status());
            if (currentEditorMode() == ViewportDefinition.EditorMode.COURSE) {
                addCoursePick(terrainPick);
                return;
            }
            if (currentEditorMode() == ViewportDefinition.EditorMode.TEXTURES) {
                if (paintModeCheckBox.isSelected()) {
                    paintLastPickWithSelectedTexture();
                }
                return;
            }
            if (currentEditorMode() == ViewportDefinition.EditorMode.GROUND_BOXES) {
                selectGroundBoxAtCell(terrainPick.gridX(), terrainPick.gridY());
            }
        }
    }

    private void handleViewportHover(int frameX, int frameY) {
        if (currentDocument == null || frameX < 0 || frameY < 0
                || currentEditorMode() != ViewportDefinition.EditorMode.TEXTURES
                || !paintModeCheckBox.isSelected()) {
            viewportPanel.setCellOverlay(null, null, null, null);
            return;
        }
        ViewportDefinition viewport = createCurrentViewport();
        TerrainPick pick = pickTerrain(viewport, frameX, frameY);
        if (pick == null) {
            viewportPanel.setCellOverlay(null, null, null, null);
            return;
        }
        lastTerrainPick = pick;
        int[][] red = projectPaintArea(viewport, pick.gridX(), pick.gridY(), paintWidth(), paintHeight(), true);
        int[][] purple = projectPaintArea(viewport, pick.gridX(), pick.gridY(), paintWidth(), paintHeight(), false);
        if (red != null && purple != null) {
            viewportPanel.setCellOverlay(red[0], red[1], purple[0], purple[1]);
        }
        if (showViewportCoordinateLabel) {
            viewportPanel.setSelectionOverlay(frameX, frameY, pick.label());
        }
    }

    private void showViewportPopup(int frameX, int frameY, int panelX, int panelY) {
        if (currentDocument == null) {
            return;
        }
        ViewportDefinition viewport = createCurrentViewport();
        TerrainPick pick = pickTerrain(viewport, frameX, frameY);
        if (pick != null) {
            lastTerrainPick = pick;
        }
        if (currentEditorMode() == ViewportDefinition.EditorMode.TEXTURES) {
            showTextureContextMenu(panelX, panelY);
        } else if (currentEditorMode() == ViewportDefinition.EditorMode.OBJECTS) {
            PickResult scenePick = pickSceneItem(viewport, frameX, frameY);
            if (scenePick != null) {
                selectSceneItemByKey(scenePick.selectionKey());
                currentPickOverlay = new PickOverlay(frameX, frameY, scenePick.label());
                viewportPanel.setSelectionOverlay(frameX, frameY, scenePick.label());
            }
            showObjectContextMenu(panelX, panelY, pick != null);
        } else if (currentEditorMode() == ViewportDefinition.EditorMode.GROUND_BOXES) {
            if (pick == null) {
                showPlaceholder("Right-click a terrain cell to insert a ground box.");
                return;
            }
            insertGroundBoxAtLastPick();
        }
    }

    private void showTextureContextMenu(int panelX, int panelY) {
        JPopupMenu menu = new JPopupMenu();
        menu.add(menuItem("Rotate 90 deg", event -> rotateTextureArea(false)));
        menu.add(menuItem("Mirror", event -> mirrorTextureArea(false)));
        menu.addSeparator();
        menu.add(menuItem("Rotate Area 90 deg", event -> rotateTextureArea(true)));
        menu.add(menuItem("Mirror Area", event -> mirrorTextureArea(true)));
        menu.add(menuItem("Copy Area", event -> copyTextureArea()));
        JMenuItem paste = menuItem("Paste Area", event -> pasteTextureArea());
        paste.setEnabled(textureAreaClipboard != null);
        menu.add(paste);
        menu.addSeparator();
        menu.add(menuItem("Select", event -> selectTextureFromPick()));
        menu.add(menuItem("Replace", event -> replaceTextureArea()));
        menu.addSeparator();
        menu.add(menuItem("Display Textures Box", event -> showTextureViewer()));
        menu.add(menuItem("Display Patterns Box", event -> showPatternsDialog()));
        menu.show(viewportPanel, panelX, panelY);
    }

    private void showObjectContextMenu(int panelX, int panelY, boolean hasTerrainPick) {
        SceneItem selected = sceneList.getSelectedValue();
        boolean hasObject = selected != null
                && (selected.target() instanceof TrackDocument.TrackBox
                || selected.target() instanceof TrackDocument.TrackTruck);
        JPopupMenu menu = new JPopupMenu();
        JMenuItem insert = menuItem("Insert", event -> insertBoxAtLastPick());
        insert.setEnabled(hasTerrainPick);
        menu.add(insert);
        JMenuItem delete = menuItem("Delete", event -> deleteSelectedObject());
        delete.setEnabled(hasObject);
        menu.add(delete);
        menu.addSeparator();
        JMenuItem properties = menuItem("Properties", event -> showSelectedObjectProperties());
        properties.setEnabled(selected != null);
        menu.add(properties);
        menu.addSeparator();
        JMenuItem copy = menuItem("Copy Object", event -> copySelectedObject());
        copy.setEnabled(selected != null && selected.target() instanceof TrackDocument.TrackBox);
        menu.add(copy);
        JMenuItem paste = menuItem("Paste Object", event -> pasteObjectAtLastPick());
        paste.setEnabled(objectClipboard != null && hasTerrainPick);
        menu.add(paste);
        menu.addSeparator();
        menu.add(menuItem("Display Models Box", event -> showModelViewer()));
        menu.show(viewportPanel, panelX, panelY);
    }

    private PickResult pickSceneItem(ViewportDefinition viewport, int frameX, int frameY) {
        PickResult best = null;
        if (currentEditorMode() == ViewportDefinition.EditorMode.OBJECTS || currentEditorMode() == ViewportDefinition.EditorMode.FULL) {
            for (int i = 0; i < currentDocument.getBoxes().size(); i++) {
                int[] position = currentDocument.getBoxes().get(i).getPosition();
                best = nearerPick(best, projectPick(viewport, "box:" + i, "Box #" + i, position, frameX, frameY));
            }
            for (int i = 0; i < currentDocument.getTrucks().size(); i++) {
                int[] position = currentDocument.getTrucks().get(i).getPosition();
                best = nearerPick(best, projectPick(viewport, "truck:" + i, "Truck #" + i, position, frameX, frameY));
            }
        }
        if (currentEditorMode() == ViewportDefinition.EditorMode.GROUND_BOXES || currentEditorMode() == ViewportDefinition.EditorMode.FULL) {
            for (int i = 0; i < currentDocument.getGroundBoxes().size(); i++) {
                TrackDocument.TrackGroundBox groundBox = currentDocument.getGroundBoxes().get(i);
                int[] position = new int[] { groundBox.getMidX(), groundBox.getMidY(), groundBox.getMidZ() };
                best = nearerPick(best, projectPick(viewport, "groundBox:" + i, "Ground Box #" + i, position, frameX, frameY));
            }
        }
        return best != null && best.distanceSquared() <= 18 * 18 ? best : null;
    }

    private PickResult projectPick(ViewportDefinition viewport, String key, String label, int[] position, int frameX, int frameY) {
        if (position == null || position.length < 3) {
            return null;
        }
        int[] projected = viewport.projectionMode() == ViewportDefinition.ProjectionMode.TOP_DOWN
                ? projectTopDown(viewport, position[0], position[1])
                : projectPerspective(viewport, position[0], position[1], position[2]);
        if (projected == null) {
            return null;
        }
        int dx = projected[0] - frameX;
        int dy = projected[1] - frameY;
        return new PickResult(key, label, dx * dx + dy * dy);
    }

    private PickResult nearerPick(PickResult current, PickResult candidate) {
        if (candidate == null) {
            return current;
        }
        return current == null || candidate.distanceSquared() < current.distanceSquared() ? candidate : current;
    }

    private TerrainPick pickTerrain(ViewportDefinition viewport, int frameX, int frameY) {
        int worldX;
        int worldY;
        if (viewport.projectionMode() == ViewportDefinition.ProjectionMode.TOP_DOWN) {
            int halfWidth = viewport.visibleWorldWidth() / 2;
            int halfHeight = viewport.visibleWorldHeight() / 2;
            int minWorldX = viewport.centerWorldX() - halfWidth;
            int maxWorldX = viewport.centerWorldX() + halfWidth;
            int minWorldY = viewport.centerWorldY() - halfHeight;
            int maxWorldY = viewport.centerWorldY() + halfHeight;
            worldX = minWorldX + Math.round((frameX / (float) Math.max(1, viewport.width() - 1)) * (maxWorldX - minWorldX));
            worldY = maxWorldY - Math.round((frameY / (float) Math.max(1, viewport.height() - 1)) * (maxWorldY - minWorldY));
        } else {
            int[] ground = perspectiveGroundIntersection(viewport, frameX, frameY);
            if (ground == null) {
                return null;
            }
            worldX = ground[0];
            worldY = ground[1];
        }
        int gridX = clampInt(worldX / ViewportDefinition.GRID_CELL_SIZE, 0, 255);
        int gridY = clampInt(worldY / ViewportDefinition.GRID_CELL_SIZE, 0, 255);
        int index = gridX + gridY * 256;
        int altitude = currentDocument.getTerrain().getRawData() != null
                ? Byte.toUnsignedInt(currentDocument.getTerrain().getRawData()[index])
                : 0;
        int textureIndex = -1;
        byte[] clr = currentDocument.getTerrain().getClrData();
        if (clr != null && index * 2 + 1 < clr.length) {
            textureIndex = (Byte.toUnsignedInt(clr[index * 2]) | (Byte.toUnsignedInt(clr[index * 2 + 1]) << 8)) & 0x0FFF;
        }
        String textureName = textureIndex >= 0 && textureIndex < currentDocument.getTextures().size()
                ? Objects.toString(currentDocument.getTextures().get(textureIndex).getName(), "<unnamed>")
                : "<none>";
        String label = "Cell " + gridX + "," + gridY;
        String status = label + " height=" + altitude + " texture=" + textureName
                + (textureIndex >= 0 ? " (" + textureIndex + ")" : "");
        return new TerrainPick(
                gridX,
                gridY,
                gridX * ViewportDefinition.GRID_CELL_SIZE + ViewportDefinition.GRID_CELL_SIZE / 2,
                gridY * ViewportDefinition.GRID_CELL_SIZE + ViewportDefinition.GRID_CELL_SIZE / 2,
                altitude,
                textureIndex,
                label,
                status);
    }

    private int[] projectTopDown(ViewportDefinition viewport, int worldX, int worldY) {
        int minWorldX = viewport.centerWorldX() - viewport.visibleWorldWidth() / 2;
        int maxWorldX = viewport.centerWorldX() + viewport.visibleWorldWidth() / 2;
        int minWorldY = viewport.centerWorldY() - viewport.visibleWorldHeight() / 2;
        int maxWorldY = viewport.centerWorldY() + viewport.visibleWorldHeight() / 2;
        int x = Math.round(((worldX - minWorldX) / (float) Math.max(1, maxWorldX - minWorldX)) * (viewport.width() - 1));
        int y = Math.round(((maxWorldY - worldY) / (float) Math.max(1, maxWorldY - minWorldY)) * (viewport.height() - 1));
        return new int[] { x, y };
    }

    private int[] projectPerspective(ViewportDefinition viewport, int worldX, int worldY, int worldZ) {
        double yaw = Math.toRadians(viewport.yawDegrees());
        double pitch = Math.toRadians(viewport.pitchDegrees());
        double fx = Math.sin(yaw) * Math.cos(pitch);
        double fy = Math.cos(yaw) * Math.cos(pitch);
        double fz = Math.sin(pitch);
        double rx = Math.cos(yaw);
        double ry = -Math.sin(yaw);
        double ux = ry * fz;
        double uy = -rx * fz;
        double uz = rx * fy - ry * fx;
        double ulen = Math.sqrt(ux * ux + uy * uy + uz * uz);
        if (ulen > 1e-8) {
            ux /= ulen;
            uy /= ulen;
            uz /= ulen;
        }
        double dx = worldX - viewport.cameraWorldX();
        double dy = worldY - viewport.cameraWorldY();
        double dz = worldZ - viewport.cameraWorldZ();
        double cameraX = dx * rx + dy * ry;
        double cameraY = dx * ux + dy * uy + dz * uz;
        double cameraZ = dx * fx + dy * fy + dz * fz;
        if (cameraZ <= 4 || cameraZ > viewport.farClipWorld()) {
            return null;
        }
        double focal = (viewport.width() / 2.0) / Math.tan(Math.toRadians(viewport.fovDegrees() / 2.0));
        return new int[] {
            (int) Math.round((viewport.width() / 2.0) + (cameraX * focal / cameraZ)),
            (int) Math.round((viewport.height() / 2.0) - (cameraY * focal / cameraZ))
        };
    }

    private int[] perspectiveGroundIntersection(ViewportDefinition viewport, int frameX, int frameY) {
        double yaw = Math.toRadians(viewport.yawDegrees());
        double pitch = Math.toRadians(viewport.pitchDegrees());
        double fx = Math.sin(yaw) * Math.cos(pitch);
        double fy = Math.cos(yaw) * Math.cos(pitch);
        double fz = Math.sin(pitch);
        double rx = Math.cos(yaw);
        double ry = -Math.sin(yaw);
        double ux = ry * fz;
        double uy = -rx * fz;
        double uz = rx * fy - ry * fx;
        double ulen = Math.sqrt(ux * ux + uy * uy + uz * uz);
        if (ulen > 1e-8) {
            ux /= ulen;
            uy /= ulen;
            uz /= ulen;
        }
        double focal = (viewport.width() / 2.0) / Math.tan(Math.toRadians(viewport.fovDegrees() / 2.0));
        double cx = (frameX - viewport.width() / 2.0) / focal;
        double cy = -(frameY - viewport.height() / 2.0) / focal;
        double dirX = rx * cx + ux * cy + fx;
        double dirY = ry * cx + uy * cy + fy;
        double dirZ = uz * cy + fz;
        double dlen = Math.sqrt(dirX * dirX + dirY * dirY + dirZ * dirZ);
        if (dlen < 1e-8) {
            return null;
        }
        double rdx = dirX / dlen;
        double rdy = dirY / dlen;
        double rdz = dirZ / dlen;
        double camX = viewport.cameraWorldX();
        double camY = viewport.cameraWorldY();
        double camZ = viewport.cameraWorldZ();
        byte[] raw = currentDocument != null ? currentDocument.getTerrain().getRawData() : null;
        if (raw != null && raw.length >= 256 * 256) {
            double t = 32.0;
            double maxT = viewport.farClipWorld();
            double step = 48.0;
            while (t < maxT) {
                double wx = camX + rdx * t;
                double wy = camY + rdy * t;
                double wz = camZ + rdz * t;
                if (wx < 0 || wx >= ViewportDefinition.TRACK_WORLD_SIZE
                        || wy < 0 || wy >= ViewportDefinition.TRACK_WORLD_SIZE) {
                    break;
                }
                int gx = clampInt((int) Math.floor(wx / (double) ViewportDefinition.GRID_CELL_SIZE), 0, 255);
                int gy = clampInt((int) Math.floor(wy / (double) ViewportDefinition.GRID_CELL_SIZE), 0, 255);
                double groundZ = terrainRenderHeight(gx, gy);
                if (wz <= groundZ + 12.0) {
                    return new int[] {
                        clampInt((int) Math.round(wx), 0, ViewportDefinition.TRACK_WORLD_SIZE - 1),
                        clampInt((int) Math.round(wy), 0, ViewportDefinition.TRACK_WORLD_SIZE - 1)
                    };
                }
                t += step;
            }
        }
        if (Math.abs(rdz) < 0.0001) {
            return null;
        }
        double t0 = -camZ / rdz;
        if (t0 <= 0) {
            return null;
        }
        int worldX = clampInt((int) Math.round(camX + rdx * t0), 0, ViewportDefinition.TRACK_WORLD_SIZE - 1);
        int worldY = clampInt((int) Math.round(camY + rdy * t0), 0, ViewportDefinition.TRACK_WORLD_SIZE - 1);
        return new int[] { worldX, worldY };
    }

    private void selectGroundBoxAtCell(int gridX, int gridY) {
        for (int i = 0; i < currentDocument.getGroundBoxes().size(); i++) {
            TrackDocument.TrackGroundBox box = currentDocument.getGroundBoxes().get(i);
            if (gridX >= box.getX() && gridX < box.getX() + box.getWidth()
                    && gridY >= box.getY() && gridY < box.getY() + box.getHeight()) {
                selectSceneItemByKey("groundBox:" + i);
                return;
            }
        }
    }

    private int[][] projectPaintArea(
            ViewportDefinition viewport,
            int gridX,
            int gridY,
            int areaWidth,
            int areaHeight,
            boolean followTerrain) {
        int x0 = clampInt(gridX, 0, 255) * ViewportDefinition.GRID_CELL_SIZE;
        int y0 = clampInt(gridY, 0, 255) * ViewportDefinition.GRID_CELL_SIZE;
        int x1 = clampInt(gridX + areaWidth, 0, 256) * ViewportDefinition.GRID_CELL_SIZE;
        int y1 = clampInt(gridY + areaHeight, 0, 256) * ViewportDefinition.GRID_CELL_SIZE;
        int flatHeight = terrainRenderHeight(gridX, gridY);
        // Match SoftwareMapRenderer terrain quads: each cell corner uses the height sample at that
        // grid vertex (gx, gy), not the interior cell index — so a 1x1 brush gets four distinct Zs on slopes.
        int gxEast = Math.min(255, gridX + areaWidth);
        int gyNorth = Math.min(255, gridY + areaHeight);
        int[][] world = {
            { x0, y0, followTerrain ? terrainRenderHeight(gridX, gridY) : flatHeight },
            { x1, y0, followTerrain ? terrainRenderHeight(gxEast, gridY) : flatHeight },
            { x1, y1, followTerrain ? terrainRenderHeight(gxEast, gyNorth) : flatHeight },
            { x0, y1, followTerrain ? terrainRenderHeight(gridX, gyNorth) : flatHeight }
        };
        int[] xs = new int[4];
        int[] ys = new int[4];
        for (int i = 0; i < world.length; i++) {
            int[] projected = viewport.projectionMode() == ViewportDefinition.ProjectionMode.TOP_DOWN
                    ? projectTopDown(viewport, world[i][0], world[i][1])
                    : projectPerspective(viewport, world[i][0], world[i][1], world[i][2]);
            if (projected == null) {
                return null;
            }
            xs[i] = projected[0];
            ys[i] = projected[1];
        }
        return new int[][] { xs, ys };
    }

    private int terrainHeight(int gridX, int gridY) {
        byte[] raw = currentDocument.getTerrain().getRawData();
        if (raw == null) {
            return 0;
        }
        int x = clampInt(gridX, 0, 255);
        int y = clampInt(gridY, 0, 255);
        return Byte.toUnsignedInt(raw[x + y * 256]);
    }

    private int terrainRenderHeight(int gridX, int gridY) {
        return terrainHeight(gridX, gridY) * 3;
    }

    private void rotateTextureArea(boolean area) {
        transformTextureArea(area ? paintWidth() : 1, area ? paintHeight() : 1, true);
    }

    private void mirrorTextureArea(boolean area) {
        transformTextureArea(area ? paintWidth() : 1, area ? paintHeight() : 1, false);
    }

    private void transformTextureArea(int areaWidth, int areaHeight, boolean rotate) {
        if (lastTerrainPick == null || currentDocument == null) {
            return;
        }
        forEachPaintCell(lastTerrainPick.gridX(), lastTerrainPick.gridY(), areaWidth, areaHeight, (gridX, gridY) -> {
            int value = terrainTextureWord(gridX, gridY);
            if (rotate) {
                int rotation = ((value & 0xC000) >>> 14) + 1;
                value = (value & 0x3FFF) | ((rotation & 0x03) << 14);
            } else {
                value ^= 0x2000;
            }
            setTerrainTextureWord(gridX, gridY, value);
        });
        rerender();
    }

    private void copyTextureArea() {
        if (lastTerrainPick == null || currentDocument == null) {
            return;
        }
        textureAreaClipboardWidth = paintWidth();
        textureAreaClipboardHeight = paintHeight();
        textureAreaClipboard = new int[textureAreaClipboardWidth * textureAreaClipboardHeight];
        for (int y = 0; y < textureAreaClipboardHeight; y++) {
            for (int x = 0; x < textureAreaClipboardWidth; x++) {
                textureAreaClipboard[x + y * textureAreaClipboardWidth] =
                        terrainTextureWord(lastTerrainPick.gridX() + x, lastTerrainPick.gridY() + y);
            }
        }
        statusLabel.setText("Copied texture area " + textureAreaClipboardWidth + "x" + textureAreaClipboardHeight);
    }

    private void pasteTextureArea() {
        if (lastTerrainPick == null || textureAreaClipboard == null) {
            return;
        }
        for (int y = 0; y < textureAreaClipboardHeight; y++) {
            for (int x = 0; x < textureAreaClipboardWidth; x++) {
                setTerrainTextureWord(
                        lastTerrainPick.gridX() + x,
                        lastTerrainPick.gridY() + y,
                        textureAreaClipboard[x + y * textureAreaClipboardWidth]);
            }
        }
        rerender();
        statusLabel.setText("Pasted texture area");
    }

    private void selectTextureFromPick() {
        if (lastTerrainPick == null || lastTerrainPick.textureIndex() < 0
                || lastTerrainPick.textureIndex() >= currentDocument.getTextures().size()) {
            return;
        }
        selectedPaintTextureName = currentDocument.getTextures().get(lastTerrainPick.textureIndex()).getName();
        updatePaintTextureLabel();
        statusLabel.setText("Selected texture " + selectedPaintTextureName);
    }

    private void replaceTextureArea() {
        int textureIndex = selectedPaintTextureIndex();
        if (lastTerrainPick == null || textureIndex < 0) {
            showPlaceholder("Select a paint texture first.");
            return;
        }
        paintTextureArea(lastTerrainPick.gridX(), lastTerrainPick.gridY(), paintWidth(), paintHeight(), textureIndex);
        rerender();
        statusLabel.setText("Replaced area with " + selectedPaintTextureName);
    }

    private int terrainTextureWord(int gridX, int gridY) {
        byte[] clr = ensureClrData();
        int x = clampInt(gridX, 0, 255);
        int y = clampInt(gridY, 0, 255);
        int offset = (x + y * 256) * 2;
        return Byte.toUnsignedInt(clr[offset]) | (Byte.toUnsignedInt(clr[offset + 1]) << 8);
    }

    private void setTerrainTextureWord(int gridX, int gridY, int value) {
        byte[] clr = ensureClrData();
        if (gridX < 0 || gridX > 255 || gridY < 0 || gridY > 255) {
            return;
        }
        int offset = (gridX + gridY * 256) * 2;
        clr[offset] = (byte) (value & 0xFF);
        clr[offset + 1] = (byte) ((value >>> 8) & 0xFF);
    }

    private byte[] ensureClrData() {
        byte[] clr = currentDocument.getTerrain().getClrData();
        if (clr == null || clr.length < 256 * 256 * 2) {
            clr = new byte[256 * 256 * 2];
            currentDocument.getTerrain().setClrData(clr);
        }
        return clr;
    }

    private void forEachPaintCell(int startX, int startY, int areaWidth, int areaHeight, CellConsumer consumer) {
        for (int y = 0; y < areaHeight; y++) {
            for (int x = 0; x < areaWidth; x++) {
                int gridX = startX + x;
                int gridY = startY + y;
                if (gridX >= 0 && gridX <= 255 && gridY >= 0 && gridY <= 255) {
                    consumer.accept(gridX, gridY);
                }
            }
        }
    }

    private void addCoursePick(TerrainPick pick) {
        if (pendingCourseStartPick == null) {
            pendingCourseStartPick = pick;
            statusLabel.setText("Course start set at " + pick.label() + "; click an end cell");
            return;
        }
        TrackDocument.TrackCourse course = activeCourseForEditing();
        TrackDocument.TrackCourseSegment segment = new TrackDocument.TrackCourseSegment();
        segment.setStart(new int[] {
            pendingCourseStartPick.worldX(),
            pendingCourseStartPick.worldY(),
            pendingCourseStartPick.altitude()
        });
        segment.setEnd(new int[] { pick.worldX(), pick.worldY(), pick.altitude() });
        segment.setSpeedLimit(60);
        segment.setTrackWidth(6);
        course.getSegments().add(segment);
        pendingCourseStartPick = null;
        rebuildCoursePanel();
        rerender();
        statusLabel.setText("Added course segment ending at " + pick.label());
    }

    private TrackDocument.TrackCourse activeCourseForEditing() {
        if (selectedCourseIndex <= 0) {
            return currentDocument.getPrimaryCourse();
        }
        int extIndex = selectedCourseIndex - 1;
        while (currentDocument.getExtendedCourses().size() <= extIndex) {
            currentDocument.getExtendedCourses().add(new TrackDocument.TrackCourse());
        }
        return currentDocument.getExtendedCourses().get(extIndex);
    }

    private void applyPickOverlay() {
        if (currentPickOverlay == null) {
            viewportPanel.setSelectionOverlay(null, null, null);
        } else {
            viewportPanel.setSelectionOverlay(currentPickOverlay.frameX(), currentPickOverlay.frameY(), currentPickOverlay.label());
        }
    }

    private int paintWidth() {
        return ((Number) paintWidthSpinner.getValue()).intValue();
    }

    private int paintHeight() {
        return ((Number) paintHeightSpinner.getValue()).intValue();
    }

    private int selectedPaintTextureIndex() {
        if (selectedPaintTextureName == null || selectedPaintTextureName.isBlank()) {
            return -1;
        }
        String selected = selectedPaintTextureName.trim().toUpperCase(Locale.ROOT);
        for (int i = 0; i < currentDocument.getTextures().size(); i++) {
            String name = currentDocument.getTextures().get(i).getName();
            if (name != null && name.trim().toUpperCase(Locale.ROOT).equals(selected)) {
                return i;
            }
        }
        return -1;
    }

    private void updatePaintTextureLabel() {
        paintTextureLabel.setText("Texture: " + (selectedPaintTextureName != null ? selectedPaintTextureName : "<none>"));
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
            viewportPanel.setCellOverlay(null, null, null, null);
            applyPickOverlay();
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
        recordRecentTrackPath(path);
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
            String modelName = Objects.toString(box.getModelName(), "").trim();
            boolean emptyBox = modelName.isBlank();
            sceneListModel.addElement(new SceneItem(
                    "box:" + i,
                    "Model",
                    emptyBox ? "Box #" + i : modelName,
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
            focusSelectionButton.setEnabled(false);
            return;
        }
        focusSelectionButton.setEnabled(selected.focusPosition() != null);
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
            int orbitDistance = selected.target() instanceof TrackDocument.TrackBox box
                    ? Math.max(192, Math.min(768, Math.max(box.getLength(), box.getWidth()) * 4))
                    : 512;
            int targetCameraX = position[0] - (int) Math.round(Math.sin(yawRadians) * orbitDistance);
            int targetCameraY = position[1] - (int) Math.round(Math.cos(yawRadians) * orbitDistance);
            cameraXSpinner.setValue(clampInt(targetCameraX, 0, ViewportDefinition.TRACK_WORLD_SIZE));
            cameraYSpinner.setValue(clampInt(targetCameraY, 0, ViewportDefinition.TRACK_WORLD_SIZE));
            cameraZSpinner.setValue(clampInt(position[2] + Math.max(192, orbitDistance / 2), 64, 8192));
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
            updateGroundBoxDerivedFields(groundBox);
            applyObjectChanges(selected.key(), "Updated ground box properties");
        });
        panel.add(apply, BorderLayout.SOUTH);
        return panel;
    }

    private static void updateGroundBoxDerivedFields(TrackDocument.TrackGroundBox groundBox) {
        groundBox.setMidX((groundBox.getX() << 6) + (groundBox.getWidth() << 5));
        groundBox.setMidY((groundBox.getY() << 6) + (groundBox.getHeight() << 5));
        groundBox.setMidZ((groundBox.getLower() + groundBox.getUpper()) / 2);
    }

    private static TrackDocument.TrackBox copyBox(TrackDocument.TrackBox source) {
        TrackDocument.TrackBox copy = new TrackDocument.TrackBox();
        copy.setPosition(source.getPosition() != null ? source.getPosition().clone() : new int[3]);
        copy.setTheta(source.getTheta());
        copy.setPhi(source.getPhi());
        copy.setPsi(source.getPsi());
        copy.setLength(source.getLength());
        copy.setWidth(source.getWidth());
        copy.setHeight(source.getHeight());
        copy.setMass(source.getMass());
        copy.setBvel(source.getBvel() != null ? source.getBvel().clone() : new float[3]);
        copy.setP(source.getP());
        copy.setQ(source.getQ());
        copy.setR(source.getR());
        copy.setType(source.getType());
        copy.setFlags(source.getFlags());
        copy.setPriority(source.getPriority());
        copy.setSoundContinuous(source.getSoundContinuous());
        copy.setSoundImpact(source.getSoundImpact());
        copy.setCheckpointSequence(source.getCheckpointSequence());
        copy.setHeightAboveGround(source.getHeightAboveGround());
        copy.setzFraction(source.getzFraction());
        copy.setCrushX(source.getCrushX());
        copy.setCrushY(source.getCrushY());
        copy.setCrushZ(source.getCrushZ());
        copy.setModelName(source.getModelName());
        copy.setCrushName(source.getCrushName());
        return copy;
    }

    private static int parseSceneIndex(String key) {
        int colon = key != null ? key.indexOf(':') : -1;
        if (colon < 0 || colon == key.length() - 1) {
            return -1;
        }
        try {
            return Integer.parseInt(key.substring(colon + 1));
        } catch (NumberFormatException ex) {
            return -1;
        }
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

    private JMenuItem disabledMenuItem(String label) {
        JMenuItem item = new JMenuItem(label);
        item.setEnabled(false);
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

    private void addFolderRow(JPanel form, String label, JTextField field) {
        JButton browse = new JButton("Browse...");
        browse.addActionListener(event -> browseForFolder(field));
        form.add(new JLabel(label));
        form.add(field);
        form.add(browse);
    }

    private void browseForFolder(JTextField field) {
        JFileChooser chooser = new JFileChooser(folderOrNull(pathFromField(field)));
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        chooser.setAcceptAllFileFilterUsed(false);
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            field.setText(chooser.getSelectedFile().toPath().toString());
        }
    }

    private static JTextField pathField(Path path) {
        JTextField field = new JTextField(path != null ? path.toString() : "");
        field.setColumns(20);
        return field;
    }

    private static File folderOrNull(Path path) {
        return path != null ? path.toFile() : null;
    }

    private static Path pathFromField(JTextField field) {
        String value = field.getText();
        return value == null || value.isBlank() ? null : Path.of(value.strip());
    }

    private static Path defaultPatternPath() {
        Path local = Path.of("Patterns.txp");
        if (java.nio.file.Files.isRegularFile(local)) {
            return local;
        }
        Path parent = Path.of("..", "Patterns.txp");
        return java.nio.file.Files.isRegularFile(parent) ? parent : null;
    }

    private ApplicationPreferences preferencesFromControls(
            JTextField artFolderField,
            JTextField modelsFolderField,
            JTextField podFolderField,
            JTextField sitFolderField,
            JTextField soundFolderField) {
        return buildPreferencesSnapshotFromMainWindow(
                pathFromField(artFolderField),
                pathFromField(modelsFolderField),
                pathFromField(podFolderField),
                pathFromField(sitFolderField),
                pathFromField(soundFolderField));
    }

    private void applyPreferencesToControls() {
        zoomSlider.setValue(clampInt(preferences.zoomPercent(), zoomSlider.getMinimum(), zoomSlider.getMaximum()));
        showCoursesCheckBox.setSelected(preferences.showCourses());
        showObjectsCheckBox.setSelected(preferences.showObjects());
        showGroundBoxesCheckBox.setSelected(preferences.showGroundBoxes());
        showModelGridCheckBox.setSelected(preferences.showModelGrid());
        showGroundBoxGridCheckBox.setSelected(preferences.showGroundBoxGrid());
        showSelectionText = preferences.showSelectionText();
        showViewportCoordinateLabel = preferences.showViewportCoordinateLabel();
        viewportPanel.setSelectionOverlayVisible(showViewportCoordinateLabel);
        showWaterCheckBox.setSelected(preferences.showWater());
        showBackdrop = preferences.showBackdrop();
        showColliderBoxesCheckBox.setSelected(preferences.showColliderBoxes());
        waterRenderStyle = preferences.waterRenderStyle();
        displayGamma = clamp(preferences.displayGamma(), 0.5f, 2.0f);
        terrainGridExtentMode = preferences.terrainGridExtentMode();
        cameraXSpinner.setValue(clampInt(preferences.cameraX(), 0, ViewportDefinition.TRACK_WORLD_SIZE));
        cameraYSpinner.setValue(clampInt(preferences.cameraY(), 0, ViewportDefinition.TRACK_WORLD_SIZE));
        cameraZSpinner.setValue(clampInt(preferences.cameraZ(), 64, 8192));
        yawSpinner.setValue(clampDouble(preferences.yawDegrees(), -360.0, 360.0));
        pitchSpinner.setValue(clampDouble(preferences.pitchDegrees(), -89.0, 10.0));
        lockViewAltitude = preferences.lockViewAltitude();
        updateAltitudeLockLabel();
        syncSidebarSectionFromPreferences(
                sidebarViewToggle, sidebarViewBody, preferences.sidebarViewExpanded(), "View");
        syncSidebarSectionFromPreferences(
                sidebarCameraToggle, sidebarCameraBody, preferences.sidebarCameraExpanded(), "Camera");
        refreshRecentTracksMenu();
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

    private record PickOverlay(int frameX, int frameY, String label) {
    }

    private record PickResult(String selectionKey, String label, int distanceSquared) {
    }

    private record TerrainPick(
            int gridX,
            int gridY,
            int worldX,
            int worldY,
            int altitude,
            int textureIndex,
            String label,
            String status) {
    }

    @FunctionalInterface
    private interface CellConsumer {
        void accept(int gridX, int gridY);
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
