package com.mtm2.jtraxx.ui.window;

import com.mtm2.jtraxx.domain.track.RaceTrackSurface;
import com.mtm2.jtraxx.domain.track.TrackBox;
import com.mtm2.jtraxx.domain.track.TrackCourse;
import com.mtm2.jtraxx.domain.track.TrackCourseSegment;
import com.mtm2.jtraxx.domain.track.TrackGroundBox;
import com.mtm2.jtraxx.domain.track.TrackModel;
import com.mtm2.jtraxx.domain.track.TrackSound;
import com.mtm2.jtraxx.domain.track.TrackTerrain;
import com.mtm2.jtraxx.domain.track.TrackTexture;
import com.mtm2.jtraxx.domain.track.TrackTruck;
import com.mtm2.jtraxx.domain.track.TerrainTextureIndexCodec;
import com.mtm2.jtraxx.app.OpenedTrackPod;
import com.mtm2.jtraxx.app.TrackLoadPolicy;
import com.mtm2.jtraxx.app.TrackDocumentLoader;
import com.mtm2.jtraxx.app.TrackFileService;
import com.mtm2.jtraxx.app.TrackFileService.ExtractionResult;
import com.mtm2.jtraxx.app.TrackFileService.PodTrackChoice;
import com.mtm2.jtraxx.app.TrackLoadResult;
import com.mtm2.jtraxx.app.TrackViewSupport;
import com.mtm2.jtraxx.domain.track.TrackBoxObjectType;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.editor.ClipboardService;
import com.mtm2.jtraxx.editor.CommandHistory;
import com.mtm2.jtraxx.editor.CourseEditService;
import com.mtm2.jtraxx.editor.GroundBoxEditService;
import com.mtm2.jtraxx.editor.SelectionService;
import com.mtm2.jtraxx.editor.TerrainBrushTool;
import com.mtm2.jtraxx.editor.TerrainEditBrushGrid;
import com.mtm2.jtraxx.editor.TerrainEditService;
import com.mtm2.jtraxx.editor.TexturePaintService;
import com.mtm2.jtraxx.ui.dialog.LightingDialog;
import com.mtm2.jtraxx.ui.dialog.ModelViewerDialog;
import com.mtm2.jtraxx.ui.dialog.ObjectPropertiesDialog;
import com.mtm2.jtraxx.ui.dialog.TruckPropertiesDialog;
import com.mtm2.jtraxx.domain.track.StockAssetNames;
import com.mtm2.jtraxx.io.txp.TexturePattern;
import com.mtm2.jtraxx.ui.dialog.PatternsDialog;
import com.mtm2.jtraxx.ui.dialog.RandomTerrainDialog;
import com.mtm2.jtraxx.ui.dialog.TextureViewerDialog;
import com.mtm2.jtraxx.ui.dialog.CloneTrackDialog;
import com.mtm2.jtraxx.ui.dialog.TrackComponentsDialog;
import com.mtm2.jtraxx.ui.dialog.PaletteEditorDialog;
import com.mtm2.jtraxx.ui.dialog.TextureTransitionDialog;
import com.mtm2.jtraxx.ui.dialog.TrackStatisticsDialog;
import com.mtm2.jtraxx.ui.dialog.WeatherMaskDialog;
import com.mtm2.jtraxx.ui.TrackRaceTypeUi;
import com.mtm2.jtraxx.ui.panel.MainStatusBarPanel;
import com.mtm2.jtraxx.ui.panel.MapAreaPanel;
import com.mtm2.jtraxx.ui.panel.RenderViewportPanel;
import com.mtm2.jtraxx.ui.panel.UiImageSupport;
import com.mtm2.jtraxx.prefs.ApplicationPreferences;
import com.mtm2.jtraxx.render.api.LightingSettings;
import com.mtm2.jtraxx.render.api.RenderFrame;
import com.mtm2.jtraxx.render.api.ViewportColors;
import com.mtm2.jtraxx.render.api.ViewportDefinition;
import com.mtm2.jtraxx.render.software.GroundBoxPickSupport;
import com.mtm2.jtraxx.render.software.SoftwareMapRenderer;
import com.mtm2.jtraxx.ui.action.MainMenuBuilder;
import com.mtm2.jtraxx.ui.action.MainToolbarBuilder;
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
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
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
import javax.swing.JComboBox;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JCheckBoxMenuItem;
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
import javax.swing.JTabbedPane;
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
    private static final String APP_VERSION = "0.7.0";
    /** Max screen distance² for 3D ground-box hit (slightly generous for prism edges). */
    private static final int GROUND_BOX_PICK_MAX_DIST_SQ = 55 * 55;
    /** Face quad vertex indices into the 8-corner prism — mirrors GroundBoxPickSupport.FACE_VERTS. */
    private static final int[][] GROUND_BOX_FACE_VERTS = {
        {4, 5, 1, 0}, {6, 7, 3, 2}, {5, 6, 2, 1}, {7, 4, 0, 3}, {4, 5, 6, 7}, {0, 1, 2, 3}
    };
    /** Fallback render size when the viewport panel has not been laid out yet. */
    private static final int DEFAULT_VIEWPORT_WIDTH = 1024;
    private static final int DEFAULT_VIEWPORT_HEIGHT = 768;
    private static final int COURSE_COUNT = 5;
    /** Matches {@link #updateMiniMapMarker()} / {@link #createMiniMapFrame()} frame coordinate range [0,179]. */
    private static final int MINIMAP_FRAME_EXTENT = 179;
    private final SoftwareMapRenderer renderer = new SoftwareMapRenderer();
    private final CommandHistory commandHistory = new CommandHistory();
    private final ClipboardService clipboardService = new ClipboardService();
    private final CourseEditService courseEditService = new CourseEditService();
    private final GroundBoxEditService groundBoxEditService = new GroundBoxEditService();
    private final SelectionService selectionService = new SelectionService();
    private final TexturePaintService texturePaintService = new TexturePaintService();
    private final TerrainEditService terrainEditService = new TerrainEditService();
    private final TrackFileService fileService = new TrackFileService();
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
    private final JCheckBox showBillboardsCheckBox = new JCheckBox("Billboards", true);
    private final JCheckBox showGroundBoxesCheckBox = new JCheckBox("Ground boxes", true);
    private final JCheckBox showModelGridCheckBox = new JCheckBox("Object grid", true);
    private final JCheckBox showGroundBoxGridCheckBox = new JCheckBox("Ground box grid", true);
    private final JCheckBox terrainOccludesObjectAndGroundBoxGridsCheckBox =
            new JCheckBox("Terrain-occlude object/groundbox grids", true);
    private final JCheckBox showColliderBoxesCheckBox = new JCheckBox("Collider boxes", true);
    private final JCheckBox showShadowsCheckBox = new JCheckBox("Shadows", true);
    private boolean showHellbenderUndergroundDefObjects;
    private final JCheckBox showWaterCheckBox = new JCheckBox("Water", true);
    private boolean showSelectionText = true;
    private boolean showViewportCoordinateLabel = true;
    private boolean showBackdrop = true;
    private final JSlider visibleGridSlider = new JSlider(8, 128, 128);
    private final JLabel visibleGridLabel = new JLabel("Grid size 128");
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
    private final ButtonGroup groundBoxPaintModeGroup = new ButtonGroup();
    private final JRadioButton groundBoxPaintFaceRadio = new JRadioButton("Paint Face", true);
    private final JRadioButton groundBoxPaintSidesRadio = new JRadioButton("Paint Sides");
    private final JRadioButton groundBoxPaintTopBottomRadio = new JRadioButton("Paint Top/Bottom");
    private final JRadioButton groundBoxPaintAllRadio = new JRadioButton("Paint All Faces");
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
    private final JButton perspectiveToolButton = new JButton("3D") {{ setEnabled(false); }};
    private final JButton topDownToolButton = new JButton("Map");
    private final JToggleButton terrainModeButton = new JToggleButton("Terrain");
    private final JToggleButton texturesModeButton = new JToggleButton("Textures");
    private final JToggleButton courseModeButton = new JToggleButton("Course");
    private final JToggleButton objectsModeButton = new JToggleButton("Objects", true);
    private final JToggleButton groundBoxesModeButton = new JToggleButton("Ground boxes");
    private final LightingDialog lightingDialog = new LightingDialog(this, this::applyLighting);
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
    private JPanel viewSection;
    private JPanel cameraSection;
    private JPanel mapViewSection;
    private final JCheckBox mapCoursesCheckBox = new JCheckBox("Courses");
    private final JCheckBox mapObjectsCheckBox = new JCheckBox("Objects");
    private final JCheckBox mapGroundBoxesCheckBox = new JCheckBox("Ground boxes");
    private final JCheckBox mapWaterCheckBox = new JCheckBox("Water");
    private SavedLocation savedLocation;
    private boolean lockViewAltitude;
    private JCheckBoxMenuItem lockAltitudeMenuItem;
    private boolean autosaveEnabled;
    private int autosaveIntervalMinutes = 5;
    private boolean autosaveKeepOriginal;
    private Timer autosaveTimer;
    private ViewportColors viewportColors = ViewportColors.defaults();
    private int bookmarkCameraX = -1;
    private int bookmarkCameraY = -1;
    private int bookmarkCameraZ = -1;
    private double bookmarkYaw;
    private double bookmarkPitch;

    private TrackDocument currentDocument;
    private Path currentSource;
    private TrackLoadPolicy currentLoadPolicy = TrackLoadPolicy.editable(TrackLoadPolicy.SourceKind.TXX);
    private boolean pendingConvertToMtm2;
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
    private int cameraMoveStep = 10;
    private double cameraTurnStep = 3.0;
    private double cameraAcceleration = 4.0;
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
    private boolean viewportResizeRerenderPending;
    private PickOverlay currentPickOverlay;
    private TerrainPick lastTerrainPick;
    private TerrainPick singlePointTerrainPick;
    private CourseEndpointPick hoveredCourseEndpoint;
    private CourseEndpointPick draggingCourseEndpoint;
    private int selectedCourseEditSegmentIndex = -1;
    private int hoveredGroundBoxIndex = -1;
    private int hoveredGroundBoxFaceIndex = -1;
    private String selectedPaintTextureName;
    private TexturePattern selectedPaintPattern;
    private int[] textureAreaClipboard;
    private int textureAreaClipboardWidth;
    private int textureAreaClipboardHeight;
    private TrackBox objectClipboard;
    private TrackGroundBox groundBoxClipboard;
    private byte[] terrainAreaClipboard;
    private int terrainAreaClipboardWidth;
    private int terrainAreaClipboardHeight;
    private boolean syncingGroundBoxPanel;
    private boolean rebuildingSceneBrowser;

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
        viewportPanel.addFocusListener(new FocusAdapter() {
            @Override
            public void focusLost(FocusEvent event) {
                navigationForward = 0;
                navigationStrafe = 0;
                navigationVertical = 0;
                navigationYaw = 0;
                navigationPitch = 0;
                navigationFast = false;
                navigationForwardScale = 0.0;
                navigationStrafeScale = 0.0;
                stopNavigationTimerIfIdle();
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
            updateEditingUiState();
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
        MainMenuBuilder.Components components = new MainMenuBuilder(this::refocusViewportLater).build(
                new MainMenuBuilder.Actions(
                        this::newTrack,
                        this::chooseAndOpenTrack,
                        this::reloadTrack,
                        this::saveTxxAs,
                        this::writePodFile,
                        this::exportCurrentViewport,
                        this::dispose,
                        this::showTrackComponentsDialog,
                        this::extractModelsAndArt,
                        this::showPreferencesDialog,
                        () -> setProjectionMode(true),
                        () -> setProjectionMode(false),
                        this::showTextureViewer,
                        this::showModelViewer,
                        this::showPatternsDialog,
                        this::cycleTerrainDisplayMode,
                        () -> adjustZoom(10),
                        () -> adjustZoom(-10),
                        this::resetCameraToTrack,
                        this::showTrackSummary,
                        () -> lightingDialog.setVisible(true),
                        this::editWeatherMask,
                        this::generateRandomTerrain,
                        this::copyTerrainAsBitmap,
                        this::pasteTerrainBitmap,
                        this::saveCurrentLocation,
                        this::returnToSavedLocation,
                        selected -> {
                            lockViewAltitude = selected;
                            refocusViewportLater();
                        },
                        this::showKeyboardShortcutsDialog,
                        this::showAboutDialog,
                        this::cloneSitTrack,
                        this::showTrackStatistics,
                        this::undo,
                        this::redo,
                        this::showPaletteEditor,
                        this::showTextureTransitions));
        recentTracksMenu = components.recentTracksMenu();
        lockAltitudeMenuItem = components.lockAltitudeItem();
        refreshRecentTracksMenu();
        return components.menuBar();
    }

    private JToolBar buildToolBar() {
        return new MainToolbarBuilder(this::refocusViewportLater).build(
                new MainToolbarBuilder.Controls(
                        perspectiveToolButton,
                        topDownToolButton,
                        gridModeButton,
                        terrainModeButton,
                        texturesModeButton,
                        courseModeButton,
                        objectsModeButton,
                        groundBoxesModeButton),
                new MainToolbarBuilder.Actions(
                        this::newTrack,
                        this::chooseAndOpenTrack,
                        this::saveTxxAs,
                        this::showTrackComponentsDialog,
                        this::writePodFile,
                        () -> setProjectionMode(true),
                        () -> setProjectionMode(false),
                        this::cycleTerrainDisplayMode));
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
        mapViewSection = collapsibleSection("Map View", buildMapViewPanel(), true);
        mapViewSection.setVisible(false);
        gbc.gridy = row++;
        gbc.insets = sectionGap;
        sidebar.add(mapViewSection, gbc);
        viewSection = collapsibleSection(
                "View", buildViewPanel(), preferences.sidebarViewExpanded(), this::scheduleSidebarPreferencesSave);
        gbc.gridy = row++;
        gbc.insets = sectionGap;
        sidebar.add(viewSection, gbc);
        sidebarViewToggle = (JToggleButton) ((BorderLayout) viewSection.getLayout()).getLayoutComponent(BorderLayout.NORTH);
        sidebarViewBody = ((BorderLayout) viewSection.getLayout()).getLayoutComponent(BorderLayout.CENTER);
        cameraSection = collapsibleSection(
                "Camera", buildCameraPanel(), preferences.sidebarCameraExpanded(), this::scheduleSidebarPreferencesSave);
        gbc.gridy = row++;
        gbc.insets = sectionGap;
        sidebar.add(cameraSection, gbc);
        sidebarCameraToggle = (JToggleButton) ((BorderLayout) cameraSection.getLayout()).getLayoutComponent(BorderLayout.NORTH);
        sidebarCameraBody = ((BorderLayout) cameraSection.getLayout()).getLayoutComponent(BorderLayout.CENTER);
        sceneSection = collapsibleSection("Scene", buildScenePanel(), true);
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
        countsLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        return new MapAreaPanel(trackLabel, miniMapPanel, visibleGridLabel, visibleGridSlider);
    }

    private JPanel buildScenePanel() {
        JPanel panel = new JPanel(new BorderLayout(6, 6));
        sceneList.setVisibleRowCount(8);
        sceneList.addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting() && !rebuildingSceneBrowser) {
                updateInspector();
                rerender();
            }
        });
        JScrollPane listScroll = new JScrollPane(sceneList);
        // Fixed preferred height prevents layout collapse when inspector content changes.
        listScroll.setPreferredSize(new Dimension(0, 140));
        listScroll.setMinimumSize(new Dimension(0, 60));
        panel.add(listScroll, BorderLayout.CENTER);
        focusSelectionButton.addActionListener(event -> focusSelectedSceneItem());
        JPanel details = new JPanel(new BorderLayout(0, 4));
        details.add(focusSelectionButton, BorderLayout.NORTH);
        JScrollPane inspectorScroll = new JScrollPane(buildInspectorPanel(),
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        inspectorScroll.setBorder(BorderFactory.createEmptyBorder());
        inspectorScroll.setPreferredSize(new Dimension(0, 80));
        details.add(inspectorScroll, BorderLayout.CENTER);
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
        groundBoxPaintModeGroup.add(groundBoxPaintFaceRadio);
        groundBoxPaintModeGroup.add(groundBoxPaintSidesRadio);
        groundBoxPaintModeGroup.add(groundBoxPaintTopBottomRadio);
        groundBoxPaintModeGroup.add(groundBoxPaintAllRadio);

        JPanel radioPanel = new JPanel(new GridLayout(0, 1, 2, 2));
        radioPanel.add(groundBoxPaintFaceRadio);
        radioPanel.add(groundBoxPaintSidesRadio);
        radioPanel.add(groundBoxPaintTopBottomRadio);
        radioPanel.add(groundBoxPaintAllRadio);

        JButton paintButton = new JButton("Paint");
        paintButton.addActionListener(event -> paintSelectedGroundBoxFromToolPanel());
        installViewportRefocus(paintButton);

        JPanel spinnerGrid = new JPanel(new GridLayout(0, 2, 6, 6));
        spinnerGrid.add(new JLabel("Top"));
        spinnerGrid.add(groundBoxTopSpinner);
        spinnerGrid.add(new JLabel("Bottom"));
        spinnerGrid.add(groundBoxBottomSpinner);

        JPanel panel = new JPanel(new BorderLayout(4, 4));
        panel.add(radioPanel, BorderLayout.NORTH);
        panel.add(paintButton, BorderLayout.CENTER);
        panel.add(spinnerGrid, BorderLayout.SOUTH);

        groundBoxTopSpinner.addChangeListener(event -> applyGroundBoxTopBottomFromPanel());
        groundBoxBottomSpinner.addChangeListener(event -> applyGroundBoxTopBottomFromPanel());
        installViewportRefocus(groundBoxPaintFaceRadio);
        installViewportRefocus(groundBoxPaintSidesRadio);
        installViewportRefocus(groundBoxPaintTopBottomRadio);
        installViewportRefocus(groundBoxPaintAllRadio);
        updateGroundBoxToolPanelFromSelection();
        return panel;
    }

    private JPanel buildTerrainToolPanel() {
        JPanel panel = new JPanel(new BorderLayout(0, 6));
        JPanel tools = new JPanel(new GridLayout(2, 4, 4, 4));
        // TODO: Replace text labels with proper toolbar icons matching Traxx's terrain tool icons
        addTerrainToolButton(tools, "RAIS", TerrainBrushTool.RAISE);
        addTerrainToolButton(tools, "HILL", TerrainBrushTool.HILL);
        addTerrainToolButton(tools, "SLOP", TerrainBrushTool.SLOPE);
        addTerrainToolButton(tools, "MOUN", TerrainBrushTool.MOUND);
        addTerrainToolButton(tools, "BUMP", TerrainBrushTool.BUMPS);
        addTerrainToolButton(tools, "SMTH", TerrainBrushTool.SMOOTH);
        addTerrainToolButton(tools, "PLAN", TerrainBrushTool.PLANE);
        addTerrainToolButton(tools, "SNGL", TerrainBrushTool.SINGLE);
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

    private void addTerrainToolButton(JPanel panel, String label, TerrainBrushTool tool) {
        JToggleButton button = new JToggleButton(label);
        button.putClientProperty("terrainTool", tool);
        button.addActionListener(event -> {
            if (tool == TerrainBrushTool.SINGLE && terrainAltitude() == 32) {
                terrainAltitudeSpinner.setValue(1);
            }
            if (tool != TerrainBrushTool.SINGLE) {
                singlePointTerrainPick = null;
            }
            updateTerrainToolControls();
            updateTerrainPreview();
        });
        installViewportRefocus(button);
        terrainToolGroup.add(button);
        panel.add(button);
        if (tool == TerrainBrushTool.RAISE) {
            button.setSelected(true);
        }
    }

    private JPanel buildPaintPanel() {
        JPanel panel = new JPanel(new GridLayout(0, 1, 6, 6));
        paintModeCheckBox.addActionListener(event -> {
            if (!paintModeCheckBox.isSelected()) {
                viewportPanel.setCellOverlay(null, null, null, null);
            }
        });
        installViewportRefocus(paintModeCheckBox);
        panel.add(paintModeCheckBox);
        JPanel sizePanel = new JPanel(new GridLayout(0, 2, 6, 6));
        sizePanel.add(new JLabel("Width"));
        sizePanel.add(paintWidthSpinner);
        sizePanel.add(new JLabel("Height"));
        sizePanel.add(paintHeightSpinner);
        panel.add(sizePanel);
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
        showBillboardsCheckBox.setAlignmentX(Component.LEFT_ALIGNMENT);
        showGroundBoxesCheckBox.setAlignmentX(Component.LEFT_ALIGNMENT);
        showModelGridCheckBox.setAlignmentX(Component.LEFT_ALIGNMENT);
        showGroundBoxGridCheckBox.setAlignmentX(Component.LEFT_ALIGNMENT);
        terrainOccludesObjectAndGroundBoxGridsCheckBox.setAlignmentX(Component.LEFT_ALIGNMENT);
        showColliderBoxesCheckBox.setAlignmentX(Component.LEFT_ALIGNMENT);
        showWaterCheckBox.setAlignmentX(Component.LEFT_ALIGNMENT);
        showShadowsCheckBox.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(zoomLabel);
        panel.add(zoomSlider);
        panel.add(zoomValueLabel);
        panel.add(Box.createVerticalStrut(6));
        panel.add(showCoursesCheckBox);
        panel.add(showObjectsCheckBox);
        panel.add(showBillboardsCheckBox);
        panel.add(showGroundBoxesCheckBox);
        panel.add(showModelGridCheckBox);
        panel.add(showGroundBoxGridCheckBox);
        panel.add(terrainOccludesObjectAndGroundBoxGridsCheckBox);
        panel.add(showColliderBoxesCheckBox);
        panel.add(showWaterCheckBox);
        panel.add(showShadowsCheckBox);
        return panel;
    }

    private JPanel buildMapViewPanel() {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        for (JCheckBox cb : new JCheckBox[]{ mapCoursesCheckBox, mapObjectsCheckBox, mapGroundBoxesCheckBox, mapWaterCheckBox }) {
            cb.setAlignmentX(Component.LEFT_ALIGNMENT);
            panel.add(cb);
        }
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
        return new MainStatusBarPanel(statusLabel, loadProgressBar, cameraLocationLabel, controlsLabel);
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
                showHellbenderUndergroundDefObjects,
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
                terrainOccludesObjectAndGroundBoxGridsCheckBox.isSelected(),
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
                preferences.recentTrackPaths(),
                preferences.autosaveEnabled(),
                preferences.autosaveIntervalMinutes(),
                preferences.autosaveKeepOriginal(),
                viewportColors.skyTop(),
                viewportColors.skyBottom(),
                viewportColors.topDownGrid(),
                viewportColors.terrainWire(),
                viewportColors.objOutline(),
                viewportColors.course(),
                terrainToolWidth(),
                terrainToolHeight());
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
        showObjectsCheckBox.addActionListener(event -> updateObjectSubcontrols());
        showObjectsCheckBox.addActionListener(event -> rerender());
        showObjectsCheckBox.addActionListener(event -> scheduleSidebarPreferencesSave());
        showBillboardsCheckBox.addActionListener(event -> rerender());
        showGroundBoxesCheckBox.addActionListener(event -> rerender());
        showGroundBoxesCheckBox.addActionListener(event -> scheduleSidebarPreferencesSave());
        showModelGridCheckBox.addActionListener(event -> rerender());
        showModelGridCheckBox.addActionListener(event -> scheduleSidebarPreferencesSave());
        showGroundBoxGridCheckBox.addActionListener(event -> rerender());
        showGroundBoxGridCheckBox.addActionListener(event -> scheduleSidebarPreferencesSave());
        terrainOccludesObjectAndGroundBoxGridsCheckBox.addActionListener(event -> rerender());
        terrainOccludesObjectAndGroundBoxGridsCheckBox.addActionListener(event -> scheduleSidebarPreferencesSave());
        showColliderBoxesCheckBox.addActionListener(event -> rerender());
        showColliderBoxesCheckBox.addActionListener(event -> scheduleSidebarPreferencesSave());
        showWaterCheckBox.addActionListener(event -> rerender());
        showWaterCheckBox.addActionListener(event -> scheduleSidebarPreferencesSave());
        showShadowsCheckBox.addActionListener(event -> applyLighting());
        mapCoursesCheckBox.addActionListener(event -> { showCoursesCheckBox.setSelected(mapCoursesCheckBox.isSelected()); rerender(); });
        mapObjectsCheckBox.addActionListener(event -> { showObjectsCheckBox.setSelected(mapObjectsCheckBox.isSelected()); rerender(); });
        mapGroundBoxesCheckBox.addActionListener(event -> { showGroundBoxesCheckBox.setSelected(mapGroundBoxesCheckBox.isSelected()); rerender(); });
        mapWaterCheckBox.addActionListener(event -> { showWaterCheckBox.setSelected(mapWaterCheckBox.isSelected()); rerender(); });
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
        installViewportRefocus(showBillboardsCheckBox);
        installViewportRefocus(showGroundBoxesCheckBox);
        installViewportRefocus(showModelGridCheckBox);
        installViewportRefocus(showGroundBoxGridCheckBox);
        installViewportRefocus(terrainOccludesObjectAndGroundBoxGridsCheckBox);
        installViewportRefocus(showColliderBoxesCheckBox);
        installViewportRefocus(showWaterCheckBox);
        installViewportRefocus(showShadowsCheckBox);
        installViewportRefocus(mapCoursesCheckBox);
        installViewportRefocus(mapObjectsCheckBox);
        installViewportRefocus(mapGroundBoxesCheckBox);
        installViewportRefocus(mapWaterCheckBox);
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
        bindViewportKeyStroke(KeyStroke.getKeyStroke(KeyEvent.VK_F2, 0), "f2-save-bookmark", this::saveCameraBookmark);
        bindViewportKeyStroke(KeyStroke.getKeyStroke(KeyEvent.VK_F3, 0), "f3-restore-bookmark", this::restoreCameraBookmark);
        bindViewportKeyStroke(KeyStroke.getKeyStroke(KeyEvent.VK_F4, 0), "f4-lock-z", this::toggleLockViewAltitude);
        bindViewportKeyStroke(KeyStroke.getKeyStroke(KeyEvent.VK_F5, 0), "f5-toggle-courses", () -> toggleCheckBox(showCoursesCheckBox));
        bindViewportKeyStroke(KeyStroke.getKeyStroke(KeyEvent.VK_F6, 0), "f6-toggle-objects", () -> toggleCheckBox(showObjectsCheckBox));
        bindViewportKeyStroke(KeyStroke.getKeyStroke(KeyEvent.VK_F7, 0), "f7-toggle-ground-boxes", () -> toggleCheckBox(showGroundBoxesCheckBox));
        bindViewportKeyStroke(KeyStroke.getKeyStroke(KeyEvent.VK_F8, 0), "f8-toggle-water", () -> toggleCheckBox(showWaterCheckBox));
        bindViewportKeyStroke(KeyStroke.getKeyStroke(KeyEvent.VK_F9, 0), "f9-toggle-backdrop", this::toggleBackdrop);
    }

    private void saveCameraBookmark() {
        bookmarkCameraX = ((Number) cameraXSpinner.getValue()).intValue();
        bookmarkCameraY = ((Number) cameraYSpinner.getValue()).intValue();
        bookmarkCameraZ = ((Number) cameraZSpinner.getValue()).intValue();
        bookmarkYaw = ((Number) yawSpinner.getValue()).doubleValue();
        bookmarkPitch = ((Number) pitchSpinner.getValue()).doubleValue();
        statusLabel.setText("Camera position saved (F3 to restore)");
    }

    private void restoreCameraBookmark() {
        if (bookmarkCameraX < 0) {
            return;
        }
        updateCameraControls(() -> {
            cameraXSpinner.setValue(bookmarkCameraX);
            cameraYSpinner.setValue(bookmarkCameraY);
            cameraZSpinner.setValue(bookmarkCameraZ);
            yawSpinner.setValue(bookmarkYaw);
            pitchSpinner.setValue(bookmarkPitch);
        });
        statusLabel.setText("Camera position restored");
    }

    private void toggleLockViewAltitude() {
        lockViewAltitude = !lockViewAltitude;
        if (lockAltitudeMenuItem != null) {
            lockAltitudeMenuItem.setSelected(lockViewAltitude);
        }
        statusLabel.setText("Lock view altitude: " + (lockViewAltitude ? "on" : "off"));
    }

    private void toggleCheckBox(JCheckBox checkBox) {
        checkBox.setSelected(!checkBox.isSelected());
        rerender();
    }

    private void toggleBackdrop() {
        showBackdrop = !showBackdrop;
        rerender();
        statusLabel.setText("Backdrop: " + (showBackdrop ? "on" : "off"));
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
        batchingCameraControlUpdate = true;
        try {
            cameraXSpinner.setValue(clampInt(((Number) cameraXSpinner.getValue()).intValue(), 0, max));
            cameraYSpinner.setValue(clampInt(((Number) cameraYSpinner.getValue()).intValue(), 0, max));
        } finally {
            batchingCameraControlUpdate = false;
        }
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
        viewportPanel.addKeyListener(new java.awt.event.KeyAdapter() {
            @Override
            public void keyPressed(java.awt.event.KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_SHIFT) {
                    navigationFast = true;
                }
            }

            @Override
            public void keyReleased(java.awt.event.KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_SHIFT) {
                    navigationFast = false;
                }
            }
        });
    }

    private void bindNavigationAxis(int keyCode, String actionKey, Runnable pressed, Runnable released) {
        bindViewportKeyStroke(KeyStroke.getKeyStroke(keyCode, 0, false), actionKey + "-pressed", () -> {
            pressed.run();
            startNavigationTimer();
        });
        bindViewportKeyStroke(KeyStroke.getKeyStroke(keyCode, 0, true), actionKey + "-released", released);
        bindViewportKeyStroke(KeyStroke.getKeyStroke(keyCode, KeyEvent.SHIFT_DOWN_MASK, false), actionKey + "-shift-pressed", () -> {
            pressed.run();
            startNavigationTimer();
        });
        bindViewportKeyStroke(KeyStroke.getKeyStroke(keyCode, KeyEvent.SHIFT_DOWN_MASK, true), actionKey + "-shift-released", released);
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

    private void newTrack() {
        if (currentDocument != null) {
            int choice = JOptionPane.showConfirmDialog(
                    this,
                    "Create a new blank track? Unsaved changes will be lost.",
                    "New Track",
                    JOptionPane.OK_CANCEL_OPTION,
                    JOptionPane.WARNING_MESSAGE);
            if (choice != JOptionPane.OK_OPTION) {
                return;
            }
        }
        currentDocument = fileService.createNewTrack();
        currentLoadPolicy = TrackLoadPolicy.editable(TrackLoadPolicy.SourceKind.TXX);
        commandHistory.clear();
        currentSource = null;
        currentTrackIndex = 0;
        selectedCourseIndex = 0;
        refreshCameraSpinnerBoundsToMatchTrack();
        resetCameraToTrack();
        updateCameraLocationLabel();
        refreshLabels();
        rebuildCoursePanel();
        rebuildSceneBrowser();
        updateEditingUiState();
        rerender();
        statusLabel.setText("New blank track created");
    }

    private void chooseAndOpenTrack() {
        JFileChooser chooser = new JFileChooser(folderOrNull(currentSource != null ? currentSource.getParent() : preferences.podFolder()));
        chooser.setFileFilter(new FileNameExtensionFilter("MTM tracks (*.pod, *.txx, *.sit)", "pod", "txx", "sit"));
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            openTrack(chooser.getSelectedFile().toPath(), false);
        }
    }

    private void cloneSitTrack() {
        Path initialFolder = currentSource != null ? currentSource.getParent() : preferences.podFolder();
        CloneTrackDialog dlg = new CloneTrackDialog(this, initialFolder);
        dlg.setVisible(true);
        Path sitPath = dlg.selectedPath();
        if (sitPath == null) {
            return;
        }
        pendingConvertToMtm2 = dlg.convertToMtm2();
        openTrack(sitPath, false);
    }

    /**
     * @param reusePodTrackIndexIfSameFile when true and {@code path} is the same as the loaded source, skip the
     *     multi-track picker and keep {@link #currentTrackIndex} (used by Reload).
     */
    private void openTrack(Path path, boolean reusePodTrackIndexIfSameFile) {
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

        currentDocument = null;
        renderer.invalidateTextureArgbCaches();
        refreshLabels();
        rebuildCoursePanel();
        rebuildSceneBrowser();
        updateEditingUiState();
        rerender();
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

    private void saveTxxAs() {
        if (currentDocument == null) {
            showPlaceholder("Load a track before saving a TXX file.");
            return;
        }
        if (!currentLoadPolicy.canSaveTxx()) {
            showPlaceholder("This track is view-only. Only standalone TXX and SIT-loaded tracks can be saved.");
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
            fileService.saveTxx(currentDocument, chooser.getSelectedFile().toPath());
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
        if (!currentLoadPolicy.canWritePod()) {
            showPlaceholder("This track is view-only. POD-loaded tracks cannot be rewritten.");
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
            fileService.writePod(currentDocument, chooser.getSelectedFile().toPath());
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

    private void showTrackStatistics() {
        if (currentDocument == null) {
            showPlaceholder("No track is loaded yet.");
            return;
        }
        new TrackStatisticsDialog(this, currentDocument).setVisible(true);
    }

    private void showPaletteEditor() {
        if (currentDocument == null) {
            showPlaceholder("No track is loaded yet.");
            return;
        }
        boolean editable = currentLoadPolicy != null && currentLoadPolicy.isEditable();
        new PaletteEditorDialog(this, currentDocument.getPalette(), () -> {
            renderer.invalidateTextureArgbCaches();
            rerender();
        }, editable).setVisible(true);
    }

    private void showTextureTransitions() {
        if (currentDocument == null) {
            showPlaceholder("No track is loaded yet.");
            return;
        }
        boolean editable = currentLoadPolicy != null && currentLoadPolicy.isEditable();
        new TextureTransitionDialog(this, currentDocument, editable).setVisible(true);
    }

    private void undo() {
        if (commandHistory.canUndo()) {
            String what = commandHistory.undoDescription();
            commandHistory.undo();
            statusLabel.setText("Undid: " + what);
        }
    }

    private void redo() {
        if (commandHistory.canRedo()) {
            String what = commandHistory.redoDescription();
            commandHistory.redo();
            statusLabel.setText("Redid: " + what);
        }
    }

    private String buildTrackSummaryText() {
        TrackDocument d = currentDocument;
        String location = currentSource != null ? currentSource.toAbsolutePath().normalize().toString() : "(not saved to disk)";
        String type = TrackRaceTypeUi.displayName(d);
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
        for (TrackCourse c : d.getExtendedCourses()) {
            extSegments += c.getSegments().size();
        }

        StringBuilder sb = new StringBuilder();
        sb.append("Name: ").append(Objects.toString(d.getTrackName(), "")).append(System.lineSeparator());
        sb.append("Locale: ").append(Objects.toString(d.getLocaleName(), "")).append(System.lineSeparator());
        sb.append("Location: ").append(location).append(System.lineSeparator());
        sb.append("Source file: ").append(Objects.toString(d.getSourceName(), "")).append(System.lineSeparator());
        sb.append("Track type: ").append(type).append(System.lineSeparator());
        sb.append(musicLine).append(System.lineSeparator());
        sb.append("Ambient sound: ").append(d.getAmbientSound())
                .append(" (").append(StockAssetNames.musicName(d.getAmbientSound())).append(")")
                .append(System.lineSeparator());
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

    private static int countTexturesWithPixels(java.util.List<TrackTexture> textures) {
        int n = 0;
        for (TrackTexture t : textures) {
            byte[] data = t.getData();
            if (data != null && data.length > 0) {
                n++;
            }
        }
        return n;
    }

    private static int countModelsWithMesh(java.util.List<TrackModel> models) {
        int n = 0;
        for (TrackModel m : models) {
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
        boolean editable = currentLoadPolicy != null && currentLoadPolicy.isEditable();
        TrackComponentsDialog dialog = new TrackComponentsDialog(this, currentDocument, appIconImage, editable);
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
        boolean editable = currentLoadPolicy != null && currentLoadPolicy.isEditable();
        WeatherMaskDialog dialog = new WeatherMaskDialog(this, currentDocument.getWeatherMask(), editable);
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
        if (!ensureTrackEditable("This track is view-only. Terrain generation is disabled.")) {
            return;
        }
        RandomTerrainDialog dialog = new RandomTerrainDialog(this);
        if (dialog.showDialog()) {
            currentDocument.getTerrain().setRawData(dialog.terrain());
            TrackTerrain.applyBlobInference(
                    currentDocument.getTerrain(),
                    currentDocument.getTerrain().getClrData(),
                    currentDocument.getTerrain().getLteData());
            statusLabel.setText("Generated random terrain");
            rerender();
            viewportPanel.requestFocusInWindow();
        }
    }

    private void insertBoxAtLastPick() {
        if (!ensureTrackEditable("This track is view-only. Object editing is disabled.")) {
            return;
        }
        if (currentDocument == null) {
            showPlaceholder("Load a track before inserting a box.");
            return;
        }
        if (lastTerrainPick == null) {
            showPlaceholder("Click a terrain cell in the viewport first.");
            return;
        }
        TrackBox box = new TrackBox();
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
        commandHistory.push("Insert Box",
                () -> { currentDocument.getBoxes().add(box); rebuildSceneBrowser("box:" + (currentDocument.getBoxes().size() - 1)); rerender(); },
                () -> { currentDocument.getBoxes().remove(box); rebuildSceneBrowser(null); rerender(); });
        objectsModeButton.setSelected(true);
        updateModePanelsVisibility();
        rerender();
        statusLabel.setText("Inserted box at " + lastTerrainPick.label());
    }

    private void insertGroundBoxAtLastPick() {
        if (!ensureTrackEditable("This track is view-only. Ground box editing is disabled.")) {
            return;
        }
        if (currentDocument == null) {
            showPlaceholder("Load a track before inserting a ground box.");
            return;
        }
        if (lastTerrainPick == null) {
            showPlaceholder("Click a terrain cell in the viewport first.");
            return;
        }
        TrackGroundBox groundBox = new TrackGroundBox();
        groundBox.setX(lastTerrainPick.gridX());
        groundBox.setY(lastTerrainPick.gridY());
        groundBox.setWidth(1);
        groundBox.setHeight(1);
        groundBox.setLower(lastTerrainPick.altitude());
        groundBox.setUpper(Math.min(255, lastTerrainPick.altitude() + 32));
        int initTex = selectedPaintTextureIndex();
        int[] initFaces = new int[6];
        if (initTex >= 0) {
            java.util.Arrays.fill(initFaces, initTex);
        }
        groundBox.setFaceTexture(initFaces);
        groundBoxEditService.updateDerivedFields(groundBox);
        currentDocument.getGroundBoxes().add(groundBox);
        String gbKey = "groundBox:" + (currentDocument.getGroundBoxes().size() - 1);
        rebuildSceneBrowser(gbKey);
        commandHistory.push("Insert Ground Box",
                () -> { currentDocument.getGroundBoxes().add(groundBox); rebuildSceneBrowser("groundBox:" + (currentDocument.getGroundBoxes().size() - 1)); rerender(); },
                () -> { currentDocument.getGroundBoxes().remove(groundBox); rebuildSceneBrowser(null); rerender(); });
        groundBoxesModeButton.setSelected(true);
        updateModePanelsVisibility();
        rerender();
        statusLabel.setText("Inserted ground box at " + lastTerrainPick.label());
    }

    private void deleteSelectedObject() {
        if (!ensureTrackEditable("This track is view-only. Object editing is disabled.")) {
            return;
        }
        SceneItem selected = sceneList.getSelectedValue();
        if (selected == null || currentDocument == null) {
            return;
        }
        if (selected.key().startsWith("box:")) {
            int index = parseSceneIndex(selected.key());
            if (index >= 0 && index < currentDocument.getBoxes().size()) {
                TrackBox removedBox = currentDocument.getBoxes().remove(index);
                rebuildSceneBrowser(null);
                rerender();
                commandHistory.push("Delete Box",
                        () -> { currentDocument.getBoxes().remove(removedBox); rebuildSceneBrowser(null); rerender(); },
                        () -> { currentDocument.getBoxes().add(index, removedBox); rebuildSceneBrowser("box:" + index); rerender(); });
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
        if (!ensureTrackEditable("This track is view-only. Object editing is disabled.")) {
            return;
        }
        SceneItem selected = sceneList.getSelectedValue();
        if (selected == null) {
            return;
        }
        if (selected.target() instanceof TrackBox box) {
            ObjectPropertiesDialog dialog = new ObjectPropertiesDialog(this, box, this::pickModelName);
            if (dialog.showDialog()) {
                applyObjectChanges(selected.key(), "Updated object properties");
            }
        } else if (selected.target() instanceof TrackTruck truck) {
            TruckPropertiesDialog dlg = new TruckPropertiesDialog(this, truck);
            if (dlg.showDialog()) {
                dlg.applyTo(truck);
                applyObjectChanges(selected.key(), "Updated truck properties");
            }
        } else if (selected.target() instanceof TrackGroundBox) {
            showPlaceholder("Ground box properties window is not restored yet.");
        } else {
            showPlaceholder("No object properties are available for " + selected.title() + ".");
        }
    }

    private void copySelectedObject() {
        SceneItem selected = sceneList.getSelectedValue();
        if (selected != null && selected.target() instanceof TrackBox box) {
            objectClipboard = clipboardService.copyBox(box);
            statusLabel.setText("Copied " + selected.title());
        }
    }

    private void pasteObjectAtLastPick() {
        if (!ensureTrackEditable("This track is view-only. Object editing is disabled.")) {
            return;
        }
        if (currentDocument == null || objectClipboard == null || lastTerrainPick == null) {
            return;
        }
        TrackBox copy = clipboardService.copyBox(objectClipboard);
        copy.setPosition(new int[] { lastTerrainPick.worldX(), lastTerrainPick.worldY(), lastTerrainPick.altitude() });
        currentDocument.getBoxes().add(copy);
        String key = "box:" + (currentDocument.getBoxes().size() - 1);
        rebuildSceneBrowser(key);
        rerender();
        statusLabel.setText("Pasted object at " + lastTerrainPick.label());
    }

    private void deleteSelectedObjectOrGroundBox() {
        SceneItem selected = sceneList.getSelectedValue();
        if (selected != null && selected.target() instanceof TrackGroundBox) {
            deleteSelectedGroundBox();
            return;
        }
        deleteSelectedObject();
    }

    private TrackGroundBox selectedGroundBox() {
        SceneItem selected = sceneList.getSelectedValue();
        return selected != null && selected.target() instanceof TrackGroundBox groundBox ? groundBox : null;
    }

    private void deleteSelectedGroundBox() {
        if (!ensureTrackEditable("This track is view-only. Ground box editing is disabled.")) {
            return;
        }
        SceneItem selected = sceneList.getSelectedValue();
        if (selected == null || !(selected.target() instanceof TrackGroundBox)) {
            return;
        }
        int index = parseSceneIndex(selected.key());
        if (index >= 0 && index < currentDocument.getGroundBoxes().size()) {
            TrackGroundBox removedGb = currentDocument.getGroundBoxes().remove(index);
            rebuildSceneBrowser(null);
            rerender();
            commandHistory.push("Delete Ground Box",
                    () -> { currentDocument.getGroundBoxes().remove(removedGb); rebuildSceneBrowser(null); rerender(); },
                    () -> { currentDocument.getGroundBoxes().add(index, removedGb); rebuildSceneBrowser("groundBox:" + index); rerender(); });
            statusLabel.setText("Deleted ground box #" + index);
        }
    }

    private void copySelectedGroundBox() {
        TrackGroundBox groundBox = selectedGroundBox();
        if (groundBox == null) {
            return;
        }
        groundBoxClipboard = clipboardService.copyGroundBox(groundBox);
        statusLabel.setText("Copied ground box");
    }

    private void cutSelectedGroundBox() {
        if (!ensureTrackEditable("This track is view-only. Ground box editing is disabled.")) {
            return;
        }
        copySelectedGroundBox();
        deleteSelectedGroundBox();
    }

    private void pasteGroundBoxAtLastPick() {
        if (!ensureTrackEditable("This track is view-only. Ground box editing is disabled.")) {
            return;
        }
        if (currentDocument == null || groundBoxClipboard == null || lastTerrainPick == null) {
            return;
        }
        TrackGroundBox copy = clipboardService.copyGroundBox(groundBoxClipboard);
        copy.setX(lastTerrainPick.gridX());
        copy.setY(lastTerrainPick.gridY());
        groundBoxEditService.updateDerivedFields(copy);
        currentDocument.getGroundBoxes().add(copy);
        String key = "groundBox:" + (currentDocument.getGroundBoxes().size() - 1);
        rebuildSceneBrowser(key);
        rerender();
        statusLabel.setText("Pasted ground box at " + lastTerrainPick.label());
    }

    private void rotateSelectedGroundBox() {
        if (!ensureTrackEditable("This track is view-only. Ground box editing is disabled.")) {
            return;
        }
        TrackGroundBox groundBox = selectedGroundBox();
        if (groundBox == null) {
            return;
        }
        int width = groundBox.getWidth();
        groundBox.setWidth(groundBox.getHeight());
        groundBox.setHeight(width);
        groundBoxEditService.transformTextures(groundBox, true);
        groundBoxEditService.updateDerivedFields(groundBox);
        applyObjectChanges(currentSelectedKey(), "Rotated ground box");
    }

    private void mirrorSelectedGroundBox() {
        if (!ensureTrackEditable("This track is view-only. Ground box editing is disabled.")) {
            return;
        }
        TrackGroundBox groundBox = selectedGroundBox();
        if (groundBox == null) {
            return;
        }
        groundBoxEditService.transformTextures(groundBox, false);
        applyObjectChanges(currentSelectedKey(), "Mirrored ground box textures");
    }

    private boolean nudgeSelectedObjectXY(int dx, int dy) {
        if (!ensureTrackEditable("This track is view-only. Object editing is disabled.")) {
            return false;
        }
        SceneItem selected = sceneList.getSelectedValue();
        if (selected == null) {
            return false;
        }
        if (selected.target() instanceof TrackBox box) {
            int[] position = box.getPosition();
            box.setPosition(new int[] {
                clampInt(position[0] + dx, 0, activeTrackWorldExtent()),
                clampInt(position[1] + dy, 0, activeTrackWorldExtent()),
                position[2]
            });
            applyObjectChanges(selected.key(), "Moved " + selected.title());
            return true;
        }
        if (selected.target() instanceof TrackGroundBox groundBox) {
            int cellDx = Integer.compare(dx, 0);
            int cellDy = Integer.compare(dy, 0);
            int gMax = activeTerrainGridCells() - 1;
            groundBox.setX(clampInt(groundBox.getX() + cellDx, 0, gMax));
            groundBox.setY(clampInt(groundBox.getY() + cellDy, 0, gMax));
            groundBoxEditService.updateDerivedFields(groundBox);
            applyObjectChanges(selected.key(), "Moved " + selected.title());
            return true;
        }
        return false;
    }

    private boolean nudgeSelectedObjectZ(int step, int direction) {
        if (!ensureTrackEditable("This track is view-only. Object editing is disabled.")) {
            return false;
        }
        SceneItem selected = sceneList.getSelectedValue();
        if (selected == null) {
            return false;
        }
        int delta = step * direction;
        if (selected.target() instanceof TrackBox box) {
            int[] position = box.getPosition();
            box.setPosition(new int[] { position[0], position[1], clampInt(position[2] + delta, -4096, 8192) });
            applyObjectChanges(selected.key(), "Changed altitude for " + selected.title());
            return true;
        }
        if (selected.target() instanceof TrackGroundBox groundBox) {
            groundBox.setLower(clampInt(groundBox.getLower() + delta, -4096, 8192));
            groundBox.setUpper(clampInt(groundBox.getUpper() + delta, -4096, 8192));
            groundBoxEditService.updateDerivedFields(groundBox);
            applyObjectChanges(selected.key(), "Changed altitude for " + selected.title());
            return true;
        }
        return false;
    }

    private boolean nudgeSelectedBoxAngle(String axis, double delta) {
        SceneItem selected = sceneList.getSelectedValue();
        if (selected == null || !(selected.target() instanceof TrackBox box)) {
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
        if (!ensureTrackEditable("This track is view-only. Object editing is disabled.")) {
            return false;
        }
        SceneItem selected = sceneList.getSelectedValue();
        if (selected == null || !(selected.target() instanceof TrackBox box)) {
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
        texturePaintService.paintTextureRectangle(
                currentDocument.getTerrain(),
                activeTerrainGridCells(),
                lastTerrainPick.gridX(),
                lastTerrainPick.gridY(),
                paintWidth(),
                paintHeight(),
                textureIndex);
        texturesModeButton.setSelected(true);
        rerender();
        statusLabel.setText("Painted " + lastTerrainPick.label() + " with " + selectedPaintTextureName);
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
            if (appliedModel != null && selected != null && selected.target() instanceof TrackBox box) {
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

    private String pickModelName() {
        if (currentDocument == null) {
            return null;
        }
        java.util.List<String> names = currentDocument.getModels().stream()
                .map(TrackModel::getName)
                .filter(n -> n != null && !n.isBlank())
                .distinct()
                .sorted()
                .collect(java.util.stream.Collectors.toList());
        if (names.isEmpty()) {
            JOptionPane.showMessageDialog(this, "No models loaded. Use the Models dialog to load models first.");
            return null;
        }
        JList<String> list = new JList<>(names.toArray(new String[0]));
        list.setSelectionMode(javax.swing.ListSelectionModel.SINGLE_SELECTION);
        JScrollPane scroll = new JScrollPane(list);
        scroll.setPreferredSize(new Dimension(280, 200));
        int result = JOptionPane.showConfirmDialog(this, scroll, "Select Model", JOptionPane.OK_CANCEL_OPTION);
        if (result == JOptionPane.OK_OPTION) {
            return list.getSelectedValue();
        }
        return null;
    }

    private void showPatternsDialog() {
        PatternsDialog dialog = new PatternsDialog(
                this,
                currentPatternPath != null ? currentPatternPath : defaultPatternPath(),
                pattern -> {
                    selectedPaintPattern = pattern;
                    statusLabel.setText("Pattern selected for paint: " + pattern.getName());
                });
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
                "%s BETA v%s (May 12 2026) by Kmaster%nBased on the work of Traxx team%n(c)1997 SoftParts%n(c)2005 Richard Borchard III%nwww.mtm2.com%n",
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
                  Numpad 2/4/6/8: same as arrow keys for move or yaw
                  Numpad 3/9: same as Page Down/Page Up for pitch
                  Shift + Arrow keys: faster move or pan
                  Page Up / Page Down: pitch camera up / down
                  Home or 7: face north
                  2 / 8: move backward / forward
                  4 / 6: yaw left / right
                  3 / 9: pitch down / up
                  5: level pitch
                  < / >: strafe left / right

                Quick toggles (viewport focused)
                  F2: save camera bookmark (from camera controls)
                  F3: restore camera bookmark
                  F4: toggle lock view altitude
                  F5: toggle courses visibility
                  F6: toggle objects visibility
                  F7: toggle ground boxes visibility
                  F8: toggle water visibility
                  F9: toggle backdrop visibility

                Application
                  Ctrl+Z: Undo
                  Ctrl+Y: Redo

                Terrain (Single-point terrain tool, terrain cell picked)
                  S / X: raise / lower height at pick (only when that tool is active; otherwise S/X nudge the selected object)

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

        JTabbedPane content = new JTabbedPane();

        JPanel viewPanel = new JPanel();
        viewPanel.setLayout(new BoxLayout(viewPanel, BoxLayout.Y_AXIS));
        viewPanel.setAlignmentX(Component.LEFT_ALIGNMENT);
        viewPanel.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        JSlider dialogZoomSlider = new JSlider(zoomSlider.getMinimum(), zoomSlider.getMaximum(), zoomSlider.getValue());
        JLabel dialogZoomValueLabel = new JLabel(dialogZoomSlider.getValue() + "%");
        dialogZoomValueLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        dialogZoomSlider.addChangeListener(event -> dialogZoomValueLabel.setText(dialogZoomSlider.getValue() + "%"));
        JCheckBox dialogShowCourses = new JCheckBox("Courses", showCoursesCheckBox.isSelected());
        JCheckBox dialogShowObjects = new JCheckBox("Objects", showObjectsCheckBox.isSelected());
        JCheckBox dialogShowGroundBoxes = new JCheckBox("Ground boxes", showGroundBoxesCheckBox.isSelected());
        JCheckBox dialogShowModelGrid = new JCheckBox("Model grid", showModelGridCheckBox.isSelected());
        JCheckBox dialogShowGroundBoxGrid = new JCheckBox("Ground box grid", showGroundBoxGridCheckBox.isSelected());
        JCheckBox dialogTerrainOccludesObjectAndGroundBoxGrids =
                new JCheckBox("Terrain-occlude object/groundbox grids", terrainOccludesObjectAndGroundBoxGridsCheckBox.isSelected());
        JCheckBox dialogShowSelectionText = new JCheckBox("Selection text", showSelectionText);
        JCheckBox dialogShowViewportCoordinateLabel =
                new JCheckBox("Show cell coordinates (3D viewport)", showViewportCoordinateLabel);
        JCheckBox dialogShowWater = new JCheckBox("Water", showWaterCheckBox.isSelected());
        JCheckBox dialogShowBackdrop = new JCheckBox("Backdrop", showBackdrop);
        JCheckBox dialogShowColliderBoxes = new JCheckBox("Collider boxes", showColliderBoxesCheckBox.isSelected());
        JCheckBox dialogShowShadows = new JCheckBox("Shadows", showShadowsCheckBox.isSelected());
        JCheckBox dialogShowHellbenderUnderground =
                new JCheckBox("Show Hellbender underground DEF objects", preferences.effectiveShowHellbenderUndergroundDefObjects());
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
        viewPanel.add(dialogTerrainOccludesObjectAndGroundBoxGrids);
        viewPanel.add(dialogShowSelectionText);
        viewPanel.add(dialogShowViewportCoordinateLabel);
        viewPanel.add(dialogShowWater);
        waterStylePanel.setAlignmentX(Component.LEFT_ALIGNMENT);
        viewPanel.add(waterStylePanel);
        viewPanel.add(dialogShowBackdrop);
        viewPanel.add(dialogShowColliderBoxes);
        viewPanel.add(dialogShowShadows);
        viewPanel.add(dialogShowHellbenderUnderground);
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
        cameraPanel.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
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
        foldersPanel.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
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

        JPanel autosavePanel = new JPanel(new GridLayout(0, 2, 8, 8));
        autosavePanel.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        JCheckBox dialogAutosaveEnabled = new JCheckBox("Enable autosave", preferences.autosaveEnabled());
        JSpinner dialogAutosaveInterval = integerSpinner(
                Math.max(1, Math.min(30, preferences.autosaveIntervalMinutes())), 1, 30, 1);
        JCheckBox dialogAutosaveKeepOriginal = new JCheckBox("Save to separate _autosave.txx", preferences.autosaveKeepOriginal());
        autosavePanel.add(dialogAutosaveEnabled);
        autosavePanel.add(new JLabel(""));
        autosavePanel.add(new JLabel("Interval (minutes)"));
        autosavePanel.add(dialogAutosaveInterval);
        autosavePanel.add(dialogAutosaveKeepOriginal);
        autosavePanel.add(new JLabel(""));

        JPanel cameraWrapper = new JPanel(new BorderLayout());
        cameraWrapper.add(cameraPanel, BorderLayout.NORTH);
        JPanel foldersWrapper = new JPanel(new BorderLayout());
        foldersWrapper.add(foldersPanel, BorderLayout.NORTH);
        JPanel autosaveWrapper = new JPanel(new BorderLayout());
        autosaveWrapper.add(autosavePanel, BorderLayout.NORTH);

        Color[] dialogSkyTop = {new Color(viewportColors.skyTop(), true)};
        Color[] dialogSkyBottom = {new Color(viewportColors.skyBottom(), true)};
        Color[] dialogTopDownGrid = {new Color(viewportColors.topDownGrid(), true)};
        Color[] dialogTerrainWire = {new Color(viewportColors.terrainWire(), true)};
        Color[] dialogObjOutline = {new Color(viewportColors.objOutline(), true)};
        Color[] dialogCourse = {new Color(viewportColors.course(), true)};
        JPanel colorsPanel = new JPanel(new GridLayout(0, 2, 6, 6));
        colorsPanel.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        colorsPanel.add(new JLabel("Sky top (3D)"));
        colorsPanel.add(colorPickerButton(dialog, "Sky top", dialogSkyTop));
        colorsPanel.add(new JLabel("Sky bottom (3D)"));
        colorsPanel.add(colorPickerButton(dialog, "Sky bottom", dialogSkyBottom));
        colorsPanel.add(new JLabel("Grid (top-down)"));
        colorsPanel.add(colorPickerButton(dialog, "Grid (top-down)", dialogTopDownGrid));
        colorsPanel.add(new JLabel("Terrain wire (3D)"));
        colorsPanel.add(colorPickerButton(dialog, "Terrain wire", dialogTerrainWire));
        colorsPanel.add(new JLabel("Object outline"));
        colorsPanel.add(colorPickerButton(dialog, "Object outline", dialogObjOutline));
        colorsPanel.add(new JLabel("Course line"));
        colorsPanel.add(colorPickerButton(dialog, "Course line", dialogCourse));
        JPanel colorsWrapper = new JPanel(new BorderLayout());
        colorsWrapper.add(colorsPanel, BorderLayout.NORTH);

        content.addTab("View", new JScrollPane(viewPanel));
        content.addTab("Camera", cameraWrapper);
        content.addTab("Folders", foldersWrapper);
        content.addTab("Autosave", autosaveWrapper);
        content.addTab("Colors", colorsWrapper);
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
            terrainOccludesObjectAndGroundBoxGridsCheckBox.setSelected(
                    dialogTerrainOccludesObjectAndGroundBoxGrids.isSelected());
            showSelectionText = dialogShowSelectionText.isSelected();
            showViewportCoordinateLabel = dialogShowViewportCoordinateLabel.isSelected();
            viewportPanel.setSelectionOverlayVisible(showViewportCoordinateLabel);
            showWaterCheckBox.setSelected(dialogShowWater.isSelected());
            waterRenderStyle = dialogWaterFlat.isSelected()
                    ? ViewportDefinition.WaterRenderStyle.FLAT_BLUE_GRID
                    : ViewportDefinition.WaterRenderStyle.TEXTURED_TINT;
            showBackdrop = dialogShowBackdrop.isSelected();
            showColliderBoxesCheckBox.setSelected(dialogShowColliderBoxes.isSelected());
            showShadowsCheckBox.setSelected(dialogShowShadows.isSelected());
            applyLighting();
            showHellbenderUndergroundDefObjects = dialogShowHellbenderUnderground.isSelected();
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
            autosaveEnabled = dialogAutosaveEnabled.isSelected();
            autosaveIntervalMinutes = ((Number) dialogAutosaveInterval.getValue()).intValue();
            autosaveKeepOriginal = dialogAutosaveKeepOriginal.isSelected();
            applyAutosaveTimer();
            viewportColors = new ViewportColors(
                    dialogSkyTop[0].getRGB(),
                    dialogSkyBottom[0].getRGB(),
                    dialogTopDownGrid[0].getRGB(),
                    dialogTerrainWire[0].getRGB(),
                    dialogObjOutline[0].getRGB(),
                    dialogCourse[0].getRGB());
            renderer.setViewportColors(viewportColors);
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
            case TERMINAL_VELOCITY -> "TV / Fury³";
            case HELLBENDER -> "Hellbender";
            case UNKNOWN -> "Unknown";
        };
        String type = TrackRaceTypeUi.displayName(currentDocument);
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
        batchingCameraControlUpdate = true;
        try {
            cameraXSpinner.setValue(defaults.cameraX());
            cameraYSpinner.setValue(defaults.cameraY());
            cameraZSpinner.setValue(defaults.cameraZ());
            yawSpinner.setValue((double) defaults.yawDegrees());
            pitchSpinner.setValue((double) defaults.pitchDegrees());
            zoomSlider.setValue(60);
            perspectiveModeButton.setSelected(true);
        } finally {
            batchingCameraControlUpdate = false;
        }
    }

    private void setProjectionMode(boolean perspective) {
        perspectiveModeButton.setSelected(perspective);
        topDownModeButton.setSelected(!perspective);
        perspectiveToolButton.setEnabled(!perspective);
        topDownToolButton.setEnabled(perspective);
        terrainModeButton.setEnabled(perspective);
        texturesModeButton.setEnabled(perspective);
        courseModeButton.setEnabled(perspective);
        objectsModeButton.setEnabled(perspective);
        groundBoxesModeButton.setEnabled(perspective);
        if (!perspective) {
            mapCoursesCheckBox.setSelected(showCoursesCheckBox.isSelected());
            mapObjectsCheckBox.setSelected(showObjectsCheckBox.isSelected());
            mapGroundBoxesCheckBox.setSelected(showGroundBoxesCheckBox.isSelected());
            mapWaterCheckBox.setSelected(showWaterCheckBox.isSelected());
        } else {
            showCoursesCheckBox.setSelected(mapCoursesCheckBox.isSelected());
            showObjectsCheckBox.setSelected(mapObjectsCheckBox.isSelected());
            showGroundBoxesCheckBox.setSelected(mapGroundBoxesCheckBox.isSelected());
            showWaterCheckBox.setSelected(mapWaterCheckBox.isSelected());
        }
        updateModePanelsVisibility();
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
        if (currentEditorMode() != ViewportDefinition.EditorMode.GROUND_BOXES) {
            hoveredGroundBoxIndex = -1;
            hoveredGroundBoxFaceIndex = -1;
        }
        updateModePanelsVisibility();
        rerender();
    }

    private void updateModePanelsVisibility() {
        boolean topDown = topDownModeButton.isSelected();
        if (mapViewSection != null) {
            mapViewSection.setVisible(topDown);
        }
        if (viewSection != null) {
            viewSection.setVisible(!topDown);
        }
        if (cameraSection != null) {
            cameraSection.setVisible(!topDown);
        }
        if (topDown) {
            if (courseSection != null) courseSection.setVisible(false);
            if (terrainSection != null) terrainSection.setVisible(false);
            if (sceneSection != null) sceneSection.setVisible(false);
            if (groundBoxSection != null) groundBoxSection.setVisible(false);
            if (paintSection != null) paintSection.setVisible(false);
            return;
        }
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
                if (currentTerrainTool() == TerrainBrushTool.SINGLE) {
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
                setTerrainCellCursor(viewport, pick);
            } else {
                viewportPanel.setCellOverlay(null, null, null, null);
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
                setTerrainCellCursor(viewport, pick, terrainToolWidth(), terrainToolHeight());
            }
            return;
        }
        hoveredCourseEndpoint = null;
        viewportPanel.setCourseEditOverlay(null, null, null, null, null, null);
        viewportPanel.setTerrainEditOverlay(null, null, null, null, null, null, null, null);
        if (currentDocument != null && frameX >= 0 && frameY >= 0
                && currentEditorMode() == ViewportDefinition.EditorMode.OBJECTS) {
            ViewportDefinition viewport = createCurrentViewport();
            TerrainPick pick = pickTerrain(viewport, frameX, frameY);
            if (pick != null) {
                lastTerrainPick = pick;
                setTerrainCellCursor(viewport, pick);
            } else {
                viewportPanel.setCellOverlay(null, null, null, null);
            }
            return;
        }
        if (currentDocument != null && frameX >= 0 && frameY >= 0
                && currentEditorMode() == ViewportDefinition.EditorMode.GROUND_BOXES) {
            ViewportDefinition viewport = createCurrentViewport();
            // Face-level picking takes priority over terrain cursor
            int bestBoxIdx = -1;
            int bestFaceIdx = -1;
            float bestBoxDist = Float.MAX_VALUE;
            List<TrackGroundBox> boxes = currentDocument.getGroundBoxes();
            for (int i = 0; i < boxes.size(); i++) {
                TrackGroundBox gb = boxes.get(i);
                int faceIdx = GroundBoxPickSupport.screenPickFace(viewport, gb, frameX, frameY);
                if (faceIdx < 0) {
                    continue;
                }
                int cx = (gb.getX() + gb.getWidth() / 2) * ViewportDefinition.GRID_CELL_SIZE;
                int cy = (gb.getY() + gb.getHeight() / 2) * ViewportDefinition.GRID_CELL_SIZE;
                int cz = Math.round((gb.getLower() + gb.getUpper()) / 2.0f * 3.0f);
                float dx = viewport.cameraWorldX() - cx;
                float dy = viewport.cameraWorldY() - cy;
                float dz = viewport.cameraWorldZ() - cz;
                float dist = dx * dx + dy * dy + dz * dz;
                if (dist < bestBoxDist) {
                    bestBoxDist = dist;
                    bestBoxIdx = i;
                    bestFaceIdx = faceIdx;
                }
            }
            if (bestBoxIdx >= 0) {
                hoveredGroundBoxIndex = bestBoxIdx;
                hoveredGroundBoxFaceIndex = bestFaceIdx;
                drawGroundBoxFaceHighlight(viewport, boxes.get(bestBoxIdx), bestFaceIdx);
                viewportPanel.setCellOverlay(null, null, null, null);
                return;
            }
            hoveredGroundBoxIndex = -1;
            hoveredGroundBoxFaceIndex = -1;
            viewportPanel.setTerrainEditOverlay(null, null, null, null, null, null, null, null);
            TerrainPick pick = pickTerrain(viewport, frameX, frameY);
            if (pick != null) {
                lastTerrainPick = pick;
                setTerrainCellCursor(viewport, pick);
            } else {
                viewportPanel.setCellOverlay(null, null, null, null);
            }
            return;
        }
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
        TrackCourseSegment segment = segmentFromEndpointPick(draggingCourseEndpoint);
        if (segment == null) {
            return;
        }
        // Use exact raw world position instead of cell center.
        int[] raw = rawWorldFromFrame(viewport, frameX, frameY);
        int exactX = raw != null ? raw[0] : pick.worldX();
        int exactY = raw != null ? raw[1] : pick.worldY();
        int[] point = new int[] { exactX, exactY, pick.altitude() };
        if (draggingCourseEndpoint.handle() == RenderViewportPanel.CourseEditHandle.START) {
            segment.setStart(point);
        } else {
            segment.setEnd(point);
        }
        rerender();
        refreshCourseEditOverlay(draggingCourseEndpoint);
    }

    private int[] rawWorldFromFrame(ViewportDefinition viewport, int frameX, int frameY) {
        int rawX, rawY;
        if (viewport.projectionMode() == ViewportDefinition.ProjectionMode.TOP_DOWN) {
            int halfW = viewport.visibleWorldWidth() / 2;
            int halfH = viewport.visibleWorldHeight() / 2;
            int minX = viewport.centerWorldX() - halfW;
            int maxX = viewport.centerWorldX() + halfW;
            int minY = viewport.centerWorldY() - halfH;
            int maxY = viewport.centerWorldY() + halfH;
            rawX = minX + Math.round((frameX / (float) Math.max(1, viewport.width() - 1)) * (maxX - minX));
            rawY = maxY - Math.round((frameY / (float) Math.max(1, viewport.height() - 1)) * (maxY - minY));
        } else {
            int[] ground = perspectiveGroundIntersection(viewport, frameX, frameY);
            if (ground == null) {
                return null;
            }
            rawX = ground[0];
            rawY = ground[1];
        }
        int extent = activeTrackWorldExtent();
        return new int[] { clampInt(rawX, 0, extent - 1), clampInt(rawY, 0, extent - 1) };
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
        JMenuItem replace = menuItem("Replace", event -> replaceTextureArea());
        replace.setEnabled(currentLoadPolicy != null && currentLoadPolicy.isEditable());
        menu.add(replace);
        JMenuItem floodFill = menuItem("Flood Fill", event -> floodFillTextureAt());
        floodFill.setEnabled(currentLoadPolicy != null && currentLoadPolicy.isEditable());
        menu.add(floodFill);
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
        JMenuItem raiseLower = menuItem("Raise/Lower", event -> showRaiseLowerTerrainDialog());
        raiseLower.setEnabled(currentLoadPolicy != null && currentLoadPolicy.isEditable());
        menu.add(raiseLower);
        menu.addSeparator();
        menu.add(menuItem("Copy Terrain as Bitmap", event -> copyTerrainAsBitmap()));
        JMenuItem pasteTerrain = menuItem("Paste Terrain Bitmap", event -> pasteTerrainBitmap());
        pasteTerrain.setEnabled(currentLoadPolicy != null && currentLoadPolicy.isEditable());
        menu.add(pasteTerrain);
        menu.show(viewportPanel, panelX, panelY);
    }

    private void showObjectContextMenu(int panelX, int panelY, boolean hasTerrainPick) {
        SceneItem selected = sceneList.getSelectedValue();
        boolean hasObject = selected != null
                && (selected.target() instanceof TrackBox
                || selected.target() instanceof TrackTruck);
        boolean editable = currentLoadPolicy != null && currentLoadPolicy.isEditable();
        JPopupMenu menu = new JPopupMenu();
        JMenuItem insert = menuItem("Insert", event -> insertBoxAtLastPick());
        insert.setEnabled(editable && hasTerrainPick);
        menu.add(insert);
        JMenuItem delete = menuItem("Delete", event -> deleteSelectedObject());
        delete.setEnabled(editable && hasObject);
        menu.add(delete);
        menu.addSeparator();
        JMenuItem properties = menuItem("Properties", event -> showSelectedObjectProperties());
        properties.setEnabled(editable && selected != null);
        menu.add(properties);
        menu.addSeparator();
        JMenuItem copy = menuItem("Copy Object", event -> copySelectedObject());
        copy.setEnabled(selected != null && selected.target() instanceof TrackBox);
        menu.add(copy);
        JMenuItem paste = menuItem("Paste Object", event -> pasteObjectAtLastPick());
        paste.setEnabled(editable && objectClipboard != null && hasTerrainPick);
        menu.add(paste);
        menu.addSeparator();
        menu.add(menuItem("Display Models Box", event -> showModelViewer()));
        menu.show(viewportPanel, panelX, panelY);
    }

    private void showGroundBoxContextMenu(int panelX, int panelY, boolean hasTerrainPick, boolean hasGroundBox) {
        boolean editable = currentLoadPolicy != null && currentLoadPolicy.isEditable();
        JPopupMenu menu = new JPopupMenu();
        JMenuItem insert = menuItem("Insert", event -> insertGroundBoxAtLastPick());
        insert.setEnabled(editable && hasTerrainPick);
        menu.add(insert);
        JMenuItem delete = menuItem("Delete", event -> deleteSelectedGroundBox());
        delete.setEnabled(editable && hasGroundBox);
        menu.add(delete);
        menu.addSeparator();
        JMenuItem rotate = menuItem("Rotate 90 deg", event -> rotateSelectedGroundBox());
        rotate.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_R, 0));
        rotate.setEnabled(editable && hasGroundBox);
        menu.add(rotate);
        JMenuItem mirror = menuItem("Mirror", event -> mirrorSelectedGroundBox());
        mirror.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_M, 0));
        mirror.setEnabled(editable && hasGroundBox);
        menu.add(mirror);
        menu.addSeparator();
        JMenuItem cut = menuItem("Cut Box", event -> cutSelectedGroundBox());
        cut.setEnabled(editable && hasGroundBox);
        menu.add(cut);
        JMenuItem copy = menuItem("Copy Box", event -> copySelectedGroundBox());
        copy.setEnabled(hasGroundBox);
        menu.add(copy);
        JMenuItem paste = menuItem("Paste Box", event -> pasteGroundBoxAtLastPick());
        paste.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_V, java.awt.event.InputEvent.CTRL_DOWN_MASK));
        paste.setEnabled(editable && groundBoxClipboard != null && hasTerrainPick);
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
        boolean editable = currentLoadPolicy != null && currentLoadPolicy.isEditable();
        JPopupMenu menu = new JPopupMenu();
        JMenuItem insert = menuItem("Insert Segment", event -> insertCourseSegmentAtLastPick());
        insert.setEnabled(editable && hasTerrainPick);
        menu.add(insert);
        JMenuItem delete = menuItem("Delete Segment", event -> deleteCourseSegment(segmentPick));
        delete.setEnabled(editable && segmentPick != null);
        menu.add(delete);
        JMenuItem reverse = menuItem("Reverse", event -> reverseCourseSegment(segmentPick));
        reverse.setEnabled(editable && segmentPick != null);
        menu.add(reverse);
        JMenuItem speedLimit = menuItem("Speed Limit", event -> editCourseSegmentSpeedLimit(segmentPick));
        speedLimit.setEnabled(editable && segmentPick != null);
        menu.add(speedLimit);
        menu.addSeparator();
        JMenuItem generate = menuItem("Generate from Main", event -> generateSelectedCourseFromMain());
        generate.setEnabled(editable && currentDocument != null && selectedCourseIndex > 0
                && !currentDocument.getPrimaryCourse().getSegments().isEmpty());
        menu.add(generate);
        JMenuItem deleteAll = menuItem("Delete All Segments", event -> deleteAllSegmentsFromSelectedCourse());
        TrackCourse selectedCourse = courseForReading(selectedCourseIndex);
        deleteAll.setEnabled(editable && selectedCourse != null && !selectedCourse.getSegments().isEmpty());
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
                TrackGroundBox groundBox = currentDocument.getGroundBoxes().get(i);
                int distSq = GroundBoxPickSupport.screenPickDistanceSquared(viewport, groundBox, frameX, frameY);
                if (distSq == GroundBoxPickSupport.UNPICKABLE) {
                    continue;
                }
                best = nearerPick(best, new PickResult("groundBox:" + i, "Ground Box #" + i, distSq));
            }
        }
        if (best == null) {
            return null;
        }
        int maxDistSq = best.selectionKey().startsWith("groundBox:") ? GROUND_BOX_PICK_MAX_DIST_SQ : 18 * 18;
        return best.distanceSquared() <= maxDistSq ? best : null;
    }

    private CourseSegmentPick pickCourseSegment(ViewportDefinition viewport, int frameX, int frameY) {
        TrackCourse course = courseForReading(selectedCourseIndex);
        if (course == null) {
            return null;
        }
        CourseSegmentPick best = null;
        for (int i = 0; i < course.getSegments().size(); i++) {
            TrackCourseSegment segment = course.getSegments().get(i);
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
        TrackCourse course = courseForReading(selectedCourseIndex);
        if (course == null) {
            return null;
        }
        CourseEndpointPick best = null;
        for (int i = 0; i < course.getSegments().size(); i++) {
            TrackCourseSegment segment = course.getSegments().get(i);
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
            TrackCourseSegment segment,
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
        TrackCourseSegment segment = segmentFromCourseIndex(selectedCourseIndex, segmentIndex);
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
                : projectPerspective(viewport, position[0], position[1], position[2] * 3);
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
        if (currentDocument.getTerrain().getClrData() != null) {
            textureIndex = TerrainTextureIndexCodec.readTextureIndex(currentDocument, index);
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
        if (selected != null && selected.target() instanceof TrackGroundBox selectedBox
                && containsGroundBoxCell(selectedBox, gridX, gridY)) {
            return true;
        }
        for (int i = 0; i < currentDocument.getGroundBoxes().size(); i++) {
            TrackGroundBox box = currentDocument.getGroundBoxes().get(i);
            if (containsGroundBoxCell(box, gridX, gridY)) {
                selectSceneItemByKey("groundBox:" + i);
                return true;
            }
        }
        sceneList.clearSelection();
        updateInspector();
        return false;
    }

    private static boolean containsGroundBoxCell(TrackGroundBox box, int gridX, int gridY) {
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

    private void setTerrainCellCursor(ViewportDefinition viewport, TerrainPick pick) {
        setTerrainCellCursor(viewport, pick, 1, 1);
    }

    private void setTerrainCellCursor(ViewportDefinition viewport, TerrainPick pick, int brushW, int brushH) {
        int halfW = (brushW - 1) / 2;
        int halfH = (brushH - 1) / 2;
        int[][] cursor = projectPaintArea(viewport, pick.gridX() - halfW, pick.gridY() - halfH, brushW, brushH, true);
        if (cursor != null) {
            viewportPanel.setCellOverlay(cursor[0], cursor[1], new int[0], new int[0]);
        } else {
            viewportPanel.setCellOverlay(null, null, null, null);
        }
    }

    private void drawGroundBoxFaceHighlight(ViewportDefinition viewport, TrackGroundBox groundBox, int faceIndex) {
        int g = ViewportDefinition.GRID_CELL_SIZE;
        int minX = groundBox.getX() * g;
        int minY = groundBox.getY() * g;
        int maxX = minX + groundBox.getWidth() * g;
        int maxY = minY + groundBox.getHeight() * g;
        int lower = Math.round(groundBox.getLower() * 3.0f);
        int upper = Math.round(groundBox.getUpper() * 3.0f);
        // Prism corners: 0-3 at lower Z, 4-7 at upper Z (matches GroundBoxPickSupport layout)
        int[][] corners = {
            {minX, minY, lower}, {maxX, minY, lower}, {maxX, maxY, lower}, {minX, maxY, lower},
            {minX, minY, upper}, {maxX, minY, upper}, {maxX, maxY, upper}, {minX, maxY, upper}
        };
        int[] verts = GROUND_BOX_FACE_VERTS[faceIndex];
        int[][] screenPts = new int[4][];
        for (int i = 0; i < 4; i++) {
            int[] w = corners[verts[i]];
            screenPts[i] = viewport.projectionMode() == ViewportDefinition.ProjectionMode.TOP_DOWN
                    ? projectTopDown(viewport, w[0], w[1])
                    : projectPerspective(viewport, w[0], w[1], w[2]);
            if (screenPts[i] == null) {
                viewportPanel.setTerrainEditOverlay(null, null, null, null, null, null, null, null);
                return;
            }
        }
        // 4 segments forming the face quad outline: 0→1, 1→2, 2→3, 3→0
        int[] x1 = {screenPts[0][0], screenPts[1][0], screenPts[2][0], screenPts[3][0]};
        int[] y1 = {screenPts[0][1], screenPts[1][1], screenPts[2][1], screenPts[3][1]};
        int[] x2 = {screenPts[1][0], screenPts[2][0], screenPts[3][0], screenPts[0][0]};
        int[] y2 = {screenPts[1][1], screenPts[2][1], screenPts[3][1], screenPts[0][1]};
        viewportPanel.setTerrainEditOverlay(x1, y1, x2, y2, new int[0], new int[0], new String[0], new Color[0]);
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
        texturePaintService.transformTerrainTextureRectangle(
                currentDocument.getTerrain(),
                activeTerrainGridCells(),
                lastTerrainPick.gridX(),
                lastTerrainPick.gridY(),
                areaWidth,
                areaHeight,
                rotate);
        rerender();
    }

    private void copyTextureArea() {
        if (lastTerrainPick == null || currentDocument == null) {
            return;
        }
        textureAreaClipboardWidth = paintWidth();
        textureAreaClipboardHeight = paintHeight();
        textureAreaClipboard = texturePaintService.copyTerrainTextureWords(
                currentDocument.getTerrain(),
                activeTerrainGridCells(),
                lastTerrainPick.gridX(),
                lastTerrainPick.gridY(),
                textureAreaClipboardWidth,
                textureAreaClipboardHeight);
        statusLabel.setText("Copied texture area " + textureAreaClipboardWidth + "x" + textureAreaClipboardHeight);
    }

    private void pasteTextureArea() {
        if (lastTerrainPick == null || textureAreaClipboard == null) {
            return;
        }
        texturePaintService.pasteTerrainTextureWords(
                currentDocument.getTerrain(),
                activeTerrainGridCells(),
                lastTerrainPick.gridX(),
                lastTerrainPick.gridY(),
                textureAreaClipboard,
                textureAreaClipboardWidth,
                textureAreaClipboardHeight);
        rerender();
        statusLabel.setText("Pasted texture area");
    }

    private void copyTerrainArea() {
        if (currentDocument == null || lastTerrainPick == null) {
            return;
        }
        TerrainEditBrushGrid editGrid = makeTerrainEditGrid();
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
        if (!ensureTrackEditable("This track is view-only. Terrain editing is disabled.")) {
            return;
        }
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
        if (!ensureTrackEditable("This track is view-only. Terrain editing is disabled.")) {
            return;
        }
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

    private void floodFillTextureAt() {
        if (!ensureTrackEditable("This track is view-only. Texture painting is disabled.")) {
            return;
        }
        int textureIndex = selectedPaintTextureIndex();
        if (lastTerrainPick == null || textureIndex < 0) {
            showPlaceholder("Select a paint texture first.");
            return;
        }
        byte[] clrBefore = clrSnapshot();
        texturePaintService.floodFillTexture(
                currentDocument.getTerrain(),
                activeTerrainGridCells(),
                lastTerrainPick.gridX(),
                lastTerrainPick.gridY(),
                textureIndex);
        byte[] clrAfter = clrSnapshot();
        commandHistory.push("Flood Fill",
                () -> { restoreClr(clrAfter); rerender(); },
                () -> { restoreClr(clrBefore); rerender(); });
        rerender();
        statusLabel.setText("Flood filled with " + selectedPaintTextureName);
    }

    private byte[] clrSnapshot() {
        byte[] clr = currentDocument.getTerrain().getClrData();
        return clr != null ? clr.clone() : new byte[0];
    }

    private void restoreClr(byte[] snapshot) {
        currentDocument.getTerrain().setClrData(snapshot.length > 0 ? snapshot.clone() : null);
        renderer.invalidateTextureArgbCaches();
    }

    private void replaceTextureArea() {
        if (!ensureTrackEditable("This track is view-only. Texture painting is disabled.")) {
            return;
        }
        int textureIndex = selectedPaintTextureIndex();
        if (lastTerrainPick == null || textureIndex < 0) {
            showPlaceholder("Select a paint texture first.");
            return;
        }
        texturePaintService.paintTextureRectangle(
                currentDocument.getTerrain(),
                activeTerrainGridCells(),
                lastTerrainPick.gridX(),
                lastTerrainPick.gridY(),
                paintWidth(),
                paintHeight(),
                textureIndex);
        rerender();
        statusLabel.setText("Replaced area with " + selectedPaintTextureName);
    }

    private void updateTerrainToolControls() {
        boolean single = currentTerrainTool() == TerrainBrushTool.SINGLE;
        terrainWidthSpinner.setEnabled(!single);
        terrainHeightSpinner.setEnabled(!single);
    }

    private TerrainBrushTool currentTerrainTool() {
        ButtonModel model = terrainToolGroup.getSelection();
        if (model == null) {
            return TerrainBrushTool.RAISE;
        }
        for (java.util.Enumeration<javax.swing.AbstractButton> buttons = terrainToolGroup.getElements(); buttons.hasMoreElements();) {
            javax.swing.AbstractButton button = buttons.nextElement();
            if (button.getModel() == model) {
                Object tool = button.getClientProperty("terrainTool");
                return tool instanceof TerrainBrushTool terrainTool ? terrainTool : TerrainBrushTool.RAISE;
            }
        }
        return TerrainBrushTool.RAISE;
    }

    private void updateTerrainPreview() {
        if (currentDocument != null && currentEditorMode() == ViewportDefinition.EditorMode.TERRAIN) {
            TerrainPick pick = currentTerrainTool() == TerrainBrushTool.SINGLE && singlePointTerrainPick != null
                    ? singlePointTerrainPick
                    : lastTerrainPick;
            if (pick != null) {
                updateTerrainPreview(createCurrentViewport(), pick);
            }
        }
    }

    private void updateTerrainPreview(ViewportDefinition viewport, TerrainPick pick) {
        TerrainEditBrushGrid editGrid = makeTerrainEditGrid();
        TerrainBrushTool tool = currentTerrainTool();
        if (tool == TerrainBrushTool.SINGLE) {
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
        int labelCount = tool == TerrainBrushTool.BUMPS || tool == TerrainBrushTool.SMOOTH ? 1 : 2;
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
                addPreviewLine(lines, projected, resultProjected);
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
        int currentHeight = terrainHeight(pick.gridX(), pick.gridY());
        int[] projected = projectTerrainPreviewVertex(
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
                new int[] { projected[1] - 10 },
                new String[] { Integer.toString(currentHeight) },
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

    private int[] projectTerrainPreviewVertex(ViewportDefinition viewport, int gridX, int gridY, int z) {
        return projectTerrainPreviewWorld(
                viewport,
                gridX * ViewportDefinition.GRID_CELL_SIZE,
                gridY * ViewportDefinition.GRID_CELL_SIZE,
                z);
    }

    private int[] projectTerrainPreviewWorld(ViewportDefinition viewport, int worldX, int worldY, int z) {
        return viewport.projectionMode() == ViewportDefinition.ProjectionMode.TOP_DOWN
                ? projectTopDown(viewport, worldX, worldY)
                : projectPerspective(viewport, worldX, worldY, z + 6);
    }

    private int previewHeightForCell(int gridX, int gridY, int editX, int editY, TerrainEditBrushGrid editGrid) {
        return terrainEditService.previewBrushHeight(
                currentDocument.getTerrain(),
                activeTerrainGridCells(),
                currentTerrainTool(),
                gridX,
                gridY,
                editX,
                editY,
                editGrid,
                terrainAltitude());
    }

    private void applyTerrainToolAtPick(TerrainPick pick) {
        if (!ensureTrackEditable("This track is view-only. Terrain editing is disabled.")) {
            return;
        }
        terrainEditService.applyBrushToTerrain(
                currentDocument.getTerrain(),
                activeTerrainGridCells(),
                pick.gridX(),
                pick.gridY(),
                makeTerrainEditGrid(),
                currentTerrainTool(),
                terrainAltitude());
        rerender();
        updateTerrainPreview();
        statusLabel.setText("Applied " + currentTerrainTool().label() + " terrain tool");
    }

    private void applySinglePointTerrainEdit(int direction) {
        if (!ensureTrackEditable("This track is view-only. Terrain editing is disabled.")) {
            return;
        }
        if (currentDocument == null || currentTerrainTool() != TerrainBrushTool.SINGLE) {
            return;
        }
        if (singlePointTerrainPick == null) {
            statusLabel.setText("Click a terrain point first, then press S/X to raise/lower");
            return;
        }
        int delta = Math.max(1, Math.abs(terrainAltitude())) * direction;
        int gridX = singlePointTerrainPick.gridX();
        int gridY = singlePointTerrainPick.gridY();
        int gridCells = activeTerrainGridCells();
        int cellIndex = gridX + gridY * gridCells;
        int beforeHeight = currentDocument.getTerrain().sampleHeightByte(cellIndex);
        terrainEditService.applySinglePointDelta(currentDocument.getTerrain(), gridCells, gridX, gridY, delta);
        int afterHeight = currentDocument.getTerrain().sampleHeightByte(cellIndex);
        commandHistory.push("Terrain Edit",
                () -> { currentDocument.getTerrain().writeHeightByte(cellIndex, afterHeight); rerender(); },
                () -> { currentDocument.getTerrain().writeHeightByte(cellIndex, beforeHeight); rerender(); });
        singlePointTerrainPick = terrainPickAtCell(gridX, gridY);
        lastTerrainPick = singlePointTerrainPick;
        rerender();
        updateTerrainPreview();
        statusLabel.setText(singlePointTerrainPick.status());
    }

    private TerrainEditBrushGrid makeTerrainEditGrid() {
        return terrainEditService.buildBrushGrid(
                currentTerrainTool(),
                terrainToolWidth(),
                terrainToolHeight(),
                terrainOrientationSlider.getValue(),
                terrainCurvatureSlider.getValue(),
                terrainAltitude());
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

    private byte[] ensureRawTerrain() {
        return terrainEditService.ensureRawTerrain(currentDocument.getTerrain(), activeTerrainGridCells());
    }

    private void addCourseSegmentFromContextPick(TerrainPick pick) {
        TrackCourse course = activeCourseForEditing();
        TrackCourseSegment segment = new TrackCourseSegment();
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
        if (!ensureTrackEditable("This track is view-only. Course editing is disabled.")) {
            return;
        }
        if (lastTerrainPick == null) {
            showPlaceholder("Right-click a terrain cell to insert a course segment.");
            return;
        }
        addCourseSegmentFromContextPick(lastTerrainPick);
    }

    private void deleteCourseSegment(CourseSegmentPick pick) {
        if (!ensureTrackEditable("This track is view-only. Course editing is disabled.")) {
            return;
        }
        if (pick == null) {
            return;
        }
        TrackCourse course = courseForReading(pick.courseIndex());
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
        if (!ensureTrackEditable("This track is view-only. Course editing is disabled.")) {
            return;
        }
        if (pick == null) {
            return;
        }
        TrackCourseSegment segment = segmentFromPick(pick);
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
        if (!ensureTrackEditable("This track is view-only. Course editing is disabled.")) {
            return;
        }
        TrackCourseSegment segment = segmentFromPick(pick);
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
        if (!ensureTrackEditable("This track is view-only. Course editing is disabled.")) {
            return;
        }
        TrackCourse course = activeCourseForEditing();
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
        if (!ensureTrackEditable("This track is view-only. Course editing is disabled.")) {
            return;
        }
        if (currentDocument == null || selectedCourseIndex <= 0) {
            return;
        }
        TrackCourse main = currentDocument.getPrimaryCourse();
        TrackCourse target = activeCourseForEditing();
        courseEditService.generateVariantCourse(main, target);
        hoveredCourseEndpoint = null;
        draggingCourseEndpoint = null;
        selectedCourseEditSegmentIndex = target.getSegments().isEmpty() ? -1 : 0;
        viewportPanel.setCourseEditOverlay(null, null, null, null, null, null);
        rebuildCoursePanel();
        rerender();
        statusLabel.setText("Generated course " + selectedCourseIndex + " from main");
    }

    private TrackCourse activeCourseForEditing() {
        return courseForEditing(selectedCourseIndex);
    }

    private TrackCourse courseForEditing(int courseIndex) {
        return courseForIndex(courseIndex, true);
    }

    private TrackCourse courseForReading(int courseIndex) {
        return courseForIndex(courseIndex, false);
    }

    private TrackCourse courseForIndex(int courseIndex, boolean create) {
        if (courseIndex <= 0) {
            return currentDocument.getPrimaryCourse();
        }
        int extIndex = courseIndex - 1;
        if (!create && currentDocument.getExtendedCourses().size() <= extIndex) {
            return null;
        }
        while (currentDocument.getExtendedCourses().size() <= extIndex) {
            currentDocument.getExtendedCourses().add(new TrackCourse());
        }
        return currentDocument.getExtendedCourses().get(extIndex);
    }

    private TrackCourseSegment segmentFromPick(CourseSegmentPick pick) {
        if (pick == null) {
            return null;
        }
        TrackCourse course = courseForReading(pick.courseIndex());
        if (course == null) {
            return null;
        }
        if (pick.segmentIndex() < 0 || pick.segmentIndex() >= course.getSegments().size()) {
            return null;
        }
        return course.getSegments().get(pick.segmentIndex());
    }

    private TrackCourseSegment segmentFromEndpointPick(CourseEndpointPick pick) {
        if (pick == null) {
            return null;
        }
        return segmentFromCourseIndex(pick.courseIndex(), pick.segmentIndex());
    }

    private TrackCourseSegment segmentFromCourseIndex(int courseIndex, int segmentIndex) {
        TrackCourse course = courseForReading(courseIndex);
        if (course == null || segmentIndex < 0 || segmentIndex >= course.getSegments().size()) {
            return null;
        }
        return course.getSegments().get(segmentIndex);
    }

    private static String endpointLabel(RenderViewportPanel.CourseEditHandle handle) {
        return handle == RenderViewportPanel.CourseEditHandle.START ? "start" : "end";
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

    private void applyLighting() {
        if (showShadowsCheckBox.isSelected()) {
            renderer.setLighting(lightingDialog.getLightingSettings());
        } else {
            renderer.setLighting(new LightingSettings(5, 1.0f, 1.0f));
        }
        rerender();
    }

    private void updateObjectSubcontrols() {
        boolean objectsOn = showObjectsCheckBox.isSelected();
        showBillboardsCheckBox.setEnabled(objectsOn);
        showModelGridCheckBox.setEnabled(objectsOn);
        showColliderBoxesCheckBox.setEnabled(objectsOn);
    }

    private void rerender() {
        if (currentDocument == null) {
            viewportPanel.setEmptyMessage("Open a POD, TXX, or SIT file to begin.");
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
     * <p>
     * The grid-size slider (8–128) also controls draw distance in 3D: it interpolates between a small safe
     * near clip radius and the full geometric reach. Using {@code max(slider×cell, reach)} made {@code reach}
     * dominate on real tracks, so the slider had no visible effect while the default view is perspective.
     */
    private int computePerspectiveFarClipWorld() {
        if (currentDocument == null) {
            return ViewportDefinition.TRACK_WORLD_SIZE;
        }
        int extent = currentDocument.trackWorldExtent();
        float maxElev =
                currentDocument.getTerrain().getRawLegacyWholeMax() * 3.0f; // SoftwareMapRenderer.ALTITUDE_SCALE
        int camZ = ((Number) cameraZSpinner.getValue()).intValue();
        double reach = Math.hypot(extent, maxElev) + Math.abs(camZ) + 4096.0;
        int maxClip = Math.max(ViewportDefinition.GRID_CELL_SIZE * 16, (int) Math.ceil(reach));
        int minClip = Math.max(
                ViewportDefinition.GRID_CELL_SIZE * 16,
                visibleGridSlider.getMinimum() * ViewportDefinition.GRID_CELL_SIZE);
        int sliderSpan = visibleGridSlider.getMaximum() - visibleGridSlider.getMinimum();
        double t = sliderSpan <= 0 ? 1.0 : (visibleGridSlider.getValue() - visibleGridSlider.getMinimum()) / (double) sliderSpan;
        if (maxClip <= minClip) {
            return maxClip;
        }
        return minClip + (int) Math.round((maxClip - minClip) * t);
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
                    showBillboardsCheckBox.isSelected(),
                    showGroundBoxesCheckBox.isSelected(),
                    showModelGridCheckBox.isSelected(),
                    showGroundBoxGridCheckBox.isSelected(),
                    terrainOccludesObjectAndGroundBoxGridsCheckBox.isSelected(),
                    showSelectionText,
                    showWaterCheckBox.isSelected(),
                    waterRenderStyle,
                    showBackdrop,
                    selectedBoxIndex,
                    terrainGridExtentMode,
                    showColliderBoxesCheckBox.isSelected(),
                    preferences.effectiveShowHellbenderUndergroundDefObjects(),
                    displayGamma,
                    flightTerrainTextureRotationQuarterTurns());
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
                showBillboardsCheckBox.isSelected(),
                showGroundBoxesCheckBox.isSelected(),
                showModelGridCheckBox.isSelected(),
                showGroundBoxGridCheckBox.isSelected(),
                terrainOccludesObjectAndGroundBoxGridsCheckBox.isSelected(),
                showSelectionText,
                showWaterCheckBox.isSelected(),
                waterRenderStyle,
                showBackdrop,
                selectedBoxIndex,
                1,
                terrainGridExtentMode,
                showColliderBoxesCheckBox.isSelected(),
                preferences.effectiveShowHellbenderUndergroundDefObjects(),
                displayGamma,
                    flightTerrainTextureRotationQuarterTurns());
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
        int gMax = Math.max(0, g - 1);
        int x = clampInt(Math.round(((Number) cameraXSpinner.getValue()).intValue() / 64.0f), 0, gMax);
        int y = clampInt(Math.round(((Number) cameraYSpinner.getValue()).intValue() / 64.0f), 0, gMax);
        int z = clampInt(Math.round((((Number) cameraZSpinner.getValue()).intValue() / 8192.0f) * 768.0f), 0, 768);
        StringBuilder sb = new StringBuilder();
        sb.append("X ").append(x).append("  Y ").append(y).append("  Z ").append(z);
        cameraLocationLabel.setText(sb.toString());
    }

    private int flightTerrainTextureRotationQuarterTurns() {
        if (currentDocument == null
                || currentDocument.getTrackOrigin() != TrackDocument.TrackOrigin.TERMINAL_VELOCITY) {
            return 0;
        }
        return 3;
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
        currentLoadPolicy = result.loadPolicy() != null
                ? result.loadPolicy()
                : TrackLoadPolicy.editable(TrackLoadPolicy.SourceKind.TXX);
        commandHistory.clear();
        if (pendingConvertToMtm2) {
            pendingConvertToMtm2 = false;
            currentDocument.setTrackOrigin(TrackDocument.TrackOrigin.MTM2);
        }
        currentSource = path;
        currentTrackIndex = trackIndex;
        selectedCourseIndex = 0;
        refreshCameraSpinnerBoundsToMatchTrack();
        resetCameraToTrack();
        updateCameraLocationLabel();
        refreshLabels();
        rebuildCoursePanel();
        rebuildSceneBrowser();
        recordRecentTrackPath(path);
        updateEditingUiState();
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
        rebuildingSceneBrowser = true;
        try {
            sceneListModel.clear();
            if (currentDocument == null) {
                updateInspector();
                return;
            }

            if (currentDocument.getBackdrop() != null) {
                TrackModel backdrop = currentDocument.getBackdrop();
                sceneListModel.addElement(new SceneItem(
                        "backdrop",
                        "Background",
                        Objects.toString(backdrop.getName(), "<unnamed backdrop>"),
                        "Backdrop shell (" + backdrop.getPolygons().size() + " polygons)",
                        null,
                        backdrop));
            }

            for (int i = 0; i < currentDocument.getBoxes().size(); i++) {
                TrackBox box = currentDocument.getBoxes().get(i);
                String modelName = Objects.toString(box.getModelName(), "").trim();
                boolean emptyBox = modelName.isBlank();
                sceneListModel.addElement(new SceneItem(
                        "box:" + i,
                        "Model",
                        emptyBox ? "Box #" + i : modelName,
                        TrackBoxObjectType.label(box.getType()) + " (" + box.getType() + "), "
                                + formatPosition(box.getPosition()),
                        new int[] { box.getPosition()[0], box.getPosition()[1], box.getPosition()[2] },
                        box));
            }

            for (int i = 0; i < currentDocument.getRaceTrackSurfaces().size(); i++) {
                RaceTrackSurface surface = currentDocument.getRaceTrackSurfaces().get(i);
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
                TrackGroundBox box = currentDocument.getGroundBoxes().get(i);
                sceneListModel.addElement(new SceneItem(
                        "groundBox:" + i,
                        "Ground Box",
                        "#" + i + " " + box.getWidth() + "x" + box.getHeight(),
                        formatPosition(box.getMidX(), box.getMidY(), box.getMidZ()),
                        new int[] { box.getMidX(), box.getMidY(), box.getMidZ() },
                        box));
            }

            for (int i = 0; i < currentDocument.getTrucks().size(); i++) {
                TrackTruck truck = currentDocument.getTrucks().get(i);
                sceneListModel.addElement(new SceneItem(
                        "truck:" + i,
                        "Truck",
                        "#" + i + " " + Objects.toString(truck.getName(), "<unnamed truck>"),
                        "Course " + truck.getCourse() + ", " + formatPosition(truck.getPosition()),
                        new int[] { truck.getPosition()[0], truck.getPosition()[1], truck.getPosition()[2] },
                        truck));
            }

            for (int i = 0; i < currentDocument.getSounds().size(); i++) {
                TrackSound sound = currentDocument.getSounds().get(i);
                sceneListModel.addElement(new SceneItem(
                        "sound:" + i,
                        "Sound",
                        "#" + i + " " + Objects.toString(sound.getName(), "<unnamed sound>"),
                        "Flags " + sound.getFlags(),
                        null,
                        sound));
            }

            if (selectionKey == null || !selectSceneItemByKey(selectionKey)) {
                if (!sceneListModel.isEmpty()) {
                    sceneList.setSelectedIndex(0);
                }
            }
        } finally {
            rebuildingSceneBrowser = false;
        }
        updateInspector();
        rerender();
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
            int orbitDistance = selected.target() instanceof TrackBox box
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
                || selected.target() instanceof TrackBox
                || selected.target() instanceof RaceTrackSurface) {
            objectsModeButton.setSelected(true);
        } else if (selected.target() instanceof TrackGroundBox) {
            groundBoxesModeButton.setSelected(true);
        } else if (selected.target() instanceof TrackTruck) {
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
        return sb.toString();
    }

    private JPanel buildBoxPropertiesPanel(SceneItem selected, TrackBox box) {
        boolean editable = currentLoadPolicy != null && currentLoadPolicy.isEditable();
        JPanel panel = new JPanel(new BorderLayout(0, 6));
        JPanel form = new JPanel(new GridLayout(0, 2, 6, 6));
        JTextField modelNameField = new JTextField(Objects.toString(box.getModelName(), ""));
        JSpinner xSpinner = integerSpinner(box.getPosition()[0], 0, activeTrackWorldExtent(), 16);
        JSpinner ySpinner = integerSpinner(box.getPosition()[1], 0, activeTrackWorldExtent(), 16);
        JSpinner zSpinner = integerSpinner(box.getPosition()[2], -4096, 8192, 16);
        JSpinner lengthSpinner = integerSpinner(box.getLength(), 1, 4096, 1);
        JSpinner widthSpinner = integerSpinner(box.getWidth(), 1, 4096, 1);
        JSpinner heightSpinner = integerSpinner(box.getHeight(), 1, 4096, 1);
        JComboBox<String> typeCombo = new JComboBox<>(TrackBoxObjectType.comboLabels());
        typeCombo.setSelectedIndex(
                Math.max(0, Math.min(typeCombo.getItemCount() - 1, TrackBoxObjectType.storedTypeToComboIndex(box.getType()))));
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
        addFormRow(form, "Type", typeCombo);
        addFormRow(form, "Theta", thetaSpinner);
        addFormRow(form, "Phi", phiSpinner);
        addFormRow(form, "Psi", psiSpinner);
        panel.add(form, BorderLayout.CENTER);

        JButton apply = new JButton("Apply");
        apply.setEnabled(editable);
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
            box.setType(TrackBoxObjectType.comboIndexToStoredType(typeCombo.getSelectedIndex()));
            box.setTheta(((Number) thetaSpinner.getValue()).floatValue());
            box.setPhi(((Number) phiSpinner.getValue()).floatValue());
            box.setPsi(((Number) psiSpinner.getValue()).floatValue());
            applyObjectChanges(selected.key(), "Updated box properties");
            refocusViewportLater();
        });
        modelNameField.setEditable(editable);
        xSpinner.setEnabled(editable);
        ySpinner.setEnabled(editable);
        zSpinner.setEnabled(editable);
        lengthSpinner.setEnabled(editable);
        widthSpinner.setEnabled(editable);
        heightSpinner.setEnabled(editable);
        typeCombo.setEnabled(editable);
        thetaSpinner.setEnabled(editable);
        phiSpinner.setEnabled(editable);
        psiSpinner.setEnabled(editable);
        panel.add(apply, BorderLayout.SOUTH);
        return panel;
    }

    private JPanel buildTruckPropertiesPanel(SceneItem selected, TrackTruck truck) {
        boolean editable = currentLoadPolicy != null && currentLoadPolicy.isEditable();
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
        apply.setEnabled(editable);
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
        nameField.setEditable(editable);
        xSpinner.setEnabled(editable);
        ySpinner.setEnabled(editable);
        zSpinner.setEnabled(editable);
        courseSpinner.setEnabled(editable);
        thetaSpinner.setEnabled(editable);
        phiSpinner.setEnabled(editable);
        psiSpinner.setEnabled(editable);
        panel.add(apply, BorderLayout.SOUTH);
        return panel;
    }

    private JPanel buildGroundBoxPropertiesPanel(SceneItem selected, TrackGroundBox groundBox) {
        boolean editable = currentLoadPolicy != null && currentLoadPolicy.isEditable();
        JPanel panel = new JPanel(new BorderLayout(0, 6));
        JPanel form = new JPanel(new GridLayout(0, 2, 6, 6));
        JSpinner xSpinner = integerSpinner(groundBox.getX(), 0, activeTrackWorldExtent(), 16);
        JSpinner ySpinner = integerSpinner(groundBox.getY(), 0, activeTrackWorldExtent(), 16);
        JSpinner widthSpinner = integerSpinner(groundBox.getWidth(), 1, 4096, 1);
        JSpinner heightSpinner = integerSpinner(groundBox.getHeight(), 1, 4096, 1);
        JSpinner lowerSpinner = integerSpinner(groundBox.getLower(), -4096, 8192, 16);
        JSpinner upperSpinner = integerSpinner(groundBox.getUpper(), -4096, 8192, 16);
        ButtonGroup paintGroup = new ButtonGroup();
        JRadioButton paintFace = new JRadioButton("Paint Face", true);
        JRadioButton paintSides = new JRadioButton("Paint Sides");
        JRadioButton paintTopBottom = new JRadioButton("Paint Top/Bottom");
        JRadioButton paintAll = new JRadioButton("Paint All Faces");
        paintGroup.add(paintFace);
        paintGroup.add(paintSides);
        paintGroup.add(paintTopBottom);
        paintGroup.add(paintAll);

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
        paint.setEnabled(editable);
        paint.addActionListener(event -> {
            int mode = paintAll.isSelected() ? 3
                    : paintTopBottom.isSelected() ? 2
                    : paintSides.isSelected() ? 1
                    : 0;
            paintSelectedGroundBoxFaces(groundBox, mode, selected.key());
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
        apply.setEnabled(editable);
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
            groundBoxEditService.updateDerivedFields(groundBox);
            applyObjectChanges(selected.key(), "Updated ground box properties");
            refocusViewportLater();
        });
        buttons.add(apply);
        xSpinner.setEnabled(editable);
        ySpinner.setEnabled(editable);
        widthSpinner.setEnabled(editable);
        heightSpinner.setEnabled(editable);
        lowerSpinner.setEnabled(editable);
        upperSpinner.setEnabled(editable);
        paintFace.setEnabled(editable);
        paintSides.setEnabled(editable);
        paintTopBottom.setEnabled(editable);
        paintAll.setEnabled(editable);
        installViewportRefocus(paintFace);
        installViewportRefocus(paintSides);
        installViewportRefocus(paintTopBottom);
        installViewportRefocus(paintAll);
        panel.add(buttons, BorderLayout.SOUTH);
        return panel;
    }

    private void updateGroundBoxToolPanelFromSelection() {
        TrackGroundBox groundBox = selectedGroundBox();
        boolean editable = currentLoadPolicy != null && currentLoadPolicy.isEditable();
        syncingGroundBoxPanel = true;
        groundBoxPaintFaceRadio.setEnabled(editable);
        groundBoxPaintSidesRadio.setEnabled(editable);
        groundBoxPaintTopBottomRadio.setEnabled(editable);
        groundBoxPaintAllRadio.setEnabled(editable);
        groundBoxTopSpinner.setEnabled(editable);
        groundBoxBottomSpinner.setEnabled(editable);
        if (groundBox != null) {
            groundBoxTopSpinner.setValue(groundBox.getUpper());
            groundBoxBottomSpinner.setValue(groundBox.getLower());
        } else {
            groundBoxTopSpinner.setValue(0);
            groundBoxBottomSpinner.setValue(0);
        }
        syncingGroundBoxPanel = false;
    }

    private void applyGroundBoxTopBottomFromPanel() {
        if (!ensureTrackEditable("This track is view-only. Ground box editing is disabled.")) {
            return;
        }
        if (syncingGroundBoxPanel) {
            return;
        }
        TrackGroundBox groundBox = selectedGroundBox();
        if (groundBox == null) {
            return;
        }
        int top = ((Number) groundBoxTopSpinner.getValue()).intValue();
        int bottom = ((Number) groundBoxBottomSpinner.getValue()).intValue();
        groundBox.setUpper(top);
        groundBox.setLower(bottom);
        groundBoxEditService.updateDerivedFields(groundBox);
        applyObjectChanges(currentSelectedKey(), "Updated ground box height");
    }

    private void paintSelectedGroundBoxFromToolPanel() {
        if (!ensureTrackEditable("This track is view-only. Ground box editing is disabled.")) {
            return;
        }
        if (syncingGroundBoxPanel) {
            return;
        }
        TrackGroundBox groundBox = selectedGroundBox();
        if (groundBox == null) {
            return;
        }
        int mode = groundBoxPaintAllRadio.isSelected() ? 3
                : groundBoxPaintTopBottomRadio.isSelected() ? 2
                : groundBoxPaintSidesRadio.isSelected() ? 1
                : 0;
        paintSelectedGroundBoxFaces(groundBox, mode, currentSelectedKey());
    }

    // mode: 0=face(top), 1=sides(0-3), 2=top+bottom(4-5), 3=all(0-5)
    private void paintSelectedGroundBoxFaces(TrackGroundBox groundBox, int mode, String selectionKey) {
        int textureIndex = selectedPaintTextureIndex();
        if (textureIndex < 0) {
            showPlaceholder("Select a texture in the Textures viewer first.");
            return;
        }
        int[] faceTexture = groundBoxEditService.ensureFaceTexture(groundBox);
        switch (mode) {
            case 3 -> {
                for (int i = 0; i < faceTexture.length; i++) {
                    faceTexture[i] = groundBoxEditService.encodedTextureWithPreservedAlignment(faceTexture[i], textureIndex);
                }
            }
            case 2 -> {
                faceTexture[4] = groundBoxEditService.encodedTextureWithPreservedAlignment(faceTexture[4], textureIndex);
                faceTexture[5] = groundBoxEditService.encodedTextureWithPreservedAlignment(faceTexture[5], textureIndex);
            }
            case 1 -> {
                for (int i = 0; i < 4; i++) {
                    faceTexture[i] = groundBoxEditService.encodedTextureWithPreservedAlignment(faceTexture[i], textureIndex);
                }
            }
            default -> {
                faceTexture[4] = groundBoxEditService.encodedTextureWithPreservedAlignment(faceTexture[4], textureIndex);
            }
        }
        applyObjectChanges(selectionKey, "Painted ground box with " + selectedPaintTextureName);
    }

    private int parseSceneIndex(String key) {
        return selectionService.parseSceneIndex(key);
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
        terrainOccludesObjectAndGroundBoxGridsCheckBox.setSelected(preferences.terrainOccludesObjectAndGroundBoxGrids());
        updateObjectSubcontrols();
        showSelectionText = preferences.showSelectionText();
        showViewportCoordinateLabel = preferences.showViewportCoordinateLabel();
        viewportPanel.setSelectionOverlayVisible(showViewportCoordinateLabel);
        showWaterCheckBox.setSelected(preferences.showWater());
        showBackdrop = preferences.showBackdrop();
        showColliderBoxesCheckBox.setSelected(preferences.showColliderBoxes());
        showHellbenderUndergroundDefObjects = preferences.showHellbenderUndergroundDefObjects();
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
        autosaveEnabled = preferences.autosaveEnabled();
        autosaveIntervalMinutes = Math.max(1, Math.min(30, preferences.autosaveIntervalMinutes()));
        autosaveKeepOriginal = preferences.autosaveKeepOriginal();
        applyAutosaveTimer();
        int savedBrushW = preferences.terrainBrushWidth();
        int savedBrushH = preferences.terrainBrushHeight();
        if (savedBrushW >= 1 && savedBrushW <= 25) {
            terrainWidthSpinner.setValue(savedBrushW);
        }
        if (savedBrushH >= 1 && savedBrushH <= 25) {
            terrainHeightSpinner.setValue(savedBrushH);
        }
        viewportColors = new ViewportColors(
                preferences.colorSkyTop(),
                preferences.colorSkyBottom(),
                preferences.colorTopDownGrid(),
                preferences.colorTerrainWire(),
                preferences.colorObjOutline(),
                preferences.colorCourse());
        renderer.setViewportColors(viewportColors);
        syncSidebarSectionFromPreferences(
                sidebarViewToggle, sidebarViewBody, preferences.sidebarViewExpanded(), "View");
        syncSidebarSectionFromPreferences(
                sidebarCameraToggle, sidebarCameraBody, preferences.sidebarCameraExpanded(), "Camera");
        refreshRecentTracksMenu();
    }

    private void applyAutosaveTimer() {
        if (autosaveTimer != null) {
            autosaveTimer.stop();
            autosaveTimer = null;
        }
        if (autosaveEnabled && autosaveIntervalMinutes > 0) {
            int delayMs = autosaveIntervalMinutes * 60 * 1000;
            autosaveTimer = new Timer(delayMs, event -> performAutosave());
            autosaveTimer.setRepeats(true);
            autosaveTimer.start();
        }
    }

    private void performAutosave() {
        if (currentDocument == null || currentSource == null || !currentLoadPolicy.canSaveTxx()) {
            return;
        }
        try {
            Path savePath;
            if (autosaveKeepOriginal) {
                savePath = currentSource.resolveSibling(
                        currentSource.getFileName().toString().replaceFirst("(?i)\\.txx$", "") + "_autosave.txx");
            } else {
                savePath = currentSource;
            }
            fileService.saveTxx(currentDocument, savePath);
            statusLabel.setText("Autosaved to " + savePath.getFileName());
        } catch (IOException ex) {
            statusLabel.setText("Autosave failed: " + ex.getMessage());
        }
    }

    private static JSpinner integerSpinner(int value, int min, int max, int step) {
        return new JSpinner(new SpinnerNumberModel(value, min, max, step));
    }

    private static JSpinner doubleSpinner(double value, double min, double max, double step) {
        return new JSpinner(new SpinnerNumberModel(value, min, max, step));
    }

    private boolean ensureTrackEditable(String message) {
        if (currentLoadPolicy != null && currentLoadPolicy.isEditable()) {
            return true;
        }
        showPlaceholder(message);
        return false;
    }

    private void updateEditingUiState() {
        boolean editable = currentDocument != null && currentLoadPolicy != null && currentLoadPolicy.isEditable();
        boolean hasTrack = currentDocument != null;
        setButtonEnabledByText("Save", editable && currentLoadPolicy.canSaveTxx());
        setButtonEnabledByText("Components", hasTrack);
        setButtonEnabledByText("Write POD", editable && currentLoadPolicy.canWritePod());
        setMenuItemEnabledByText("Save TXX As...", editable && currentLoadPolicy.canSaveTxx());
        setMenuItemEnabledByText("Track Components...", hasTrack);
        setMenuItemEnabledByText("Write POD File...", editable && currentLoadPolicy.canWritePod());
        setMenuItemEnabledByText("Weather Mask...", hasTrack);
        setMenuItemEnabledByText("Random Terrain...", editable);
        setMenuItemEnabledByText("Palette...", hasTrack);
        setMenuItemEnabledByText("Texture Transitions...", hasTrack);
        setMenuItemEnabledByText("Paste Terrain Bitmap", editable);
        if (terrainSection != null) {
            setChildrenEnabled(terrainSection, editable);
        }
        if (groundBoxSection != null) {
            setChildrenEnabled(groundBoxSection, editable);
        }
        if (paintSection != null) {
            setChildrenEnabled(paintSection, editable);
        }
        applyAutosaveTimer();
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

    private void setChildrenEnabled(Component component, boolean enabled) {
        if (component == null) {
            return;
        }
        if (!(component instanceof JLabel)) {
            component.setEnabled(enabled);
        }
        if (component instanceof Container container) {
            for (Component child : container.getComponents()) {
                setChildrenEnabled(child, enabled);
            }
        }
    }

    private static JButton colorPickerButton(JDialog owner, String title, Color[] holder) {
        JButton btn = new JButton();
        btn.setBackground(holder[0]);
        btn.setOpaque(true);
        btn.addActionListener(e -> {
            Color chosen = javax.swing.JColorChooser.showDialog(owner, title, holder[0]);
            if (chosen != null) {
                holder[0] = chosen;
                btn.setBackground(chosen);
            }
        });
        return btn;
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
