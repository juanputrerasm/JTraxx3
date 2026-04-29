package com.mtm2.jtraxx.ui;

import com.mtm2.jtraxx.app.TrackDocumentLoader;
import com.mtm2.jtraxx.app.TrackLoadResult;
import com.mtm2.jtraxx.app.TrackViewSupport;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.io.pod.PodAssetExtractor;
import com.mtm2.jtraxx.io.pod.PodTrackExporter;
import com.mtm2.jtraxx.io.pod.PodTrackLoader;
import com.mtm2.jtraxx.io.pod.PodTrackLoader.PodTrackChoice;
import com.mtm2.jtraxx.io.txx.TxxTrackWriter;
import com.mtm2.jtraxx.prefs.ApplicationPreferences;
import com.mtm2.jtraxx.render.api.RenderFrame;
import com.mtm2.jtraxx.render.api.ViewportDefinition;
import com.mtm2.jtraxx.render.software.SoftwareMapRenderer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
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
import javax.swing.AbstractButton;
import javax.swing.ActionMap;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JList;
import javax.swing.ListSelectionModel;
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
import javax.swing.ButtonModel;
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
    private static final String APP_VERSION = "0.6.1";
    /** Fallback render size when the viewport panel has not been laid out yet. */
    private static final int DEFAULT_VIEWPORT_WIDTH = 1024;
    private static final int DEFAULT_VIEWPORT_HEIGHT = 768;
    private static final int COURSE_COUNT = 5;
    /** Matches {@link #updateMiniMapMarker()} / {@link #createMiniMapFrame()} frame coordinate range [0,179]. */
    private static final int MINIMAP_FRAME_EXTENT = 179;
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
            "Keys: A/Z height, </> strafe, Arrows move/turn, PgUp/PgDn pitch, Home north, Shift faster");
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
    private final JCheckBox groundBoxPaintFaceCheckBox = new JCheckBox("Paint Face");
    private final JCheckBox groundBoxPaintSidesCheckBox = new JCheckBox("Paint Sides");
    private final JCheckBox groundBoxPaintTopBottomCheckBox = new JCheckBox("Paint Top/Bottom");
    private final JCheckBox groundBoxPaintAllCheckBox = new JCheckBox("Paint All Faces");
    private final JSpinner groundBoxTopSpinner = new JSpinner(new SpinnerNumberModel(0, -4096, 8192, 1));
    private final JSpinner groundBoxBottomSpinner = new JSpinner(new SpinnerNumberModel(0, -4096, 8192, 1));
    private final ButtonGroup terrainToolGroup = new ButtonGroup();
    private final JSpinner terrainWidthSpinner = new JSpinner(new SpinnerNumberModel(5, 1, 25, 1));
    private final JSpinner terrainHeightSpinner = new JSpinner(new SpinnerNumberModel(5, 1, 25, 1));
    private final JSpinner terrainAltitudeSpinner = new JSpinner(new SpinnerNumberModel(32, -255, 255, 1));
    private final JSlider terrainOrientationSlider = new JSlider(0, 7, 0);
    private final JSlider terrainCurvatureSlider = new JSlider(0, 6, 3);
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
    private JPanel terrainSection;
    private JPanel groundBoxSection;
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
    private int cameraMoveStep = 48;
    private double cameraTurnStep = 2.0;
    private double cameraAcceleration = 1.8;
    private boolean batchingCameraControlUpdate;
    private Timer navigationTimer;
    private int navigationForward;
    private int navigationStrafe;
    private int navigationVertical;
    private int navigationYaw;
    private int navigationPitch;
    private boolean navigationFast;
    private double navigationForwardScale;
    private double navigationStrafeScale;
    private ViewportDefinition.TerrainDisplayMode terrainDisplayMode = ViewportDefinition.TerrainDisplayMode.GRID_ONLY;
    private int selectedCourseIndex;
    private ViewportDefinition.WaterRenderStyle waterRenderStyle = ViewportDefinition.WaterRenderStyle.TEXTURED_TINT;
    private ViewportDefinition.TerrainGridExtentMode terrainGridExtentMode = ViewportDefinition.TerrainGridExtentMode.SQUARE_WORLD_AABB;
    private float displayGamma = 1.0f;
    /** Extra 90° steps for flight-map terrain texture alignment (View → Cycle flight terrain tex rotation). */
    private int flightTerrainTextureRotationQuarterTurns = 0;
    private boolean viewportResizeRerenderPending;
    private PickOverlay currentPickOverlay;
    private TerrainPick lastTerrainPick;
    private TerrainPick singlePointTerrainPick;
    private CourseEndpointPick hoveredCourseEndpoint;
    private CourseEndpointPick draggingCourseEndpoint;
    private int selectedCourseEditSegmentIndex = -1;
    private String selectedPaintTextureName;
    private int[] textureAreaClipboard;
    private int textureAreaClipboardWidth;
    private int textureAreaClipboardHeight;
    private TrackDocument.TrackBox objectClipboard;
    private TrackDocument.TrackGroundBox groundBoxClipboard;
    private byte[] terrainAreaClipboard;
    private int terrainAreaClipboardWidth;
    private int terrainAreaClipboardHeight;
    private boolean syncingGroundBoxPanel;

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
        miniMapPanel.setFrameDoubleClickListener(this::handleMiniMapDoubleClick);
        applyPreferencesToControls();
        updateGridModeButtonText();
        updateVisibleGridLabel();
        updateZoomValueLabels();
        bindRenderListeners();
        bindViewportKeyboardControls();
        viewportPanel.setFrameClickListener(this::handleViewportClick);
        viewportPanel.setFrameHoverListener(this::handleViewportHover);
        viewportPanel.setFramePopupListener(this::showViewportPopup);
        viewportPanel.setFrameDragListener(new RenderViewportPanel.FrameDragListener() {
            @Override
            public boolean onFrameDragStart(int frameX, int frameY) {
                return handleViewportDragStart(frameX, frameY);
            }

            @Override
            public void onFrameDrag(int frameX, int frameY) {
                handleViewportDrag(frameX, frameY);
            }

            @Override
            public void onFrameDragEnd(int frameX, int frameY) {
                handleViewportDragEnd(frameX, frameY);
            }
        });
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
        applyShellFontMatchingMenuBar();

        if (initialPath != null) {
            openTrack(initialPath, false);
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
        view.add(menuItem("Cycle flight terrain tex rotation", event -> cycleFlightTerrainTextureRotation()));
        view.add(menuItem("Zoom In", event -> adjustZoom(10)));
        view.add(menuItem("Zoom Out", event -> adjustZoom(-10)));
        view.add(menuItem("Reset Camera", event -> resetCameraToTrack()));
        view.addSeparator();
        view.add(menuItem("Track Summary", event -> showTrackSummary()));
        JMenu special = new JMenu("Special");
        special.add(menuItemWithoutViewportRefocus("Lighting...", event -> lightingDialog.setVisible(true)));
        special.add(menuItem("Weather Mask...", event -> editWeatherMask()));
        special.add(menuItem("Random Terrain...", event -> generateRandomTerrain()));
        edit.addSeparator();
        edit.add(menuItem("Copy Terrain as Bitmap", event -> copyTerrainAsBitmap()));
        edit.add(menuItem("Paste Terrain Bitmap", event -> pasteTerrainBitmap()));

        JMenu navigation = new JMenu("Navigation");
        navigation.add(menuItem("Save Location", event -> saveCurrentLocation()));
        navigation.add(menuItem("Return To Location", event -> returnToSavedLocation()));
        JCheckBoxMenuItem lockAltitudeItem = new JCheckBoxMenuItem("Lock View Altitude");
        lockAltitudeItem.addActionListener(event -> {
            lockViewAltitude = lockAltitudeItem.isSelected();
            refocusViewportLater();
        });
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
        installViewportRefocus(gridModeButton);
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
        sceneSection = collapsibleSection("Scene", buildScenePanel(), false);
        gbc.gridy = row++;
        gbc.insets = sectionGap;
        sidebar.add(sceneSection, gbc);
        terrainSection = collapsibleSection("Terrain", buildTerrainToolPanel(), true);
        gbc.gridy = row++;
        gbc.insets = sectionGap;
        sidebar.add(terrainSection, gbc);
        groundBoxSection = collapsibleSection("Ground Boxes", buildGroundBoxToolPanel(), true);
        gbc.gridy = row++;
        gbc.insets = sectionGap;
        sidebar.add(groundBoxSection, gbc);
        courseSection = collapsibleSection("Course", buildCoursePanel(), true);
        gbc.gridy = row++;
        gbc.insets = sectionGap;
        sidebar.add(courseSection, gbc);
        paintSection = collapsibleSection("Paint", buildPaintPanel(), true);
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
        JPanel details = new JPanel(new BorderLayout(0, 6));
        details.add(focusSelectionButton, BorderLayout.NORTH);
        details.add(buildInspectorPanel(), BorderLayout.CENTER);
        panel.add(details, BorderLayout.SOUTH);
        return panel;
    }

    private JPanel buildInspectorPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        propertiesEditorPanel.add(new JLabel("No editable object selected."), BorderLayout.NORTH);
        panel.add(propertiesEditorPanel, BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildGroundBoxToolPanel() {
        JPanel panel = new JPanel(new GridLayout(0, 2, 6, 6));
        panel.add(groundBoxPaintFaceCheckBox);
        panel.add(new JLabel(""));
        panel.add(groundBoxPaintSidesCheckBox);
        panel.add(new JLabel(""));
        panel.add(groundBoxPaintTopBottomCheckBox);
        panel.add(new JLabel(""));
        panel.add(groundBoxPaintAllCheckBox);
        panel.add(new JLabel(""));
        panel.add(new JLabel("Top"));
        panel.add(groundBoxTopSpinner);
        panel.add(new JLabel("Bottom"));
        panel.add(groundBoxBottomSpinner);

        groundBoxTopSpinner.addChangeListener(event -> applyGroundBoxTopBottomFromPanel());
        groundBoxBottomSpinner.addChangeListener(event -> applyGroundBoxTopBottomFromPanel());
        groundBoxPaintFaceCheckBox.addActionListener(event -> paintSelectedGroundBoxFromToolPanel());
        groundBoxPaintSidesCheckBox.addActionListener(event -> paintSelectedGroundBoxFromToolPanel());
        groundBoxPaintTopBottomCheckBox.addActionListener(event -> paintSelectedGroundBoxFromToolPanel());
        groundBoxPaintAllCheckBox.addActionListener(event -> paintSelectedGroundBoxFromToolPanel());
        installViewportRefocus(groundBoxPaintFaceCheckBox);
        installViewportRefocus(groundBoxPaintSidesCheckBox);
        installViewportRefocus(groundBoxPaintTopBottomCheckBox);
        installViewportRefocus(groundBoxPaintAllCheckBox);
        updateGroundBoxToolPanelFromSelection();
        return panel;
    }

    private JPanel buildTerrainToolPanel() {
        JPanel panel = new JPanel(new BorderLayout(0, 6));
        JPanel tools = new JPanel(new GridLayout(2, 4, 4, 4));
        addTerrainToolButton(tools, "Raise", TerrainTool.RAISE);
        addTerrainToolButton(tools, "Hill", TerrainTool.HILL);
        addTerrainToolButton(tools, "Slope", TerrainTool.SLOPE);
        addTerrainToolButton(tools, "Mound", TerrainTool.MOUND);
        addTerrainToolButton(tools, "Bumps", TerrainTool.BUMPS);
        addTerrainToolButton(tools, "Smooth", TerrainTool.SMOOTH);
        addTerrainToolButton(tools, "Plane", TerrainTool.PLANE);
        addTerrainToolButton(tools, "Single", TerrainTool.SINGLE);
        panel.add(tools, BorderLayout.NORTH);

        JPanel form = new JPanel(new GridLayout(0, 2, 6, 6));
        form.add(new JLabel("Width"));
        form.add(terrainWidthSpinner);
        form.add(new JLabel("Height"));
        form.add(terrainHeightSpinner);
        form.add(new JLabel("Altitude"));
        form.add(terrainAltitudeSpinner);
        form.add(new JLabel("Orientation"));
        form.add(terrainOrientationSlider);
        form.add(new JLabel("Curvature"));
        form.add(terrainCurvatureSlider);
        panel.add(form, BorderLayout.CENTER);

        ChangeListener previewListener = event -> {
            updateTerrainToolControls();
            updateTerrainPreview();
        };
        terrainWidthSpinner.addChangeListener(previewListener);
        terrainHeightSpinner.addChangeListener(previewListener);
        terrainAltitudeSpinner.addChangeListener(previewListener);
        terrainOrientationSlider.addChangeListener(previewListener);
        terrainCurvatureSlider.addChangeListener(previewListener);
        updateTerrainToolControls();
        return panel;
    }

    private void addTerrainToolButton(JPanel panel, String label, TerrainTool tool) {
        JToggleButton button = new JToggleButton(label);
        button.putClientProperty("terrainTool", tool);
        button.addActionListener(event -> {
            if (tool == TerrainTool.SINGLE && terrainAltitude() == 32) {
                terrainAltitudeSpinner.setValue(1);
            }
            if (tool != TerrainTool.SINGLE) {
                singlePointTerrainPick = null;
            }
            updateTerrainToolControls();
            updateTerrainPreview();
        });
        installViewportRefocus(button);
        terrainToolGroup.add(button);
        panel.add(button);
        if (tool == TerrainTool.RAISE) {
            button.setSelected(true);
        }
    }

    private JPanel buildPaintPanel() {
        JPanel panel = new JPanel(new GridLayout(0, 2, 6, 6));
        paintModeCheckBox.addActionListener(event -> {
            if (!paintModeCheckBox.isSelected()) {
                viewportPanel.setCellOverlay(null, null, null, null);
            }
        });
        installViewportRefocus(paintModeCheckBox);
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
        installViewportRefocus(choose);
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
        installViewportRefocus(reset);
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
            if (onExpansionChanged != null) {
                onExpansionChanged.run();
            }
            refocusViewportLater();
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
                cameraMoveStep,
                cameraTurnStep,
                cameraAcceleration,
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
        ChangeListener rerenderListener = event -> {
            if (!batchingCameraControlUpdate) {
                rerender();
            }
        };
        zoomSlider.addChangeListener(event -> updateZoomValueLabels());
        zoomSlider.addChangeListener(rerenderListener);
        zoomSlider.addChangeListener(event -> scheduleSidebarPreferencesSave());
        visibleGridSlider.addChangeListener(event -> {
            updateVisibleGridLabel();
            rerender();
        });
        cameraXSpinner.addChangeListener(rerenderListener);
        cameraXSpinner.addChangeListener(event -> {
            if (!batchingCameraControlUpdate) {
                scheduleSidebarPreferencesSave();
            }
        });
        cameraYSpinner.addChangeListener(rerenderListener);
        cameraYSpinner.addChangeListener(event -> {
            if (!batchingCameraControlUpdate) {
                scheduleSidebarPreferencesSave();
            }
        });
        cameraZSpinner.addChangeListener(rerenderListener);
        cameraZSpinner.addChangeListener(event -> {
            if (!batchingCameraControlUpdate) {
                scheduleSidebarPreferencesSave();
            }
        });
        yawSpinner.addChangeListener(rerenderListener);
        yawSpinner.addChangeListener(event -> {
            if (!batchingCameraControlUpdate) {
                scheduleSidebarPreferencesSave();
            }
        });
        pitchSpinner.addChangeListener(rerenderListener);
        pitchSpinner.addChangeListener(event -> {
            if (!batchingCameraControlUpdate) {
                scheduleSidebarPreferencesSave();
            }
        });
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

        installViewportRefocus(showCoursesCheckBox);
        installViewportRefocus(alwaysShowMainCourseCheckBox);
        installViewportRefocus(showObjectsCheckBox);
        installViewportRefocus(showGroundBoxesCheckBox);
        installViewportRefocus(showModelGridCheckBox);
        installViewportRefocus(showGroundBoxGridCheckBox);
        installViewportRefocus(showColliderBoxesCheckBox);
        installViewportRefocus(showWaterCheckBox);
        installViewportRefocus(perspectiveModeButton);
        installViewportRefocus(topDownModeButton);
        installViewportRefocus(terrainModeButton);
        installViewportRefocus(texturesModeButton);
        installViewportRefocus(courseModeButton);
        installViewportRefocus(objectsModeButton);
        installViewportRefocus(groundBoxesModeButton);
        installViewportRefocus(focusSelectionButton);
    }

    private void bindViewportKeyboardControls() {
        bindViewportAction("typed s", "terrain-single-raise", () -> applySinglePointTerrainEdit(1));
        bindViewportAction("typed x", "terrain-single-lower", () -> applySinglePointTerrainEdit(-1));
        bindObjectEditKeys();
        bindNavigationKeys();
        bindViewportAction("typed 1", "object-resize-one", () -> resizeSelectedBoxOrNoop(0, -1));
        bindViewportAction("typed 2", "object-resize-two-or-camera", () -> {
            if (!resizeSelectedBoxOrNoop(0, 1)) {
                moveCameraRelative(-1.0, 0.0, 0.0);
            }
        });
        bindViewportAction("typed 8", "camera-forward-eight", () -> moveCameraRelative(1.0, 0.0, 0.0));
        bindViewportAction("typed 4", "object-resize-four-or-camera", () -> {
            if (!resizeSelectedBoxOrNoop(1, 1)) {
                nudgeYaw(-cameraTurnStep);
            }
        });
        bindViewportAction("typed 6", "object-resize-six-or-camera", () -> {
            if (!resizeSelectedBoxOrNoop(2, 1)) {
                nudgeYaw(cameraTurnStep);
            }
        });
        bindViewportAction("typed 3", "object-resize-three-or-camera", () -> {
            if (!resizeSelectedBoxOrNoop(1, -1)) {
                nudgePitch(-cameraTurnStep);
            }
        });
        bindViewportAction("typed 9", "camera-pitch-up-nine", () -> nudgePitch(cameraTurnStep));
        bindViewportAction("typed 5", "object-resize-five-or-camera", () -> {
            if (!resizeSelectedBoxOrNoop(2, -1)) {
                levelPitch();
            }
        });
        bindViewportAction("typed 7", "camera-north-seven", this::viewNorth);
        bindViewportAction("HOME", "camera-view-north-home", this::viewNorth);
    }

    private int activeTrackWorldExtent() {
        return currentDocument != null ? currentDocument.trackWorldExtent() : ViewportDefinition.TRACK_WORLD_SIZE;
    }

    private int activeTerrainGridCells() {
        return currentDocument != null ? currentDocument.terrainGridCells() : 256;
    }

    private void refreshCameraSpinnerBoundsToMatchTrack() {
        int max = ViewportDefinition.TRACK_WORLD_SIZE;
        if (currentDocument != null) {
            max = Math.max(max, currentDocument.trackWorldExtent());
        }
        SpinnerNumberModel mx = (SpinnerNumberModel) cameraXSpinner.getModel();
        SpinnerNumberModel my = (SpinnerNumberModel) cameraYSpinner.getModel();
        mx.setMaximum(max);
        my.setMaximum(max);
        cameraXSpinner.setValue(clampInt(((Number) cameraXSpinner.getValue()).intValue(), 0, max));
        cameraYSpinner.setValue(clampInt(((Number) cameraYSpinner.getValue()).intValue(), 0, max));
    }

    private void bindNavigationKeys() {
        bindNavigationAxis(KeyEvent.VK_UP, "nav-forward-arrow", () -> navigationForward = 1, () -> clearNavigationForward(1));
        bindNavigationAxis(KeyEvent.VK_NUMPAD8, "nav-forward-numpad", () -> navigationForward = 1, () -> clearNavigationForward(1));
        bindNavigationAxis(KeyEvent.VK_DOWN, "nav-back-arrow", () -> navigationForward = -1, () -> clearNavigationForward(-1));
        bindNavigationAxis(KeyEvent.VK_NUMPAD2, "nav-back-numpad", () -> navigationForward = -1, () -> clearNavigationForward(-1));
        bindNavigationAxis(KeyEvent.VK_COMMA, "nav-strafe-left", () -> navigationStrafe = -1, () -> clearNavigationStrafe(-1));
        bindNavigationAxis(KeyEvent.VK_PERIOD, "nav-strafe-right", () -> navigationStrafe = 1, () -> clearNavigationStrafe(1));
        bindNavigationAxis(KeyEvent.VK_LEFT, "nav-yaw-left-arrow", () -> navigationYaw = -1, () -> clearNavigationYaw(-1));
        bindNavigationAxis(KeyEvent.VK_NUMPAD4, "nav-yaw-left-numpad", () -> navigationYaw = -1, () -> clearNavigationYaw(-1));
        bindNavigationAxis(KeyEvent.VK_RIGHT, "nav-yaw-right-arrow", () -> navigationYaw = 1, () -> clearNavigationYaw(1));
        bindNavigationAxis(KeyEvent.VK_NUMPAD6, "nav-yaw-right-numpad", () -> navigationYaw = 1, () -> clearNavigationYaw(1));
        bindNavigationAxis(KeyEvent.VK_PAGE_UP, "nav-pitch-up-page", () -> navigationPitch = 1, () -> clearNavigationPitch(1));
        bindNavigationAxis(KeyEvent.VK_NUMPAD9, "nav-pitch-up-numpad", () -> navigationPitch = 1, () -> clearNavigationPitch(1));
        bindNavigationAxis(KeyEvent.VK_PAGE_DOWN, "nav-pitch-down-page", () -> navigationPitch = -1, () -> clearNavigationPitch(-1));
        bindNavigationAxis(KeyEvent.VK_NUMPAD3, "nav-pitch-down-numpad", () -> navigationPitch = -1, () -> clearNavigationPitch(-1));
        bindNavigationAxis(KeyEvent.VK_A, "nav-up-a", () -> navigationVertical = 1, () -> clearNavigationVertical(1));
        bindNavigationAxis(KeyEvent.VK_Z, "nav-down-z", () -> navigationVertical = -1, () -> clearNavigationVertical(-1));
        bindNavigationAxis(KeyEvent.VK_SHIFT, "nav-fast-shift", () -> navigationFast = true, () -> navigationFast = false);
    }

    private void bindNavigationAxis(int keyCode, String actionKey, Runnable pressed, Runnable released) {
        bindViewportKeyStroke(KeyStroke.getKeyStroke(keyCode, 0, false), actionKey + "-pressed", () -> {
            pressed.run();
            startNavigationTimer();
        });
        bindViewportKeyStroke(KeyStroke.getKeyStroke(keyCode, 0, true), actionKey + "-released", released);
        if (keyCode != KeyEvent.VK_SHIFT) {
            bindViewportKeyStroke(KeyStroke.getKeyStroke(keyCode, KeyEvent.SHIFT_DOWN_MASK, false), actionKey + "-shift-pressed", () -> {
                pressed.run();
                startNavigationTimer();
            });
            bindViewportKeyStroke(KeyStroke.getKeyStroke(keyCode, KeyEvent.SHIFT_DOWN_MASK, true), actionKey + "-shift-released", released);
        }
    }

    private void startNavigationTimer() {
        if (navigationTimer == null) {
            navigationTimer = new Timer(33, event -> onNavigationTimer());
            navigationTimer.setCoalesce(true);
        }
        if (!navigationTimer.isRunning()) {
            navigationTimer.start();
        }
    }

    private void stopNavigationTimerIfIdle() {
        if (!navigationActive()) {
            navigationForwardScale = 0.0;
            navigationStrafeScale = 0.0;
            if (navigationTimer != null) {
                navigationTimer.stop();
            }
        }
    }

    private boolean navigationActive() {
        return navigationForward != 0
                || navigationStrafe != 0
                || navigationVertical != 0
                || navigationYaw != 0
                || navigationPitch != 0;
    }

    private void onNavigationTimer() {
        if (!navigationActive()) {
            stopNavigationTimerIfIdle();
            return;
        }
        if (topDownModeButton.isSelected()) {
            applyTopDownNavigationTick();
        } else {
            applyPerspectiveNavigationTick();
        }
    }

    private void applyTopDownNavigationTick() {
        ensureTopDownCenterInitialized();
        int step = topDownKeyboardPanStep() * (navigationFast ? 2 : 1);
        int dx = navigationStrafe + navigationYaw;
        int dy = navigationForward;
        if (dx != 0 || dy != 0) {
            topDownCenterX = clampInt(topDownCenterX + dx * step, 0, activeTrackWorldExtent());
            topDownCenterY = clampInt(topDownCenterY + dy * step, 0, activeTrackWorldExtent());
            rerender();
        }
        if (navigationVertical != 0) {
            nudgeTopDownZoomAltitude(navigationVertical > 0 ? 2 : -2);
        }
    }

    private void applyPerspectiveNavigationTick() {
        double target = navigationFast ? cameraAcceleration : 1.0;
        double moveBoost = navigationFast ? Math.max(2.25, cameraAcceleration) : 1.0;
        navigationForwardScale = approachNavigationScale(navigationForwardScale, navigationForward * target);
        navigationStrafeScale = approachNavigationScale(navigationStrafeScale, navigationStrafe * target);
        double yawStep = navigationYaw * cameraTurnStep * target;
        double pitchStep = navigationPitch * cameraTurnStep * target;
        int verticalStep = Math.max(16, (int) Math.round(cameraMoveStep * 2.0 / 3.0 * moveBoost));
        int deltaZ = lockViewAltitude ? 0 : navigationVertical * verticalStep;
        double yawRadians = Math.toRadians(((Number) yawSpinner.getValue()).doubleValue());
        int deltaX = (int) Math.round((Math.sin(yawRadians) * navigationForwardScale
                + Math.cos(yawRadians) * navigationStrafeScale) * cameraMoveStep * moveBoost);
        int deltaY = (int) Math.round((Math.cos(yawRadians) * navigationForwardScale
                - Math.sin(yawRadians) * navigationStrafeScale) * cameraMoveStep * moveBoost);
        if (deltaX == 0 && deltaY == 0 && deltaZ == 0 && yawStep == 0.0 && pitchStep == 0.0) {
            return;
        }
        updateCameraControls(() -> {
            cameraXSpinner.setValue(clampInt(((Number) cameraXSpinner.getValue()).intValue() + deltaX, 0, activeTrackWorldExtent()));
            cameraYSpinner.setValue(clampInt(((Number) cameraYSpinner.getValue()).intValue() + deltaY, 0, activeTrackWorldExtent()));
            cameraZSpinner.setValue(clampInt(((Number) cameraZSpinner.getValue()).intValue() + deltaZ, 64, 8192));
            if (yawStep != 0.0) {
                yawSpinner.setValue(wrapDegrees(((Number) yawSpinner.getValue()).doubleValue() + yawStep));
            }
            if (pitchStep != 0.0) {
                pitchSpinner.setValue(clampDouble(((Number) pitchSpinner.getValue()).doubleValue() + pitchStep, -89.0, 10.0));
            }
        });
    }

    private double approachNavigationScale(double current, double target) {
        double step = 0.18 * Math.max(1.0, cameraAcceleration);
        if (current < target) {
            return Math.min(target, current + step);
        }
        if (current > target) {
            return Math.max(target, current - step);
        }
        return current;
    }

    private void clearNavigationForward(int value) {
        if (navigationForward == value) {
            navigationForward = 0;
            navigationForwardScale = 0.0;
        }
        stopNavigationTimerIfIdle();
    }

    private void clearNavigationStrafe(int value) {
        if (navigationStrafe == value) {
            navigationStrafe = 0;
            navigationStrafeScale = 0.0;
        }
        stopNavigationTimerIfIdle();
    }

    private void clearNavigationVertical(int value) {
        if (navigationVertical == value) {
            navigationVertical = 0;
        }
        stopNavigationTimerIfIdle();
    }

    private void clearNavigationYaw(int value) {
        if (navigationYaw == value) {
            navigationYaw = 0;
        }
        stopNavigationTimerIfIdle();
    }

    private void clearNavigationPitch(int value) {
        if (navigationPitch == value) {
            navigationPitch = 0;
        }
        stopNavigationTimerIfIdle();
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
            openTrack(chooser.getSelectedFile().toPath(), false);
        }
    }

    /**
     * @param reusePodTrackIndexIfSameFile when true and {@code path} is the same as the loaded source, skip the
     *     multi-track picker and keep {@link #currentTrackIndex} (used by Reload).
     */
    private void openTrack(Path path, boolean reusePodTrackIndexIfSameFile) {
        final int loadIndex;
        try {
            loadIndex = resolveTrackIndexForOpen(path, reusePodTrackIndexIfSameFile);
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
                return loader.loadWithReport(path, loadIndex, (message, percent) ->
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
                    applyLoadedTrack(path, result, loadIndex);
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

    /**
     * Chooses embedded track index for POD opens. Multiple entries show a picker unless {@code reusePodTrackIndexIfSameFile}
     * and the path matches the already-loaded source (Reload).
     */
    private int resolveTrackIndexForOpen(Path path, boolean reusePodTrackIndexIfSameFile) throws IOException {
        String lower = path.getFileName().toString().toLowerCase(Locale.ROOT);
        if (!lower.endsWith(".pod")) {
            return 0;
        }
        List<PodTrackChoice> choices = PodTrackLoader.listPodTrackChoices(path);
        if (choices.isEmpty()) {
            throw new IOException("No tracks found in POD archive");
        }
        if (choices.size() == 1) {
            return 0;
        }
        if (reusePodTrackIndexIfSameFile && currentSource != null) {
            try {
                if (Files.isSameFile(path, currentSource)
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
        if (currentSource == null) {
            showPlaceholder("No track is loaded yet.");
            return;
        }
        openTrack(currentSource, true);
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
            RenderFrame frame;
            synchronized (renderer) {
                frame = renderer.render(currentDocument, createCurrentViewport());
            }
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
        if (!d.getFlightTunnelLinks().isEmpty()) {
            sb.append("Tunnel networks (TNL): ")
                    .append(d.getFlightTunnelLinks().size())
                    .append(System.lineSeparator());
        }
        if (!d.getFlightVideoPaths().isEmpty()) {
            sb.append("Flight video refs: ")
                    .append(d.getFlightVideoPaths().size())
                    .append(System.lineSeparator());
        }
        if (!d.getFlightAuxiliaryResources().isEmpty()) {
            sb.append("Flight auxiliary: ")
                    .append(String.join(", ", d.getFlightAuxiliaryResources()))
                    .append(System.lineSeparator());
        }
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
            TrackDocument.TrackTerrain.applyBlobInference(
                    currentDocument.getTerrain(),
                    currentDocument.getTerrain().getClrData(),
                    currentDocument.getTerrain().getLteData());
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
            deleteSelectedGroundBox();
            return;
        }
        deleteSelectedObject();
    }

    private TrackDocument.TrackGroundBox selectedGroundBox() {
        SceneItem selected = sceneList.getSelectedValue();
        return selected != null && selected.target() instanceof TrackDocument.TrackGroundBox groundBox ? groundBox : null;
    }

    private void deleteSelectedGroundBox() {
        SceneItem selected = sceneList.getSelectedValue();
        if (selected == null || !(selected.target() instanceof TrackDocument.TrackGroundBox)) {
            return;
        }
        int index = parseSceneIndex(selected.key());
        if (index >= 0 && index < currentDocument.getGroundBoxes().size()) {
            currentDocument.getGroundBoxes().remove(index);
            rebuildSceneBrowser(null);
            rerender();
            statusLabel.setText("Deleted ground box #" + index);
        }
    }

    private void copySelectedGroundBox() {
        TrackDocument.TrackGroundBox groundBox = selectedGroundBox();
        if (groundBox == null) {
            return;
        }
        groundBoxClipboard = copyGroundBox(groundBox);
        statusLabel.setText("Copied ground box");
    }

    private void cutSelectedGroundBox() {
        copySelectedGroundBox();
        deleteSelectedGroundBox();
    }

    private void pasteGroundBoxAtLastPick() {
        if (currentDocument == null || groundBoxClipboard == null || lastTerrainPick == null) {
            return;
        }
        TrackDocument.TrackGroundBox copy = copyGroundBox(groundBoxClipboard);
        copy.setX(lastTerrainPick.gridX());
        copy.setY(lastTerrainPick.gridY());
        updateGroundBoxDerivedFields(copy);
        currentDocument.getGroundBoxes().add(copy);
        String key = "groundBox:" + (currentDocument.getGroundBoxes().size() - 1);
        rebuildSceneBrowser(key);
        rerender();
        statusLabel.setText("Pasted ground box at " + lastTerrainPick.label());
    }

    private void rotateSelectedGroundBox() {
        TrackDocument.TrackGroundBox groundBox = selectedGroundBox();
        if (groundBox == null) {
            return;
        }
        int width = groundBox.getWidth();
        groundBox.setWidth(groundBox.getHeight());
        groundBox.setHeight(width);
        transformGroundBoxTextures(groundBox, true);
        updateGroundBoxDerivedFields(groundBox);
        applyObjectChanges(currentSelectedKey(), "Rotated ground box");
    }

    private void mirrorSelectedGroundBox() {
        TrackDocument.TrackGroundBox groundBox = selectedGroundBox();
        if (groundBox == null) {
            return;
        }
        transformGroundBoxTextures(groundBox, false);
        applyObjectChanges(currentSelectedKey(), "Mirrored ground box textures");
    }

    private boolean nudgeSelectedObjectXY(int dx, int dy) {
        SceneItem selected = sceneList.getSelectedValue();
        if (selected == null) {
            return false;
        }
        if (selected.target() instanceof TrackDocument.TrackBox box) {
            int[] position = box.getPosition();
            box.setPosition(new int[] {
                clampInt(position[0] + dx, 0, activeTrackWorldExtent()),
                clampInt(position[1] + dy, 0, activeTrackWorldExtent()),
                position[2]
            });
            applyObjectChanges(selected.key(), "Moved " + selected.title());
            return true;
        }
        if (selected.target() instanceof TrackDocument.TrackGroundBox groundBox) {
            int cellDx = Integer.compare(dx, 0);
            int cellDy = Integer.compare(dy, 0);
            int gMax = activeTerrainGridCells() - 1;
            groundBox.setX(clampInt(groundBox.getX() + cellDx, 0, gMax));
            groundBox.setY(clampInt(groundBox.getY() + cellDy, 0, gMax));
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
        int g = activeTerrainGridCells();
        int gMax = g - 1;
        int clrBytes = g * g * 2;
        byte[] clr = currentDocument.getTerrain().getClrData();
        if (clr == null || clr.length < clrBytes) {
            clr = new byte[clrBytes];
            currentDocument.getTerrain().setClrData(clr);
        }
        for (int y = 0; y < areaHeight; y++) {
            for (int x = 0; x < areaWidth; x++) {
                int gridX = startX + x;
                int gridY = startY + y;
                if (gridX < 0 || gridX > gMax || gridY < 0 || gridY > gMax) {
                    continue;
                }
                int offset = (gridX + gridY * g) * 2;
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
        JSpinner dialogCameraX = integerSpinner(((Number) cameraXSpinner.getValue()).intValue(), 0, activeTrackWorldExtent(), 32);
        JSpinner dialogCameraY = integerSpinner(((Number) cameraYSpinner.getValue()).intValue(), 0, activeTrackWorldExtent(), 32);
        JSpinner dialogCameraZ = integerSpinner(((Number) cameraZSpinner.getValue()).intValue(), 64, 8192, 32);
        JSpinner dialogYaw = doubleSpinner(((Number) yawSpinner.getValue()).doubleValue(), -360.0, 360.0, 1.0);
        JSpinner dialogPitch = doubleSpinner(((Number) pitchSpinner.getValue()).doubleValue(), -89.0, 10.0, 1.0);
        JSpinner dialogMoveStep = integerSpinner(cameraMoveStep, 8, 256, 4);
        JSpinner dialogTurnStep = doubleSpinner(cameraTurnStep, 0.25, 10.0, 0.25);
        JSpinner dialogAcceleration = doubleSpinner(cameraAcceleration, 1.0, 4.0, 0.1);
        JCheckBox dialogLockAltitude = new JCheckBox("Lock View Altitude", lockViewAltitude);
        addFormRow(cameraPanel, "Camera X", dialogCameraX);
        addFormRow(cameraPanel, "Camera Y", dialogCameraY);
        addFormRow(cameraPanel, "Camera Z", dialogCameraZ);
        addFormRow(cameraPanel, "Yaw", dialogYaw);
        addFormRow(cameraPanel, "Pitch", dialogPitch);
        addFormRow(cameraPanel, "Move step", dialogMoveStep);
        addFormRow(cameraPanel, "Turn step", dialogTurnStep);
        addFormRow(cameraPanel, "Acceleration", dialogAcceleration);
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
            cameraMoveStep = clampInt(((Number) dialogMoveStep.getValue()).intValue(), 8, 256);
            cameraTurnStep = clampDouble(((Number) dialogTurnStep.getValue()).doubleValue(), 0.25, 10.0);
            cameraAcceleration = clampDouble(((Number) dialogAcceleration.getValue()).doubleValue(), 1.0, 4.0);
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
            refocusViewportLater();
        });
        cancelButton.addActionListener(event -> {
            dialog.dispose();
            refocusViewportLater();
        });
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
        String origin = switch (currentDocument.getTrackOrigin()) {
            case CPR -> "CPR";
            case MTM2 -> "MTM2";
            case MTM1 -> "MTM1";
            case TERMINAL_VELOCITY -> "TV";
            case FURY3 -> "Fury3";
            case HELLBENDER -> "Hellbender";
            case UNKNOWN -> "Unknown";
        };
        String type = switch (currentDocument.getTrackType()) {
            case CIRCUIT -> "Circuit";
            case RALLY -> "Rally";
            case RUMBLE -> "Rumble";
        };
        trackLabel.setText(trackName + " (" + type + ")");
        countsLabel.setText("");
        setTitle(trackName + " (" + origin + ") - JTraxx");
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

    private void cycleFlightTerrainTextureRotation() {
        flightTerrainTextureRotationQuarterTurns = (flightTerrainTextureRotationQuarterTurns + 1) & 3;
        updateCameraLocationLabel();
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
        if (currentEditorMode() != ViewportDefinition.EditorMode.TERRAIN) {
            singlePointTerrainPick = null;
            viewportPanel.setTerrainEditOverlay(null, null, null, null, null, null, null, null);
        }
        if (currentEditorMode() != ViewportDefinition.EditorMode.COURSE) {
            hoveredCourseEndpoint = null;
            draggingCourseEndpoint = null;
            selectedCourseEditSegmentIndex = -1;
            viewportPanel.setCourseEditOverlay(null, null, null, null, null, null);
        }
        updateModePanelsVisibility();
        rerender();
    }

    private void updateModePanelsVisibility() {
        boolean courseMode = currentEditorMode() == ViewportDefinition.EditorMode.COURSE;
        boolean objectsMode = currentEditorMode() == ViewportDefinition.EditorMode.OBJECTS;
        boolean groundBoxesMode = currentEditorMode() == ViewportDefinition.EditorMode.GROUND_BOXES;
        boolean texturesMode = currentEditorMode() == ViewportDefinition.EditorMode.TEXTURES;
        if (courseSection != null) {
            courseSection.setVisible(courseMode);
        }
        if (terrainSection != null) {
            terrainSection.setVisible(currentEditorMode() == ViewportDefinition.EditorMode.TERRAIN);
        }
        if (sceneSection != null) {
            sceneSection.setVisible(courseMode || objectsMode || groundBoxesMode);
        }
        if (groundBoxSection != null) {
            groundBoxSection.setVisible(groundBoxesMode);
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
            nudgeYaw(-cameraTurnStep);
        }
    }

    private void onViewportArrowRight() {
        if (topDownModeButton.isSelected()) {
            nudgeTopDownMap(1, 0);
        } else {
            nudgeYaw(cameraTurnStep);
        }
    }

    private void onViewportShiftArrowUp() {
        if (topDownModeButton.isSelected()) {
            nudgeTopDownMap(0, 2);
        } else {
            moveCameraRelative(cameraAcceleration, 0.0, 0.0);
        }
    }

    private void onViewportShiftArrowDown() {
        if (topDownModeButton.isSelected()) {
            nudgeTopDownMap(0, -2);
        } else {
            moveCameraRelative(-cameraAcceleration, 0.0, 0.0);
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
        topDownCenterX = clampInt(topDownCenterX + dirX * step, 0, activeTrackWorldExtent());
        topDownCenterY = clampInt(topDownCenterY + dirY * step, 0, activeTrackWorldExtent());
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
        int movementStep = cameraMoveStep;
        int verticalStep = Math.max(16, (int) Math.round(cameraMoveStep * 2.0 / 3.0));
        int deltaX = (int) Math.round((Math.sin(yawRadians) * forwardScale + Math.cos(yawRadians) * strafeScale) * movementStep);
        int deltaY = (int) Math.round((Math.cos(yawRadians) * forwardScale - Math.sin(yawRadians) * strafeScale) * movementStep);
        int deltaZ = lockViewAltitude ? 0 : (int) Math.round(verticalScale * verticalStep);

        updateCameraControls(() -> {
            cameraXSpinner.setValue(clampInt(((Number) cameraXSpinner.getValue()).intValue() + deltaX, 0, activeTrackWorldExtent()));
            cameraYSpinner.setValue(clampInt(((Number) cameraYSpinner.getValue()).intValue() + deltaY, 0, activeTrackWorldExtent()));
            cameraZSpinner.setValue(clampInt(((Number) cameraZSpinner.getValue()).intValue() + deltaZ, 64, 8192));
        });
    }

    private void nudgeYaw(double deltaDegrees) {
        if (currentDocument == null || topDownModeButton.isSelected()) {
            return;
        }
        updateCameraControls(() ->
                yawSpinner.setValue(wrapDegrees(((Number) yawSpinner.getValue()).doubleValue() + deltaDegrees)));
    }

    private void nudgePitch(double deltaDegrees) {
        if (currentDocument == null || topDownModeButton.isSelected()) {
            return;
        }
        updateCameraControls(() ->
                pitchSpinner.setValue(clampDouble(((Number) pitchSpinner.getValue()).doubleValue() + deltaDegrees, -89.0, 10.0)));
    }

    private void levelPitch() {
        if (currentDocument == null || topDownModeButton.isSelected()) {
            return;
        }
        updateCameraControls(() -> pitchSpinner.setValue(0.0));
    }

    private void viewNorth() {
        if (currentDocument == null || topDownModeButton.isSelected()) {
            return;
        }
        updateCameraControls(() -> yawSpinner.setValue(0.0));
    }

    private void updateCameraControls(Runnable update) {
        batchingCameraControlUpdate = true;
        try {
            update.run();
        } finally {
            batchingCameraControlUpdate = false;
        }
        rerender();
        scheduleSidebarPreferencesSave();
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
                return;
            }
            if (currentEditorMode() == ViewportDefinition.EditorMode.TERRAIN) {
                if (currentTerrainTool() == TerrainTool.SINGLE) {
                    singlePointTerrainPick = terrainPick;
                    updateTerrainSinglePointPreview(viewport, terrainPick);
                    statusLabel.setText("Single point armed at " + terrainPick.label() + "; press S/X to raise/lower");
                } else {
                    applyTerrainToolAtPick(terrainPick);
                }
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
        if (currentDocument != null && frameX >= 0 && frameY >= 0
                && currentEditorMode() == ViewportDefinition.EditorMode.COURSE) {
            ViewportDefinition viewport = createCurrentViewport();
            hoveredCourseEndpoint = pickCourseEndpoint(viewport, frameX, frameY);
            refreshCourseEditOverlay(hoveredCourseEndpoint);
            TerrainPick pick = pickTerrain(viewport, frameX, frameY);
            if (pick != null) {
                lastTerrainPick = pick;
                currentPickOverlay = new PickOverlay(frameX, frameY, pick.label());
                viewportPanel.setSelectionOverlay(frameX, frameY, pick.label());
            }
            return;
        }
        if (currentDocument != null && frameX >= 0 && frameY >= 0
                && currentEditorMode() == ViewportDefinition.EditorMode.TERRAIN) {
            ViewportDefinition viewport = createCurrentViewport();
            TerrainPick pick = pickTerrain(viewport, frameX, frameY);
            if (pick != null) {
                lastTerrainPick = pick;
                currentPickOverlay = new PickOverlay(frameX, frameY, pick.label());
                updateTerrainPreview(viewport, pick);
            }
            return;
        }
        hoveredCourseEndpoint = null;
        viewportPanel.setCourseEditOverlay(null, null, null, null, null, null);
        viewportPanel.setTerrainEditOverlay(null, null, null, null, null, null, null, null);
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
        } else if (currentEditorMode() == ViewportDefinition.EditorMode.TERRAIN) {
            showTerrainContextMenu(panelX, panelY, pick != null);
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
            boolean hasGroundBoxAtPick = selectGroundBoxAtCell(pick.gridX(), pick.gridY());
            showGroundBoxContextMenu(panelX, panelY, true, hasGroundBoxAtPick);
        } else if (currentEditorMode() == ViewportDefinition.EditorMode.COURSE) {
            showCourseContextMenu(viewport, frameX, frameY, panelX, panelY, pick != null);
        }
    }

    private boolean handleViewportDragStart(int frameX, int frameY) {
        if (currentDocument == null || currentEditorMode() != ViewportDefinition.EditorMode.COURSE) {
            return false;
        }
        draggingCourseEndpoint = pickCourseEndpoint(createCurrentViewport(), frameX, frameY);
        if (draggingCourseEndpoint != null) {
            hoveredCourseEndpoint = draggingCourseEndpoint;
            selectedCourseEditSegmentIndex = draggingCourseEndpoint.segmentIndex();
            refreshCourseEditOverlay(draggingCourseEndpoint);
            statusLabel.setText("Dragging course segment " + (draggingCourseEndpoint.segmentIndex() + 1)
                    + " " + endpointLabel(draggingCourseEndpoint.handle()));
            return true;
        }
        return false;
    }

    private void handleViewportDrag(int frameX, int frameY) {
        if (draggingCourseEndpoint == null || currentDocument == null) {
            return;
        }
        ViewportDefinition viewport = createCurrentViewport();
        TerrainPick pick = pickTerrain(viewport, frameX, frameY);
        if (pick == null) {
            return;
        }
        lastTerrainPick = pick;
        TrackDocument.TrackCourseSegment segment = segmentFromEndpointPick(draggingCourseEndpoint);
        if (segment == null) {
            return;
        }
        int[] point = new int[] { pick.worldX(), pick.worldY(), pick.altitude() };
        if (draggingCourseEndpoint.handle() == RenderViewportPanel.CourseEditHandle.START) {
            segment.setStart(point);
        } else {
            segment.setEnd(point);
        }
        rerender();
        refreshCourseEditOverlay(draggingCourseEndpoint);
    }

    private void handleViewportDragEnd(int frameX, int frameY) {
        if (draggingCourseEndpoint != null) {
            statusLabel.setText("Moved course segment " + (draggingCourseEndpoint.segmentIndex() + 1)
                    + " " + endpointLabel(draggingCourseEndpoint.handle()));
        }
        draggingCourseEndpoint = null;
        if (currentDocument != null && currentEditorMode() == ViewportDefinition.EditorMode.COURSE) {
            hoveredCourseEndpoint = pickCourseEndpoint(createCurrentViewport(), frameX, frameY);
            refreshCourseEditOverlay(hoveredCourseEndpoint);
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

    private void showTerrainContextMenu(int panelX, int panelY, boolean hasTerrainPick) {
        JPopupMenu menu = new JPopupMenu();
        JMenuItem copy = menuItem("Copy Area", event -> copyTerrainArea());
        copy.setEnabled(hasTerrainPick);
        menu.add(copy);
        JMenuItem paste = menuItem("Paste Area", event -> pasteTerrainArea());
        paste.setEnabled(hasTerrainPick && terrainAreaClipboard != null);
        paste.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_V, java.awt.event.InputEvent.CTRL_DOWN_MASK));
        menu.add(paste);
        menu.addSeparator();
        menu.add(menuItem("Raise/Lower", event -> showRaiseLowerTerrainDialog()));
        menu.addSeparator();
        menu.add(menuItem("Copy Terrain as Bitmap", event -> copyTerrainAsBitmap()));
        menu.add(menuItem("Paste Terrain Bitmap", event -> pasteTerrainBitmap()));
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

    private void showGroundBoxContextMenu(int panelX, int panelY, boolean hasTerrainPick, boolean hasGroundBox) {
        JPopupMenu menu = new JPopupMenu();
        JMenuItem insert = menuItem("Insert", event -> insertGroundBoxAtLastPick());
        insert.setEnabled(hasTerrainPick);
        menu.add(insert);
        JMenuItem delete = menuItem("Delete", event -> deleteSelectedGroundBox());
        delete.setEnabled(hasGroundBox);
        menu.add(delete);
        menu.addSeparator();
        JMenuItem rotate = menuItem("Rotate 90 deg", event -> rotateSelectedGroundBox());
        rotate.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_R, 0));
        rotate.setEnabled(hasGroundBox);
        menu.add(rotate);
        JMenuItem mirror = menuItem("Mirror", event -> mirrorSelectedGroundBox());
        mirror.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_M, 0));
        mirror.setEnabled(hasGroundBox);
        menu.add(mirror);
        menu.addSeparator();
        JMenuItem cut = menuItem("Cut Box", event -> cutSelectedGroundBox());
        cut.setEnabled(hasGroundBox);
        menu.add(cut);
        JMenuItem copy = menuItem("Copy Box", event -> copySelectedGroundBox());
        copy.setEnabled(hasGroundBox);
        menu.add(copy);
        JMenuItem paste = menuItem("Paste Box", event -> pasteGroundBoxAtLastPick());
        paste.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_V, java.awt.event.InputEvent.CTRL_DOWN_MASK));
        paste.setEnabled(groundBoxClipboard != null && hasTerrainPick);
        menu.add(paste);
        menu.addSeparator();
        menu.add(menuItem("Display Textures Box", event -> showTextureViewer()));
        menu.show(viewportPanel, panelX, panelY);
    }

    private void showCourseContextMenu(
            ViewportDefinition viewport,
            int frameX,
            int frameY,
            int panelX,
            int panelY,
            boolean hasTerrainPick) {
        CourseSegmentPick segmentPick = pickCourseSegment(viewport, frameX, frameY);
        JPopupMenu menu = new JPopupMenu();
        JMenuItem insert = menuItem("Insert Segment", event -> insertCourseSegmentAtLastPick());
        insert.setEnabled(hasTerrainPick);
        menu.add(insert);
        JMenuItem delete = menuItem("Delete Segment", event -> deleteCourseSegment(segmentPick));
        delete.setEnabled(segmentPick != null);
        menu.add(delete);
        JMenuItem reverse = menuItem("Reverse", event -> reverseCourseSegment(segmentPick));
        reverse.setEnabled(segmentPick != null);
        menu.add(reverse);
        JMenuItem speedLimit = menuItem("Speed Limit", event -> editCourseSegmentSpeedLimit(segmentPick));
        speedLimit.setEnabled(segmentPick != null);
        menu.add(speedLimit);
        menu.addSeparator();
        JMenuItem generate = menuItem("Generate from Main", event -> generateSelectedCourseFromMain());
        generate.setEnabled(currentDocument != null && selectedCourseIndex > 0
                && !currentDocument.getPrimaryCourse().getSegments().isEmpty());
        menu.add(generate);
        JMenuItem deleteAll = menuItem("Delete All Segments", event -> deleteAllSegmentsFromSelectedCourse());
        TrackDocument.TrackCourse selectedCourse = courseForReading(selectedCourseIndex);
        deleteAll.setEnabled(selectedCourse != null && !selectedCourse.getSegments().isEmpty());
        menu.add(deleteAll);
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

    private CourseSegmentPick pickCourseSegment(ViewportDefinition viewport, int frameX, int frameY) {
        TrackDocument.TrackCourse course = courseForReading(selectedCourseIndex);
        if (course == null) {
            return null;
        }
        CourseSegmentPick best = null;
        for (int i = 0; i < course.getSegments().size(); i++) {
            TrackDocument.TrackCourseSegment segment = course.getSegments().get(i);
            int[] start = projectCoursePoint(viewport, segment.getStart());
            int[] end = projectCoursePoint(viewport, segment.getEnd());
            if (start == null || end == null) {
                continue;
            }
            double distanceSquared = distanceSquaredToSegment(frameX, frameY, start[0], start[1], end[0], end[1]);
            if (best == null || distanceSquared < best.distanceSquared()) {
                best = new CourseSegmentPick(selectedCourseIndex, i, distanceSquared);
            }
        }
        return best != null && best.distanceSquared() <= 16 * 16 ? best : null;
    }

    private CourseEndpointPick pickCourseEndpoint(ViewportDefinition viewport, int frameX, int frameY) {
        TrackDocument.TrackCourse course = courseForReading(selectedCourseIndex);
        if (course == null) {
            return null;
        }
        CourseEndpointPick best = null;
        for (int i = 0; i < course.getSegments().size(); i++) {
            TrackDocument.TrackCourseSegment segment = course.getSegments().get(i);
            best = nearerEndpointPick(best, endpointPick(viewport, frameX, frameY, i, segment, RenderViewportPanel.CourseEditHandle.START));
            best = nearerEndpointPick(best, endpointPick(viewport, frameX, frameY, i, segment, RenderViewportPanel.CourseEditHandle.END));
        }
        if (best != null && best.distanceSquared() <= 16 * 16) {
            selectedCourseEditSegmentIndex = best.segmentIndex();
            return best;
        }
        return null;
    }

    private CourseEndpointPick endpointPick(
            ViewportDefinition viewport,
            int frameX,
            int frameY,
            int segmentIndex,
            TrackDocument.TrackCourseSegment segment,
            RenderViewportPanel.CourseEditHandle handle) {
        int[] point = handle == RenderViewportPanel.CourseEditHandle.START ? segment.getStart() : segment.getEnd();
        int[] projected = projectCoursePoint(viewport, point);
        if (projected == null) {
            return null;
        }
        int dx = projected[0] - frameX;
        int dy = projected[1] - frameY;
        return new CourseEndpointPick(selectedCourseIndex, segmentIndex, handle, dx * dx + dy * dy);
    }

    private CourseEndpointPick nearerEndpointPick(CourseEndpointPick current, CourseEndpointPick candidate) {
        if (candidate == null) {
            return current;
        }
        return current == null || candidate.distanceSquared() < current.distanceSquared() ? candidate : current;
    }

    private void refreshCourseEditOverlay(CourseEndpointPick activeEndpoint) {
        if (currentDocument == null || currentEditorMode() != ViewportDefinition.EditorMode.COURSE) {
            viewportPanel.setCourseEditOverlay(null, null, null, null, null, null);
            return;
        }
        int segmentIndex = activeEndpoint != null ? activeEndpoint.segmentIndex() : selectedCourseEditSegmentIndex;
        TrackDocument.TrackCourseSegment segment = segmentFromCourseIndex(selectedCourseIndex, segmentIndex);
        if (segment == null) {
            viewportPanel.setCourseEditOverlay(null, null, null, null, null, null);
            return;
        }
        ViewportDefinition viewport = createCurrentViewport();
        int[] start = projectCoursePoint(viewport, segment.getStart());
        int[] end = projectCoursePoint(viewport, segment.getEnd());
        if (start == null || end == null) {
            viewportPanel.setCourseEditOverlay(null, null, null, null, null, null);
            return;
        }
        viewportPanel.setCourseEditOverlay(
                start[0],
                start[1],
                end[0],
                end[1],
                Integer.toString(segmentIndex + 1),
                activeEndpoint != null ? activeEndpoint.handle() : null);
    }

    private int[] projectCoursePoint(ViewportDefinition viewport, int[] point) {
        if (point == null || point.length < 3) {
            return null;
        }
        return viewport.projectionMode() == ViewportDefinition.ProjectionMode.TOP_DOWN
                ? projectTopDown(viewport, point[0], point[1])
                : projectPerspective(viewport, point[0], point[1], point[2] * 3 + 6);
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
        int gMax = activeTerrainGridCells() - 1;
        int gridX = clampInt(worldX / ViewportDefinition.GRID_CELL_SIZE, 0, gMax);
        int gridY = clampInt(worldY / ViewportDefinition.GRID_CELL_SIZE, 0, gMax);
        return terrainPickAtCell(gridX, gridY);
    }

    private TerrainPick terrainPickAtCell(int gridX, int gridY) {
        int g = activeTerrainGridCells();
        int gMax = g - 1;
        int clampedX = clampInt(gridX, 0, gMax);
        int clampedY = clampInt(gridY, 0, gMax);
        int index = clampedX + clampedY * g;
        int altitude = currentDocument.getTerrain().sampleLegacyHeightWholeAt(clampedX, clampedY);
        int textureIndex = -1;
        byte[] clr = currentDocument.getTerrain().getClrData();
        if (clr != null && index * 2 + 1 < clr.length) {
            textureIndex = (Byte.toUnsignedInt(clr[index * 2]) | (Byte.toUnsignedInt(clr[index * 2 + 1]) << 8)) & 0x0FFF;
        }
        String textureName = textureIndex >= 0 && textureIndex < currentDocument.getTextures().size()
                ? Objects.toString(currentDocument.getTextures().get(textureIndex).getName(), "<unnamed>")
                : "<none>";
        String label = "Cell " + clampedX + "," + clampedY;
        String status = label + " height=" + altitude + " texture=" + textureName
                + (textureIndex >= 0 ? " (" + textureIndex + ")" : "");
        return new TerrainPick(
                clampedX,
                clampedY,
                clampedX * ViewportDefinition.GRID_CELL_SIZE + ViewportDefinition.GRID_CELL_SIZE / 2,
                clampedY * ViewportDefinition.GRID_CELL_SIZE + ViewportDefinition.GRID_CELL_SIZE / 2,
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
        int g = currentDocument != null ? currentDocument.terrainGridCells() : 256;
        int gMax = g - 1;
        if (raw != null && raw.length >= currentDocument.getTerrain().expectedRawDataBytes()) {
            double t = 32.0;
            double maxT = viewport.farClipWorld();
            double step = 48.0;
            while (t < maxT) {
                double wx = camX + rdx * t;
                double wy = camY + rdy * t;
                double wz = camZ + rdz * t;
                if (wx < 0 || wx >= activeTrackWorldExtent()
                        || wy < 0 || wy >= activeTrackWorldExtent()) {
                    break;
                }
                int gx = clampInt((int) Math.floor(wx / (double) ViewportDefinition.GRID_CELL_SIZE), 0, gMax);
                int gy = clampInt((int) Math.floor(wy / (double) ViewportDefinition.GRID_CELL_SIZE), 0, gMax);
                double groundZ = terrainRenderHeight(gx, gy);
                if (wz <= groundZ + 12.0) {
                    return new int[] {
                        clampInt((int) Math.round(wx), 0, activeTrackWorldExtent() - 1),
                        clampInt((int) Math.round(wy), 0, activeTrackWorldExtent() - 1)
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
        int worldX = clampInt((int) Math.round(camX + rdx * t0), 0, activeTrackWorldExtent() - 1);
        int worldY = clampInt((int) Math.round(camY + rdy * t0), 0, activeTrackWorldExtent() - 1);
        return new int[] { worldX, worldY };
    }

    private boolean selectGroundBoxAtCell(int gridX, int gridY) {
        SceneItem selected = sceneList.getSelectedValue();
        if (selected != null && selected.target() instanceof TrackDocument.TrackGroundBox selectedBox
                && containsGroundBoxCell(selectedBox, gridX, gridY)) {
            return true;
        }
        for (int i = 0; i < currentDocument.getGroundBoxes().size(); i++) {
            TrackDocument.TrackGroundBox box = currentDocument.getGroundBoxes().get(i);
            if (containsGroundBoxCell(box, gridX, gridY)) {
                selectSceneItemByKey("groundBox:" + i);
                return true;
            }
        }
        sceneList.clearSelection();
        updateInspector();
        return false;
    }

    private static boolean containsGroundBoxCell(TrackDocument.TrackGroundBox box, int gridX, int gridY) {
        return gridX >= box.getX() && gridX < box.getX() + box.getWidth()
                && gridY >= box.getY() && gridY < box.getY() + box.getHeight();
    }

    private int[][] projectPaintArea(
            ViewportDefinition viewport,
            int gridX,
            int gridY,
            int areaWidth,
            int areaHeight,
            boolean followTerrain) {
        int g = activeTerrainGridCells();
        int gMax = g - 1;
        int x0 = clampInt(gridX, 0, gMax) * ViewportDefinition.GRID_CELL_SIZE;
        int y0 = clampInt(gridY, 0, gMax) * ViewportDefinition.GRID_CELL_SIZE;
        int x1 = clampInt(gridX + areaWidth, 0, g) * ViewportDefinition.GRID_CELL_SIZE;
        int y1 = clampInt(gridY + areaHeight, 0, g) * ViewportDefinition.GRID_CELL_SIZE;
        int flatHeight = terrainRenderHeight(gridX, gridY);
        // Match SoftwareMapRenderer terrain quads: each cell corner uses the height sample at that
        // grid vertex (gx, gy), not the interior cell index — so a 1x1 brush gets four distinct Zs on slopes.
        int gxEast = Math.min(gMax, gridX + areaWidth);
        int gyNorth = Math.min(gMax, gridY + areaHeight);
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
        int g = activeTerrainGridCells();
        int gMax = g - 1;
        int x = clampInt(gridX, 0, gMax);
        int y = clampInt(gridY, 0, gMax);
        return currentDocument.getTerrain().sampleLegacyHeightWholeAt(x, y);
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

    private void copyTerrainArea() {
        if (currentDocument == null || lastTerrainPick == null) {
            return;
        }
        TerrainEditGrid editGrid = makeTerrainEditGrid();
        terrainAreaClipboardWidth = editGrid.width();
        terrainAreaClipboardHeight = editGrid.height();
        terrainAreaClipboard = new byte[terrainAreaClipboardWidth * terrainAreaClipboardHeight];
        int halfWidth = (terrainAreaClipboardWidth - 1) / 2;
        int halfHeight = (terrainAreaClipboardHeight - 1) / 2;
        for (int y = 0; y < terrainAreaClipboardHeight; y++) {
            for (int x = 0; x < terrainAreaClipboardWidth; x++) {
                int gx = lastTerrainPick.gridX() + x - halfWidth;
                int gy = lastTerrainPick.gridY() + y - halfHeight;
                terrainAreaClipboard[x + y * terrainAreaClipboardWidth] =
                        (byte) terrainHeight(gx, gy);
            }
        }
        statusLabel.setText("Copied terrain area " + terrainAreaClipboardWidth + "x" + terrainAreaClipboardHeight);
    }

    private void pasteTerrainArea() {
        if (currentDocument == null || lastTerrainPick == null || terrainAreaClipboard == null) {
            return;
        }
        ensureRawTerrain();
        int halfWidth = (terrainAreaClipboardWidth - 1) / 2;
        int halfHeight = (terrainAreaClipboardHeight - 1) / 2;
        int g = activeTerrainGridCells();
        int gMax = g - 1;
        var terrain = currentDocument.getTerrain();
        for (int y = 0; y < terrainAreaClipboardHeight; y++) {
            int gy = lastTerrainPick.gridY() + y - halfHeight;
            if (gy < 0 || gy > gMax) {
                continue;
            }
            for (int x = 0; x < terrainAreaClipboardWidth; x++) {
                int gx = lastTerrainPick.gridX() + x - halfWidth;
                if (gx < 0 || gx > gMax) {
                    continue;
                }
                terrain.writeHeightByte(
                        gx + gy * g,
                        Byte.toUnsignedInt(terrainAreaClipboard[x + y * terrainAreaClipboardWidth]));
            }
        }
        rerender();
        updateTerrainPreview();
        statusLabel.setText("Pasted terrain area");
    }

    private void showRaiseLowerTerrainDialog() {
        if (currentDocument == null) {
            return;
        }
        ensureRawTerrain();
        var terrain = currentDocument.getTerrain();
        int cells = terrain.rawCellCount();
        int min = 255;
        int max = 0;
        for (int i = 0; i < cells; i++) {
            int height = terrain.sampleHeightByte(i);
            min = Math.min(min, height);
            max = Math.max(max, height);
        }
        JSpinner increment = integerSpinner(0, -255, 255, 1);
        JTextField currentMin = new JTextField(Integer.toString(min));
        currentMin.setEditable(false);
        JTextField currentMax = new JTextField(Integer.toString(max));
        currentMax.setEditable(false);
        JCheckBox avoidClipping = new JCheckBox("Avoid Clipping", true);
        JPanel panel = new JPanel(new GridLayout(0, 2, 6, 6));
        panel.add(new JLabel("Altitude Increment"));
        panel.add(increment);
        panel.add(new JLabel("Current Minimum"));
        panel.add(currentMin);
        panel.add(new JLabel("Current Maximum"));
        panel.add(currentMax);
        panel.add(avoidClipping);
        panel.add(new JLabel(""));
        int result = JOptionPane.showConfirmDialog(
                this,
                panel,
                "Raise/Lower Terrain",
                JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE);
        if (result != JOptionPane.OK_OPTION) {
            return;
        }
        int delta = ((Number) increment.getValue()).intValue();
        if (avoidClipping.isSelected()) {
            if (min + delta < 0) {
                delta = -min;
            }
            if (max + delta > 255) {
                delta = 255 - max;
            }
        }
        for (int i = 0; i < cells; i++) {
            terrain.writeHeightByte(i, clampInt(terrain.sampleHeightByte(i) + delta, 0, 255));
        }
        rerender();
        updateTerrainPreview();
        statusLabel.setText("Raised terrain by " + delta);
    }

    private void copyTerrainAsBitmap() {
        if (currentDocument == null) {
            return;
        }
        ensureRawTerrain();
        int g = activeTerrainGridCells();
        var terrain = currentDocument.getTerrain();
        BufferedImage image = new BufferedImage(g, g, BufferedImage.TYPE_BYTE_GRAY);
        for (int y = 0; y < g; y++) {
            for (int x = 0; x < g; x++) {
                int height = terrain.sampleHeightByteAt(x, y);
                int rgb = 0xFF000000 | (height << 16) | (height << 8) | height;
                image.setRGB(x, y, rgb);
            }
        }
        Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new ImageTransferable(image), null);
        statusLabel.setText("Copied terrain as " + g + "x" + g + " bitmap");
    }

    private void pasteTerrainBitmap() {
        if (currentDocument == null) {
            return;
        }
        try {
            Clipboard clipboard = Toolkit.getDefaultToolkit().getSystemClipboard();
            if (!clipboard.isDataFlavorAvailable(DataFlavor.imageFlavor)) {
                showPlaceholder("Clipboard does not contain an image.");
                return;
            }
            java.awt.Image image = (java.awt.Image) clipboard.getData(DataFlavor.imageFlavor);
            int g = activeTerrainGridCells();
            BufferedImage source = new BufferedImage(g, g, BufferedImage.TYPE_INT_RGB);
            Graphics2D g2 = source.createGraphics();
            g2.drawImage(image, 0, 0, g, g, null);
            g2.dispose();
            ensureRawTerrain();
            var terrain = currentDocument.getTerrain();
            for (int y = 0; y < g; y++) {
                for (int x = 0; x < g; x++) {
                    int rgb = source.getRGB(x, y);
                    int gray = (((rgb >>> 16) & 0xFF) + ((rgb >>> 8) & 0xFF) + (rgb & 0xFF)) / 3;
                    terrain.writeHeightByte(x + y * g, gray);
                }
            }
            rerender();
            updateTerrainPreview();
            statusLabel.setText("Pasted terrain bitmap");
        } catch (UnsupportedFlavorException | IOException | IllegalStateException ex) {
            showPlaceholder("Unable to paste terrain bitmap.");
        }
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
        int g = activeTerrainGridCells();
        int gMax = g - 1;
        int x = clampInt(gridX, 0, gMax);
        int y = clampInt(gridY, 0, gMax);
        int offset = (x + y * g) * 2;
        return Byte.toUnsignedInt(clr[offset]) | (Byte.toUnsignedInt(clr[offset + 1]) << 8);
    }

    private void setTerrainTextureWord(int gridX, int gridY, int value) {
        byte[] clr = ensureClrData();
        int g = activeTerrainGridCells();
        int gMax = g - 1;
        if (gridX < 0 || gridX > gMax || gridY < 0 || gridY > gMax) {
            return;
        }
        int offset = (gridX + gridY * g) * 2;
        clr[offset] = (byte) (value & 0xFF);
        clr[offset + 1] = (byte) ((value >>> 8) & 0xFF);
    }

    private byte[] ensureClrData() {
        int clrBytes = activeTerrainGridCells() * activeTerrainGridCells() * 2;
        byte[] clr = currentDocument.getTerrain().getClrData();
        if (clr == null || clr.length < clrBytes) {
            clr = new byte[clrBytes];
            currentDocument.getTerrain().setClrData(clr);
        }
        return clr;
    }

    private void forEachPaintCell(int startX, int startY, int areaWidth, int areaHeight, CellConsumer consumer) {
        int gMax = activeTerrainGridCells() - 1;
        for (int y = 0; y < areaHeight; y++) {
            for (int x = 0; x < areaWidth; x++) {
                int gridX = startX + x;
                int gridY = startY + y;
                if (gridX >= 0 && gridX <= gMax && gridY >= 0 && gridY <= gMax) {
                    consumer.accept(gridX, gridY);
                }
            }
        }
    }

    private void updateTerrainToolControls() {
        boolean single = currentTerrainTool() == TerrainTool.SINGLE;
        terrainWidthSpinner.setEnabled(!single);
        terrainHeightSpinner.setEnabled(!single);
    }

    private TerrainTool currentTerrainTool() {
        ButtonModel model = terrainToolGroup.getSelection();
        if (model == null) {
            return TerrainTool.RAISE;
        }
        for (java.util.Enumeration<javax.swing.AbstractButton> buttons = terrainToolGroup.getElements(); buttons.hasMoreElements();) {
            javax.swing.AbstractButton button = buttons.nextElement();
            if (button.getModel() == model) {
                Object tool = button.getClientProperty("terrainTool");
                return tool instanceof TerrainTool terrainTool ? terrainTool : TerrainTool.RAISE;
            }
        }
        return TerrainTool.RAISE;
    }

    private void updateTerrainPreview() {
        if (currentDocument != null && currentEditorMode() == ViewportDefinition.EditorMode.TERRAIN) {
            TerrainPick pick = currentTerrainTool() == TerrainTool.SINGLE && singlePointTerrainPick != null
                    ? singlePointTerrainPick
                    : lastTerrainPick;
            if (pick != null) {
                updateTerrainPreview(createCurrentViewport(), pick);
            }
        }
    }

    private void updateTerrainPreview(ViewportDefinition viewport, TerrainPick pick) {
        TerrainEditGrid editGrid = makeTerrainEditGrid();
        TerrainTool tool = currentTerrainTool();
        if (tool == TerrainTool.SINGLE) {
            updateTerrainSinglePointPreview(viewport, pick);
            return;
        }
        int width = editGrid.width();
        int height = editGrid.height();
        int halfWidth = (width - 1) / 2;
        int halfHeight = (height - 1) / 2;
        java.util.ArrayList<int[]> lines = new java.util.ArrayList<>();
        int[][] resultHeights = new int[height][width];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int gx = pick.gridX() + x - halfWidth;
                int gy = pick.gridY() + y - halfHeight;
                int gMax = activeTerrainGridCells() - 1;
                if (gx < 0 || gx > gMax || gy < 0 || gy > gMax) {
                    continue;
                }
                resultHeights[y][x] = previewHeightForCell(gx, gy, x, y, editGrid);
            }
        }
        for (int y = 0; y <= height; y++) {
            for (int x = 0; x < width; x++) {
                addTerrainPreviewLine(
                        viewport,
                        lines,
                        pick.gridX() + x - halfWidth,
                        pick.gridY() + y - halfHeight,
                        pick.gridX() + x + 1 - halfWidth,
                        pick.gridY() + y - halfHeight,
                        resultHeights);
            }
        }
        for (int x = 0; x <= width; x++) {
            for (int y = 0; y < height; y++) {
                addTerrainPreviewLine(
                        viewport,
                        lines,
                        pick.gridX() + x - halfWidth,
                        pick.gridY() + y - halfHeight,
                        pick.gridX() + x - halfWidth,
                        pick.gridY() + y + 1 - halfHeight,
                        resultHeights);
            }
        }
        int labelCount = tool == TerrainTool.BUMPS || tool == TerrainTool.SMOOTH ? 1 : 2;
        int[] labelX = new int[labelCount];
        int[] labelY = new int[labelCount];
        String[] labelText = new String[labelCount];
        Color[] labelColor = new Color[labelCount];
        int[] projected = projectTerrainPreviewPoint(viewport, pick.gridX(), pick.gridY(), terrainRenderHeight(pick.gridX(), pick.gridY()));
        if (projected != null) {
            labelX[0] = projected[0];
            labelY[0] = projected[1];
        }
        labelText[0] = Integer.toString(terrainHeight(pick.gridX(), pick.gridY()));
        labelColor[0] = new Color(185, 185, 185);
        if (labelCount > 1) {
            int result = previewHeightForCell(pick.gridX(), pick.gridY(), halfWidth, halfHeight, editGrid);
            int[] resultProjected = projectTerrainPreviewPoint(viewport, pick.gridX(), pick.gridY(), result * 3);
            if (resultProjected != null) {
                labelX[1] = resultProjected[0];
                labelY[1] = resultProjected[1];
            }
            labelText[1] = Integer.toString(result);
            labelColor[1] = Color.WHITE;
        }
        int[] x1 = new int[lines.size()];
        int[] y1 = new int[lines.size()];
        int[] x2 = new int[lines.size()];
        int[] y2 = new int[lines.size()];
        for (int i = 0; i < lines.size(); i++) {
            int[] line = lines.get(i);
            x1[i] = line[0];
            y1[i] = line[1];
            x2[i] = line[2];
            y2[i] = line[3];
        }
        viewportPanel.setTerrainEditOverlay(x1, y1, x2, y2, labelX, labelY, labelText, labelColor);
    }

    private void updateTerrainSinglePointPreview(ViewportDefinition viewport, TerrainPick pick) {
        int[] projected = projectTerrainPreviewPoint(
                viewport,
                pick.gridX(),
                pick.gridY(),
                terrainRenderHeight(pick.gridX(), pick.gridY()));
        if (projected == null) {
            viewportPanel.setTerrainEditOverlay(null, null, null, null, null, null, null, null);
            return;
        }
        viewportPanel.setTerrainEditOverlay(
                new int[0],
                new int[0],
                new int[0],
                new int[0],
                new int[] { projected[0] },
                new int[] { projected[1] },
                new String[] { Integer.toString(terrainHeight(pick.gridX(), pick.gridY())) },
                new Color[] { new Color(185, 185, 185) });
    }

    private void addTerrainPreviewLine(
            ViewportDefinition viewport,
            java.util.List<int[]> lines,
            int gridX1,
            int gridY1,
            int gridX2,
            int gridY2,
            int[][] resultHeights) {
        int gMax = activeTerrainGridCells() - 1;
        int[] a = projectTerrainPreviewPoint(
                viewport,
                clampInt(gridX1, 0, gMax),
                clampInt(gridY1, 0, gMax),
                previewVertexHeight(gridX1, gridY1, resultHeights) * 3);
        int[] b = projectTerrainPreviewPoint(
                viewport,
                clampInt(gridX2, 0, gMax),
                clampInt(gridY2, 0, gMax),
                previewVertexHeight(gridX2, gridY2, resultHeights) * 3);
        addPreviewLine(lines, a, b);
    }

    private int previewVertexHeight(int gridX, int gridY, int[][] resultHeights) {
        int total = 0;
        int samples = 0;
        int height = resultHeights.length;
        int width = height > 0 ? resultHeights[0].length : 0;
        for (int dy = -1; dy <= 0; dy++) {
            int y = gridY - (lastTerrainPick.gridY() - (height - 1) / 2) + dy;
            if (y < 0 || y >= height) {
                continue;
            }
            for (int dx = -1; dx <= 0; dx++) {
                int x = gridX - (lastTerrainPick.gridX() - (width - 1) / 2) + dx;
                if (x < 0 || x >= width) {
                    continue;
                }
                total += resultHeights[y][x];
                samples++;
            }
        }
        if (samples > 0) {
            return Math.round(total / (float) samples);
        }
        return terrainHeight(gridX, gridY);
    }

    private void addPreviewLine(java.util.List<int[]> lines, int[] a, int[] b) {
        if (a != null && b != null) {
            lines.add(new int[] { a[0], a[1], b[0], b[1] });
        }
    }

    private int[] projectTerrainPreviewPoint(ViewportDefinition viewport, int gridX, int gridY, int z) {
        return projectTerrainPreviewWorld(
                viewport,
                gridX * ViewportDefinition.GRID_CELL_SIZE + ViewportDefinition.GRID_CELL_SIZE / 2,
                gridY * ViewportDefinition.GRID_CELL_SIZE + ViewportDefinition.GRID_CELL_SIZE / 2,
                z);
    }

    private int[] projectTerrainPreviewWorld(ViewportDefinition viewport, int worldX, int worldY, int z) {
        return viewport.projectionMode() == ViewportDefinition.ProjectionMode.TOP_DOWN
                ? projectTopDown(viewport, worldX, worldY)
                : projectPerspective(viewport, worldX, worldY, z + 6);
    }

    private int previewHeightForCell(int gridX, int gridY, int editX, int editY, TerrainEditGrid editGrid) {
        TerrainTool tool = currentTerrainTool();
        int current = terrainHeight(gridX, gridY);
        if (tool == TerrainTool.SMOOTH) {
            return smoothTerrainHeight(gridX, gridY);
        }
        if (tool == TerrainTool.PLANE) {
            return clampInt(terrainAltitude(), 0, 255);
        }
        if (tool == TerrainTool.SINGLE) {
            return clampInt(current + terrainAltitude(), 0, 255);
        }
        return clampInt(current + editGrid.valueAt(editX, editY), 2, 255);
    }

    private void applyTerrainToolAtPick(TerrainPick pick) {
        if (currentTerrainTool() == TerrainTool.SINGLE) {
            return;
        }
        ensureRawTerrain();
        TerrainEditGrid editGrid = makeTerrainEditGrid();
        int halfWidth = (editGrid.width() - 1) / 2;
        int halfHeight = (editGrid.height() - 1) / 2;
        int g = activeTerrainGridCells();
        int gMax = g - 1;
        var terrain = currentDocument.getTerrain();
        for (int y = 0; y < editGrid.height(); y++) {
            int gy = pick.gridY() + y - halfHeight;
            if (gy < 0 || gy > gMax) {
                continue;
            }
            for (int x = 0; x < editGrid.width(); x++) {
                int gx = pick.gridX() + x - halfWidth;
                if (gx < 0 || gx > gMax) {
                    continue;
                }
                int cellIndex = gx + gy * g;
                int next = previewHeightForCell(gx, gy, x, y, editGrid);
                terrain.writeHeightByte(cellIndex, next);
            }
        }
        rerender();
        updateTerrainPreview();
        statusLabel.setText("Applied " + currentTerrainTool().label() + " terrain tool");
    }

    private void applySinglePointTerrainEdit(int direction) {
        if (currentDocument == null || currentTerrainTool() != TerrainTool.SINGLE) {
            return;
        }
        if (singlePointTerrainPick == null) {
            statusLabel.setText("Click a terrain point first, then press S/X to raise/lower");
            return;
        }
        ensureRawTerrain();
        int g = activeTerrainGridCells();
        int cellIndex = singlePointTerrainPick.gridX() + singlePointTerrainPick.gridY() * g;
        int delta = Math.max(1, Math.abs(terrainAltitude())) * direction;
        var terrain = currentDocument.getTerrain();
        terrain.writeHeightByte(
                cellIndex,
                clampInt(terrain.sampleHeightByte(cellIndex) + delta, 0, 255));
        singlePointTerrainPick = terrainPickAtCell(singlePointTerrainPick.gridX(), singlePointTerrainPick.gridY());
        lastTerrainPick = singlePointTerrainPick;
        rerender();
        updateTerrainPreview();
        statusLabel.setText(singlePointTerrainPick.status());
    }

    private TerrainEditGrid makeTerrainEditGrid() {
        TerrainTool tool = currentTerrainTool();
        if (tool == TerrainTool.SINGLE) {
            return new TerrainEditGrid(1, 1, new int[] { terrainAltitude() });
        }
        int sourceWidth = terrainToolWidth();
        int sourceHeight = terrainToolHeight();
        double arg = Math.PI * terrainOrientationSlider.getValue() / 4.0;
        double sinArg = 10.0 * Math.sin(arg);
        double cosArg = 10.0 * Math.cos(arg);
        int width = Math.min(24, (int) ((Math.abs(cosArg * sourceWidth) + Math.abs(sinArg * sourceHeight)) / 10.0));
        int height = Math.min(24, (int) ((Math.abs(sinArg * sourceWidth) + Math.abs(cosArg * sourceHeight)) / 10.0));
        width = Math.max(1, width);
        height = Math.max(1, height);
        int[] values = new int[width * height];
        int halfWidth = (width - 1) / 2;
        int halfHeight = (height - 1) / 2;
        int sourceHalfWidth = Math.max(1, (sourceWidth - 1) / 2);
        int sourceHalfHeight = Math.max(1, (sourceHeight - 1) / 2);
        int altitude = terrainAltitude();
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                double roti = cosArg * (x - halfWidth) - sinArg * (y - halfHeight);
                double rotj = sinArg * (x - halfWidth) + cosArg * (y - halfHeight);
                int ii = roundLegacy(roti);
                int jj = roundLegacy(rotj);
                int absI = Math.abs(ii);
                int absJ = Math.abs(jj);
                double value = switch (tool) {
                    case RAISE -> altitude;
                    case HILL -> Math.signum(altitude == 0 ? 1 : altitude)
                            * Math.sqrt(bell(altitude, absI, sourceHalfWidth, 0.09)
                            * bell(altitude, absJ, sourceHalfHeight, 0.09));
                    case SLOPE -> Math.max(0.0, (0.1 * altitude * (10.0 * sourceHalfWidth + roti)) / sourceWidth);
                    case MOUND -> bell(altitude, absI, sourceHalfWidth, 0.06);
                    case BUMPS -> altitude * ((x * 73 + y * 151 + 41) & 255) / 255.0;
                    case SMOOTH, PLANE, SINGLE -> 0.0;
                };
                if (absI > 10 * (sourceHalfWidth + 1) || absJ > 10 * (sourceHalfHeight + 1)) {
                    value = 0.0;
                }
                if (tool != TerrainTool.RAISE && tool != TerrainTool.SMOOTH && tool != TerrainTool.SINGLE) {
                    value = applyTerrainCurvature(value, altitude);
                }
                values[x + y * width] = roundLegacy(value);
            }
        }
        return new TerrainEditGrid(width, height, values);
    }

    private double bell(int altitude, int distance, int halfSize, double scale) {
        return altitude * Math.exp(-scale * (distance * distance) / (double) Math.max(1, halfSize * halfSize));
    }

    private double applyTerrainCurvature(double value, int altitude) {
        if (terrainCurvatureSlider.getValue() == 3 || altitude == 0 || value == 0.0) {
            return value;
        }
        double power = switch (terrainCurvatureSlider.getValue()) {
            case 0 -> 0.2;
            case 1 -> 0.5;
            case 2 -> 0.75;
            case 4 -> 1.4;
            case 5 -> 2.0;
            case 6 -> 3.0;
            default -> 1.0;
        };
        double normalized = value / altitude;
        if (normalized < 0.0) {
            return value;
        }
        return altitude * Math.pow(normalized, power);
    }

    private int smoothTerrainHeight(int gridX, int gridY) {
        int g = activeTerrainGridCells();
        if (gridX < 1 || gridX > g - 2 || gridY < 1 || gridY > g - 2) {
            return terrainHeight(gridX, gridY);
        }
        return (terrainHeight(gridX, gridY + 1)
                + terrainHeight(gridX, gridY - 1)
                + terrainHeight(gridX + 1, gridY)
                + terrainHeight(gridX - 1, gridY)) / 4;
    }

    private int terrainToolWidth() {
        return ((Number) terrainWidthSpinner.getValue()).intValue();
    }

    private int terrainToolHeight() {
        return ((Number) terrainHeightSpinner.getValue()).intValue();
    }

    private int terrainAltitude() {
        return ((Number) terrainAltitudeSpinner.getValue()).intValue();
    }

    private static int roundLegacy(double value) {
        return value < 0.0 ? (int) (value - 0.499) : (int) (value + 0.499);
    }

    private byte[] ensureRawTerrain() {
        int cells = activeTerrainGridCells() * activeTerrainGridCells();
        int bpc = currentDocument.getTerrain().getRawBytesPerCell();
        int need = cells * bpc;
        byte[] raw = currentDocument.getTerrain().getRawData();
        if (raw == null || raw.length < need) {
            raw = new byte[need];
            currentDocument.getTerrain().setRawData(raw);
            TrackDocument.TrackTerrain.applyBlobInference(
                    currentDocument.getTerrain(),
                    currentDocument.getTerrain().getClrData(),
                    currentDocument.getTerrain().getLteData());
        }
        return raw;
    }

    private void addCourseSegmentFromContextPick(TerrainPick pick) {
        TrackDocument.TrackCourse course = activeCourseForEditing();
        TrackDocument.TrackCourseSegment segment = new TrackDocument.TrackCourseSegment();
        int startX = pick.worldX();
        int startY = pick.worldY();
        int endX = clampInt(startX + ViewportDefinition.GRID_CELL_SIZE * 2, 0, activeTrackWorldExtent() - 1);
        int endY = startY;
        segment.setStart(new int[] { startX, startY, pick.altitude() });
        segment.setEnd(new int[] { endX, endY, terrainHeight(endX / ViewportDefinition.GRID_CELL_SIZE, endY / ViewportDefinition.GRID_CELL_SIZE) });
        segment.setSpeedLimit(60);
        segment.setTrackWidth(6);
        course.getSegments().add(segment);
        selectedCourseEditSegmentIndex = course.getSegments().size() - 1;
        rebuildCoursePanel();
        rerender();
        hoveredCourseEndpoint = new CourseEndpointPick(
                selectedCourseIndex,
                selectedCourseEditSegmentIndex,
                RenderViewportPanel.CourseEditHandle.END,
                0);
        refreshCourseEditOverlay(hoveredCourseEndpoint);
        statusLabel.setText("Inserted course segment at " + pick.label() + "; drag either endpoint to place it");
    }

    private void insertCourseSegmentAtLastPick() {
        if (lastTerrainPick == null) {
            showPlaceholder("Right-click a terrain cell to insert a course segment.");
            return;
        }
        addCourseSegmentFromContextPick(lastTerrainPick);
    }

    private void deleteCourseSegment(CourseSegmentPick pick) {
        if (pick == null) {
            return;
        }
        TrackDocument.TrackCourse course = courseForReading(pick.courseIndex());
        if (course == null) {
            return;
        }
        if (pick.segmentIndex() < 0 || pick.segmentIndex() >= course.getSegments().size()) {
            return;
        }
        course.getSegments().remove(pick.segmentIndex());
        hoveredCourseEndpoint = null;
        draggingCourseEndpoint = null;
        selectedCourseEditSegmentIndex = -1;
        viewportPanel.setCourseEditOverlay(null, null, null, null, null, null);
        rebuildCoursePanel();
        rerender();
        statusLabel.setText("Deleted segment " + (pick.segmentIndex() + 1) + " from course " + courseLabel(pick.courseIndex()));
    }

    private void reverseCourseSegment(CourseSegmentPick pick) {
        if (pick == null) {
            return;
        }
        TrackDocument.TrackCourseSegment segment = segmentFromPick(pick);
        if (segment == null) {
            return;
        }
        int[] start = segment.getStart();
        segment.setStart(segment.getEnd());
        segment.setEnd(start);
        rerender();
        statusLabel.setText("Reversed segment " + (pick.segmentIndex() + 1) + " in course " + courseLabel(pick.courseIndex()));
    }

    private void editCourseSegmentSpeedLimit(CourseSegmentPick pick) {
        TrackDocument.TrackCourseSegment segment = segmentFromPick(pick);
        if (segment == null) {
            return;
        }
        JSpinner speedSpinner = integerSpinner(segment.getSpeedLimit(), 0, 255, 1);
        int result = JOptionPane.showConfirmDialog(
                this,
                speedSpinner,
                "Speed Limit",
                JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE);
        if (result != JOptionPane.OK_OPTION) {
            return;
        }
        segment.setSpeedLimit(((Number) speedSpinner.getValue()).intValue());
        rerender();
        statusLabel.setText("Set speed limit for segment " + (pick.segmentIndex() + 1));
    }

    private void deleteAllSegmentsFromSelectedCourse() {
        TrackDocument.TrackCourse course = activeCourseForEditing();
        int removed = course.getSegments().size();
        if (removed == 0) {
            return;
        }
        course.getSegments().clear();
        hoveredCourseEndpoint = null;
        draggingCourseEndpoint = null;
        selectedCourseEditSegmentIndex = -1;
        viewportPanel.setCourseEditOverlay(null, null, null, null, null, null);
        rebuildCoursePanel();
        rerender();
        statusLabel.setText("Deleted " + removed + " segment(s) from course " + courseLabel(selectedCourseIndex));
    }

    private void generateSelectedCourseFromMain() {
        if (currentDocument == null || selectedCourseIndex <= 0) {
            return;
        }
        TrackDocument.TrackCourse main = currentDocument.getPrimaryCourse();
        TrackDocument.TrackCourse target = activeCourseForEditing();
        target.getSegments().clear();
        for (TrackDocument.TrackCourseSegment segment : main.getSegments()) {
            target.getSegments().add(copyCourseSegment(segment));
        }
        hoveredCourseEndpoint = null;
        draggingCourseEndpoint = null;
        selectedCourseEditSegmentIndex = target.getSegments().isEmpty() ? -1 : 0;
        viewportPanel.setCourseEditOverlay(null, null, null, null, null, null);
        rebuildCoursePanel();
        rerender();
        statusLabel.setText("Generated course " + selectedCourseIndex + " from main");
    }

    private TrackDocument.TrackCourse activeCourseForEditing() {
        return courseForEditing(selectedCourseIndex);
    }

    private TrackDocument.TrackCourse courseForEditing(int courseIndex) {
        return courseForIndex(courseIndex, true);
    }

    private TrackDocument.TrackCourse courseForReading(int courseIndex) {
        return courseForIndex(courseIndex, false);
    }

    private TrackDocument.TrackCourse courseForIndex(int courseIndex, boolean create) {
        if (courseIndex <= 0) {
            return currentDocument.getPrimaryCourse();
        }
        int extIndex = courseIndex - 1;
        if (!create && currentDocument.getExtendedCourses().size() <= extIndex) {
            return null;
        }
        while (currentDocument.getExtendedCourses().size() <= extIndex) {
            currentDocument.getExtendedCourses().add(new TrackDocument.TrackCourse());
        }
        return currentDocument.getExtendedCourses().get(extIndex);
    }

    private TrackDocument.TrackCourseSegment segmentFromPick(CourseSegmentPick pick) {
        if (pick == null) {
            return null;
        }
        TrackDocument.TrackCourse course = courseForReading(pick.courseIndex());
        if (course == null) {
            return null;
        }
        if (pick.segmentIndex() < 0 || pick.segmentIndex() >= course.getSegments().size()) {
            return null;
        }
        return course.getSegments().get(pick.segmentIndex());
    }

    private TrackDocument.TrackCourseSegment segmentFromEndpointPick(CourseEndpointPick pick) {
        if (pick == null) {
            return null;
        }
        return segmentFromCourseIndex(pick.courseIndex(), pick.segmentIndex());
    }

    private TrackDocument.TrackCourseSegment segmentFromCourseIndex(int courseIndex, int segmentIndex) {
        TrackDocument.TrackCourse course = courseForReading(courseIndex);
        if (course == null || segmentIndex < 0 || segmentIndex >= course.getSegments().size()) {
            return null;
        }
        return course.getSegments().get(segmentIndex);
    }

    private static String endpointLabel(RenderViewportPanel.CourseEditHandle handle) {
        return handle == RenderViewportPanel.CourseEditHandle.START ? "start" : "end";
    }

    private static TrackDocument.TrackCourseSegment copyCourseSegment(TrackDocument.TrackCourseSegment source) {
        TrackDocument.TrackCourseSegment copy = new TrackDocument.TrackCourseSegment();
        copy.setStart(source.getStart().clone());
        copy.setEnd(source.getEnd().clone());
        copy.setSpeedLimit(source.getSpeedLimit());
        copy.setTrackWidth(source.getTrackWidth());
        return copy;
    }

    private static String courseLabel(int courseIndex) {
        return courseIndex <= 0 ? "Main (0)" : Integer.toString(courseIndex);
    }

    private void applyPickOverlay(ViewportDefinition viewport) {
        if (currentPickOverlay == null) {
            viewportPanel.setSelectionOverlay(null, null, null);
        } else if (lastTerrainPick != null && currentPickOverlay.label() != null
                && currentPickOverlay.label().startsWith("Cell ")) {
            int[] projected = viewport.projectionMode() == ViewportDefinition.ProjectionMode.TOP_DOWN
                    ? projectTopDown(viewport, lastTerrainPick.worldX(), lastTerrainPick.worldY())
                    : projectPerspective(
                            viewport,
                            lastTerrainPick.worldX(),
                            lastTerrainPick.worldY(),
                            lastTerrainPick.altitude() * 3 + 6);
            if (projected == null) {
                viewportPanel.setSelectionOverlay(null, null, null);
            } else {
                viewportPanel.setSelectionOverlay(projected[0], projected[1], currentPickOverlay.label());
            }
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
            RenderFrame frame;
            synchronized (renderer) {
                frame = renderer.render(currentDocument, viewport);
            }
            viewportPanel.setFrame(frame);
            miniMapPanel.setFrame(createMiniMapFrame());
            updateMiniMapMarker();
            viewportPanel.setCellOverlay(null, null, null, null);
            applyPickOverlay(viewport);
            if (currentEditorMode() == ViewportDefinition.EditorMode.COURSE) {
                refreshCourseEditOverlay(hoveredCourseEndpoint);
            } else {
                viewportPanel.setCourseEditOverlay(null, null, null, null, null, null);
            }
            updateCameraLocationLabel();
            statusLabel.setText("Viewport updated");
        } catch (Exception ex) {
            String detail = ex.getMessage();
            statusLabel.setText(
                    detail == null || detail.isBlank()
                            ? "Render failed: " + ex.getClass().getSimpleName()
                            : "Render failed: " + detail);
            ex.printStackTrace();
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

    /**
     * Perspective {@link ViewportDefinition#farClipWorld()} is compared to camera-space forward depth in
     * {@link com.mtm2.jtraxx.render.software.SoftwareMapRenderer}; it must exceed typical distance to terrain
     * corners when world Z reaches {@code legacyHeight × 3} (CPR 16-bit heightfields).
     */
    private int computePerspectiveFarClipWorld() {
        int gridFar = Math.max(1024, visibleGridSlider.getValue() * ViewportDefinition.GRID_CELL_SIZE);
        if (currentDocument == null) {
            return Math.max(gridFar, ViewportDefinition.TRACK_WORLD_SIZE);
        }
        int extent = currentDocument.trackWorldExtent();
        float maxElev =
                currentDocument.getTerrain().getRawLegacyWholeMax() * 3.0f; // SoftwareMapRenderer.ALTITUDE_SCALE
        int camZ = ((Number) cameraZSpinner.getValue()).intValue();
        double reach = Math.hypot(extent, maxElev) + Math.abs(camZ) + 4096.0;
        return Math.max(gridFar, (int) Math.ceil(reach));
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
                    displayGamma,
                    flightTerrainTextureRotationQuarterTurns);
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
                computePerspectiveFarClipWorld(),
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
                displayGamma,
                flightTerrainTextureRotationQuarterTurns);
    }

    private RenderFrame createMiniMapFrame() {
        int width = 180;
        int height = 180;
        int[] pixels = new int[width * height];
        int waterLevel = currentDocument.getWaterLevel();
        int g = activeTerrainGridCells();
        int gMax = g - 1;
        var terrain = currentDocument.getTerrain();
        for (int y = 0; y < height; y++) {
            int gy = gMax - Math.min(gMax, Math.max(0, Math.round((y / (float) Math.max(1, height - 1)) * gMax)));
            for (int x = 0; x < width; x++) {
                int gx = Math.min(gMax, Math.max(0, Math.round((x / (float) Math.max(1, width - 1)) * gMax)));
                int altitude = terrain.sampleHeightByteAt(gx, gy);
                int legacyZ = terrain.sampleLegacyHeightWholeAt(gx, gy);
                int shade = 48 + Math.round((altitude / 255.0f) * 192.0f);
                int color = 0xFF000000 | (shade << 16) | (shade << 8) | shade;
                if (showWaterCheckBox.isSelected() && legacyZ <= waterLevel && waterLevel > 0) {
                    if (waterRenderStyle == ViewportDefinition.WaterRenderStyle.FLAT_BLUE_GRID) {
                        // One terrain column/row per 64 world units — draw ~1px lines near cell boundaries in map space.
                        double gxF = (x / (double) Math.max(1, width - 1)) * gMax;
                        double gyF = ((height - 1 - y) / (double) Math.max(1, height - 1)) * gMax;
                        double pxGx = gMax / (double) Math.max(1, width - 1);
                        double pxGy = gMax / (double) Math.max(1, height - 1);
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
                            int green = Math.round(bg * (1 - t) + lg * t);
                            int b = Math.round(bb * (1 - t) + lb * t);
                            color = (a << 24) | (r << 16) | (green << 8) | b;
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
        int frameX = Math.round(
                (((Number) cameraXSpinner.getValue()).intValue() / (float) activeTrackWorldExtent()) * MINIMAP_FRAME_EXTENT);
        int frameY = MINIMAP_FRAME_EXTENT
                - Math.round(
                        (((Number) cameraYSpinner.getValue()).intValue() / (float) activeTrackWorldExtent())
                                * MINIMAP_FRAME_EXTENT);
        miniMapPanel.setDirectionOverlay(frameX, frameY, ((Number) yawSpinner.getValue()).doubleValue(), new Color(0, 220, 0));
    }

    private void handleMiniMapDoubleClick(int frameX, int frameY) {
        if (currentDocument == null) {
            return;
        }
        int extent = activeTrackWorldExtent();
        if (extent <= 0) {
            return;
        }
        int worldX = clampInt(
                Math.round(frameX / (float) MINIMAP_FRAME_EXTENT * extent), 0, extent);
        int worldY = clampInt(
                Math.round((MINIMAP_FRAME_EXTENT - frameY) / (float) MINIMAP_FRAME_EXTENT * extent),
                0,
                extent);
        updateCameraControls(() -> {
            cameraXSpinner.setValue(worldX);
            cameraYSpinner.setValue(worldY);
        });
        updateMiniMapMarker();
        updateCameraLocationLabel();
        rerender();
        refocusViewportLater();
    }

    private void updateCameraLocationLabel() {
        int g = activeTerrainGridCells();
        int x = clampInt(Math.round(((Number) cameraXSpinner.getValue()).intValue() / 64.0f), 0, g);
        int y = clampInt(Math.round(((Number) cameraYSpinner.getValue()).intValue() / 64.0f), 0, g);
        int z = clampInt(Math.round((((Number) cameraZSpinner.getValue()).intValue() / 8192.0f) * 768.0f), 0, 768);
        StringBuilder sb = new StringBuilder();
        sb.append("X ").append(x).append("  Y ").append(y).append("  Z ").append(z);
        if (currentDocument != null) {
            TrackDocument.TrackOrigin o = currentDocument.getTrackOrigin();
            if (o == TrackDocument.TrackOrigin.TERMINAL_VELOCITY
                    || o == TrackDocument.TrackOrigin.FURY3
                    || o == TrackDocument.TrackOrigin.HELLBENDER) {
                sb.append("  |  Flight tex rot +")
                        .append(flightTerrainTextureRotationQuarterTurns)
                        .append("/4");
            }
        }
        cameraLocationLabel.setText(sb.toString());
    }

    private BufferedImage toImage(RenderFrame frame) {
        BufferedImage image = new BufferedImage(frame.width(), frame.height(), BufferedImage.TYPE_INT_ARGB);
        image.setRGB(0, 0, frame.width(), frame.height(), frame.argbPixels(), 0, frame.width());
        return image;
    }

    private void showPlaceholder(String message) {
        JOptionPane.showMessageDialog(this, message, "JTraxx", JOptionPane.INFORMATION_MESSAGE);
    }

    private void applyLoadedTrack(Path path, TrackLoadResult result, int trackIndex) {
        currentDocument = result.document();
        currentSource = path;
        currentTrackIndex = trackIndex;
        selectedCourseIndex = 0;
        TrackDocument.TrackOrigin origin = result.document().getTrackOrigin();
        flightTerrainTextureRotationQuarterTurns =
                (origin == TrackDocument.TrackOrigin.TERMINAL_VELOCITY
                                || origin == TrackDocument.TrackOrigin.FURY3)
                        ? 3
                        : 0;
        refreshCameraSpinnerBoundsToMatchTrack();
        resetCameraToTrack();
        updateCameraLocationLabel();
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
            selectedCourseIndex = clampInt(selectedCourseIndex, 0, COURSE_COUNT - 1);
            for (int i = 0; i < COURSE_COUNT; i++) {
                addCourseRadioButton(courseLabel(i), i);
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
            hoveredCourseEndpoint = null;
            draggingCourseEndpoint = null;
            selectedCourseEditSegmentIndex = -1;
            viewportPanel.setCourseEditOverlay(null, null, null, null, null, null);
            rerender();
            refocusViewportLater();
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
                    "Background",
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

        for (int i = 0; i < currentDocument.getRaceTrackSurfaces().size(); i++) {
            TrackDocument.RaceTrackSurface surface = currentDocument.getRaceTrackSurfaces().get(i);
            float[] anchor = surface.getAnchor();
            int[] focus = TrackDocument.legacyWorldTripletFromFloats(anchor[0], anchor[1], anchor[2]);
            int segN = surface.getSegmentTypes() != null ? surface.getSegmentTypes().length : 0;
            int ptN = surface.getPoints() != null ? surface.getPoints().length : 0;
            sceneListModel.addElement(new SceneItem(
                    "raceTrack:" + i,
                    "Road",
                    "CPR road #" + i,
                    "curveFlag=" + surface.getCurveFlag() + ", segments=" + segN + ", points=" + ptN,
                    new int[] { focus[0], focus[1], focus[2] },
                    surface));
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
        rebuildPropertiesEditor(selected);
        updateGroundBoxToolPanelFromSelection();
        if (selected == null) {
            focusSelectionButton.setEnabled(false);
            return;
        }
        focusSelectionButton.setEnabled(true);
    }

    private void focusSelectedSceneItem() {
        SceneItem selected = sceneList.getSelectedValue();
        if (selected == null) {
            return;
        }

        switchEditorModeForSceneItem(selected);
        if (selected.focusPosition() == null) {
            statusLabel.setText("Selected " + selected.title());
            viewportPanel.requestFocusInWindow();
            rerender();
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
            cameraXSpinner.setValue(clampInt(targetCameraX, 0, activeTrackWorldExtent()));
            cameraYSpinner.setValue(clampInt(targetCameraY, 0, activeTrackWorldExtent()));
            cameraZSpinner.setValue(clampInt(position[2] + Math.max(192, orbitDistance / 2), 64, 8192));
        }
        statusLabel.setText("Focused " + selected.title());
        viewportPanel.requestFocusInWindow();
        rerender();
    }

    private void switchEditorModeForSceneItem(SceneItem selected) {
        if ("backdrop".equals(selected.key())
                || selected.target() instanceof TrackDocument.TrackBox
                || selected.target() instanceof TrackDocument.RaceTrackSurface) {
            objectsModeButton.setSelected(true);
        } else if (selected.target() instanceof TrackDocument.TrackGroundBox) {
            groundBoxesModeButton.setSelected(true);
        } else if (selected.target() instanceof TrackDocument.TrackTruck) {
            courseModeButton.setSelected(true);
        }
        updateModePanelsVisibility();
    }

    private void rebuildPropertiesEditor(SceneItem selected) {
        propertiesEditorPanel.removeAll();
        if (selected == null) {
            showNoEditableProperties("No scene item selected.");
            return;
        }

        propertiesEditorPanel.add(buildSceneSummaryPanel(selected), BorderLayout.CENTER);
        propertiesEditorPanel.revalidate();
        propertiesEditorPanel.repaint();
    }

    private JPanel buildSceneSummaryPanel(SceneItem selected) {
        JPanel panel = new JPanel(new BorderLayout());
        JTextArea summary = new JTextArea(sceneSummaryText(selected));
        summary.setEditable(false);
        summary.setLineWrap(true);
        summary.setWrapStyleWord(true);
        summary.setOpaque(false);
        summary.setFocusable(false);
        panel.add(summary, BorderLayout.CENTER);
        return panel;
    }

    private String sceneSummaryText(SceneItem selected) {
        StringBuilder sb = new StringBuilder();
        sb.append(selected.type()).append(System.lineSeparator());
        sb.append(selected.title()).append(System.lineSeparator());
        if (selected.summary() != null && !selected.summary().isBlank()) {
            sb.append(selected.summary()).append(System.lineSeparator());
        }
        int[] focus = selected.focusPosition();
        if (focus != null) {
            sb.append(formatPosition(focus));
        }
        return sb.toString();
    }

    private JPanel buildBoxPropertiesPanel(SceneItem selected, TrackDocument.TrackBox box) {
        JPanel panel = new JPanel(new BorderLayout(0, 6));
        JPanel form = new JPanel(new GridLayout(0, 2, 6, 6));
        JTextField modelNameField = new JTextField(Objects.toString(box.getModelName(), ""));
        JSpinner xSpinner = integerSpinner(box.getPosition()[0], 0, activeTrackWorldExtent(), 16);
        JSpinner ySpinner = integerSpinner(box.getPosition()[1], 0, activeTrackWorldExtent(), 16);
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
            refocusViewportLater();
        });
        panel.add(apply, BorderLayout.SOUTH);
        return panel;
    }

    private JPanel buildTruckPropertiesPanel(SceneItem selected, TrackDocument.TrackTruck truck) {
        JPanel panel = new JPanel(new BorderLayout(0, 6));
        JPanel form = new JPanel(new GridLayout(0, 2, 6, 6));
        JTextField nameField = new JTextField(Objects.toString(truck.getName(), ""));
        JSpinner xSpinner = integerSpinner(truck.getPosition()[0], 0, activeTrackWorldExtent(), 16);
        JSpinner ySpinner = integerSpinner(truck.getPosition()[1], 0, activeTrackWorldExtent(), 16);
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
            refocusViewportLater();
        });
        panel.add(apply, BorderLayout.SOUTH);
        return panel;
    }

    private JPanel buildGroundBoxPropertiesPanel(SceneItem selected, TrackDocument.TrackGroundBox groundBox) {
        JPanel panel = new JPanel(new BorderLayout(0, 6));
        JPanel form = new JPanel(new GridLayout(0, 2, 6, 6));
        JSpinner xSpinner = integerSpinner(groundBox.getX(), 0, activeTrackWorldExtent(), 16);
        JSpinner ySpinner = integerSpinner(groundBox.getY(), 0, activeTrackWorldExtent(), 16);
        JSpinner widthSpinner = integerSpinner(groundBox.getWidth(), 1, 4096, 1);
        JSpinner heightSpinner = integerSpinner(groundBox.getHeight(), 1, 4096, 1);
        JSpinner lowerSpinner = integerSpinner(groundBox.getLower(), -4096, 8192, 16);
        JSpinner upperSpinner = integerSpinner(groundBox.getUpper(), -4096, 8192, 16);
        JCheckBox paintFace = new JCheckBox("Paint Face");
        JCheckBox paintSides = new JCheckBox("Paint Sides");
        JCheckBox paintTopBottom = new JCheckBox("Paint Top/Bottom");
        JCheckBox paintAll = new JCheckBox("Paint All Faces");

        addFormRow(form, "X", xSpinner);
        addFormRow(form, "Y", ySpinner);
        addFormRow(form, "Width", widthSpinner);
        addFormRow(form, "Height", heightSpinner);
        form.add(paintFace);
        form.add(new JLabel(""));
        form.add(paintSides);
        form.add(new JLabel(""));
        form.add(paintTopBottom);
        form.add(new JLabel(""));
        form.add(paintAll);
        form.add(new JLabel(""));
        addFormRow(form, "Top", upperSpinner);
        addFormRow(form, "Bottom", lowerSpinner);
        panel.add(form, BorderLayout.CENTER);

        JPanel buttons = new JPanel(new GridLayout(0, 1, 0, 6));
        JButton paint = new JButton("Paint");
        paint.addActionListener(event -> {
            paintSelectedGroundBoxFaces(
                    groundBox,
                    paintFace.isSelected(),
                    paintSides.isSelected(),
                    paintTopBottom.isSelected(),
                    paintAll.isSelected(),
                    selected.key());
            refocusViewportLater();
        });
        buttons.add(paint);
        JButton textures = new JButton("Textures...");
        textures.addActionListener(event -> {
            showTextureViewer();
            refocusViewportLater();
        });
        buttons.add(textures);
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
            refocusViewportLater();
        });
        buttons.add(apply);
        installViewportRefocus(paintFace);
        installViewportRefocus(paintSides);
        installViewportRefocus(paintTopBottom);
        installViewportRefocus(paintAll);
        panel.add(buttons, BorderLayout.SOUTH);
        return panel;
    }

    private void updateGroundBoxToolPanelFromSelection() {
        TrackDocument.TrackGroundBox groundBox = selectedGroundBox();
        boolean enabled = groundBox != null;
        syncingGroundBoxPanel = true;
        groundBoxPaintFaceCheckBox.setEnabled(enabled);
        groundBoxPaintSidesCheckBox.setEnabled(enabled);
        groundBoxPaintTopBottomCheckBox.setEnabled(enabled);
        groundBoxPaintAllCheckBox.setEnabled(enabled);
        groundBoxTopSpinner.setEnabled(enabled);
        groundBoxBottomSpinner.setEnabled(enabled);
        if (groundBox != null) {
            groundBoxTopSpinner.setValue(groundBox.getUpper());
            groundBoxBottomSpinner.setValue(groundBox.getLower());
        }
        syncingGroundBoxPanel = false;
    }

    private void applyGroundBoxTopBottomFromPanel() {
        if (syncingGroundBoxPanel) {
            return;
        }
        TrackDocument.TrackGroundBox groundBox = selectedGroundBox();
        if (groundBox == null) {
            return;
        }
        int top = ((Number) groundBoxTopSpinner.getValue()).intValue();
        int bottom = ((Number) groundBoxBottomSpinner.getValue()).intValue();
        groundBox.setUpper(top);
        groundBox.setLower(bottom);
        updateGroundBoxDerivedFields(groundBox);
        applyObjectChanges(currentSelectedKey(), "Updated ground box height");
    }

    private void paintSelectedGroundBoxFromToolPanel() {
        if (syncingGroundBoxPanel) {
            return;
        }
        TrackDocument.TrackGroundBox groundBox = selectedGroundBox();
        if (groundBox == null) {
            return;
        }
        paintSelectedGroundBoxFaces(
                groundBox,
                groundBoxPaintFaceCheckBox.isSelected(),
                groundBoxPaintSidesCheckBox.isSelected(),
                groundBoxPaintTopBottomCheckBox.isSelected(),
                groundBoxPaintAllCheckBox.isSelected(),
                currentSelectedKey());
    }

    private static void updateGroundBoxDerivedFields(TrackDocument.TrackGroundBox groundBox) {
        groundBox.setMidX((groundBox.getX() << 6) + (groundBox.getWidth() << 5));
        groundBox.setMidY((groundBox.getY() << 6) + (groundBox.getHeight() << 5));
        groundBox.setMidZ((groundBox.getLower() + groundBox.getUpper()) / 2);
    }

    private void paintSelectedGroundBoxFaces(
            TrackDocument.TrackGroundBox groundBox,
            boolean paintFace,
            boolean paintSides,
            boolean paintTopBottom,
            boolean paintAll,
            String selectionKey) {
        int textureIndex = selectedPaintTextureIndex();
        if (textureIndex < 0) {
            showPlaceholder("Select a texture in the Textures viewer first.");
            return;
        }
        int[] faceTexture = ensureGroundBoxFaceTexture(groundBox);
        if (!paintFace && !paintSides && !paintTopBottom && !paintAll) {
            paintFace = true;
        }
        if (paintAll) {
            for (int i = 0; i < faceTexture.length; i++) {
                faceTexture[i] = encodedTextureWithPreservedAlignment(faceTexture[i], textureIndex);
            }
        } else {
            if (paintFace) {
                faceTexture[4] = encodedTextureWithPreservedAlignment(faceTexture[4], textureIndex);
            }
            if (paintSides) {
                for (int i = 0; i < 4; i++) {
                    faceTexture[i] = encodedTextureWithPreservedAlignment(faceTexture[i], textureIndex);
                }
            }
            if (paintTopBottom) {
                faceTexture[4] = encodedTextureWithPreservedAlignment(faceTexture[4], textureIndex);
                faceTexture[5] = encodedTextureWithPreservedAlignment(faceTexture[5], textureIndex);
            }
        }
        applyObjectChanges(selectionKey, "Painted ground box with " + selectedPaintTextureName);
    }

    private static int[] ensureGroundBoxFaceTexture(TrackDocument.TrackGroundBox groundBox) {
        int[] faceTexture = groundBox.getFaceTexture();
        if (faceTexture == null || faceTexture.length < 6) {
            int[] copy = new int[6];
            if (faceTexture != null) {
                System.arraycopy(faceTexture, 0, copy, 0, Math.min(faceTexture.length, copy.length));
            }
            groundBox.setFaceTexture(copy);
            return copy;
        }
        return faceTexture;
    }

    private static int encodedTextureWithPreservedAlignment(int current, int textureIndex) {
        return (current & 0xF000) | (textureIndex & 0x0FFF);
    }

    private static void transformGroundBoxTextures(TrackDocument.TrackGroundBox groundBox, boolean rotate) {
        int[] faceTexture = ensureGroundBoxFaceTexture(groundBox);
        for (int i = 0; i < faceTexture.length; i++) {
            faceTexture[i] = rotate ? rotateEncodedTexture(faceTexture[i]) : mirrorEncodedTexture(faceTexture[i]);
        }
    }

    private static int rotateEncodedTexture(int value) {
        int rotation = ((value & 0xC000) >>> 14) + 1;
        return (value & 0x3FFF) | ((rotation & 0x03) << 14);
    }

    private static int mirrorEncodedTexture(int value) {
        return value ^ 0x2000;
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

    private static TrackDocument.TrackGroundBox copyGroundBox(TrackDocument.TrackGroundBox source) {
        TrackDocument.TrackGroundBox copy = new TrackDocument.TrackGroundBox();
        copy.setX(source.getX());
        copy.setY(source.getY());
        copy.setWidth(source.getWidth());
        copy.setHeight(source.getHeight());
        copy.setLower(source.getLower());
        copy.setUpper(source.getUpper());
        copy.setFaceTexture(source.getFaceTexture() != null ? source.getFaceTexture().clone() : new int[6]);
        updateGroundBoxDerivedFields(copy);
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
        item.addActionListener(event -> {
            listener.actionPerformed(event);
            refocusViewportLater();
        });
        return item;
    }

    private JMenuItem menuItemWithoutViewportRefocus(String label, java.awt.event.ActionListener listener) {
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
        installViewportRefocus(button);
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
        installViewportRefocus(browse);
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
        cameraXSpinner.setValue(clampInt(preferences.cameraX(), 0, activeTrackWorldExtent()));
        cameraYSpinner.setValue(clampInt(preferences.cameraY(), 0, activeTrackWorldExtent()));
        cameraZSpinner.setValue(clampInt(preferences.cameraZ(), 64, 8192));
        yawSpinner.setValue(clampDouble(preferences.yawDegrees(), -360.0, 360.0));
        pitchSpinner.setValue(clampDouble(preferences.pitchDegrees(), -89.0, 10.0));
        cameraMoveStep = clampInt(preferences.cameraMoveStep(), 8, 256);
        cameraTurnStep = clampDouble(preferences.cameraTurnStep(), 0.25, 10.0);
        cameraAcceleration = clampDouble(preferences.cameraAcceleration(), 1.0, 4.0);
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

    private void refocusViewportLater() {
        SwingUtilities.invokeLater(() -> {
            if (viewportPanel.isDisplayable()) {
                viewportPanel.requestFocusInWindow();
            }
        });
    }

    private void installViewportRefocus(AbstractButton button) {
        if (button == null) {
            return;
        }
        button.addActionListener(event -> refocusViewportLater());
    }

    private static void applySystemLookAndFeel() {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
            // Default look and feel is acceptable for the first shell.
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

    private static double distanceSquaredToSegment(
            double px,
            double py,
            double ax,
            double ay,
            double bx,
            double by) {
        double dx = bx - ax;
        double dy = by - ay;
        double lengthSquared = dx * dx + dy * dy;
        if (lengthSquared <= 0.0001) {
            double pointDx = px - ax;
            double pointDy = py - ay;
            return pointDx * pointDx + pointDy * pointDy;
        }
        double t = ((px - ax) * dx + (py - ay) * dy) / lengthSquared;
        t = clampDouble(t, 0.0, 1.0);
        double closestX = ax + t * dx;
        double closestY = ay + t * dy;
        double pointDx = px - closestX;
        double pointDy = py - closestY;
        return pointDx * pointDx + pointDy * pointDy;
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

    private record CourseSegmentPick(int courseIndex, int segmentIndex, double distanceSquared) {
    }

    private record CourseEndpointPick(
            int courseIndex,
            int segmentIndex,
            RenderViewportPanel.CourseEditHandle handle,
            double distanceSquared) {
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

    private enum TerrainTool {
        RAISE("Raise"),
        HILL("Hill"),
        SLOPE("Slope"),
        MOUND("Mound"),
        BUMPS("Bumps"),
        SMOOTH("Smooth"),
        PLANE("Plane"),
        SINGLE("Single-point direct edit");

        private final String label;

        TerrainTool(String label) {
            this.label = label;
        }

        String label() {
            return label;
        }
    }

    private record TerrainEditGrid(int width, int height, int[] values) {
        int valueAt(int x, int y) {
            if (x < 0 || x >= width || y < 0 || y >= height) {
                return 0;
            }
            return values[x + y * width];
        }
    }

    private static final class ImageTransferable implements Transferable {
        private final java.awt.Image image;

        ImageTransferable(java.awt.Image image) {
            this.image = image;
        }

        @Override
        public DataFlavor[] getTransferDataFlavors() {
            return new DataFlavor[] { DataFlavor.imageFlavor };
        }

        @Override
        public boolean isDataFlavorSupported(DataFlavor flavor) {
            return DataFlavor.imageFlavor.equals(flavor);
        }

        @Override
        public Object getTransferData(DataFlavor flavor) throws UnsupportedFlavorException {
            if (!isDataFlavorSupported(flavor)) {
                throw new UnsupportedFlavorException(flavor);
            }
            return image;
        }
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
