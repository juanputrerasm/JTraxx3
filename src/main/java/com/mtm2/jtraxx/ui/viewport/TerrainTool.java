package com.mtm2.jtraxx.ui.viewport;

import com.mtm2.jtraxx.editor.CellArea;
import com.mtm2.jtraxx.editor.TerrainBrushTool;
import com.mtm2.jtraxx.editor.TerrainEditBrushGrid;
import com.mtm2.jtraxx.editor.TerrainEditService;
import com.mtm2.jtraxx.render.pick.ViewportPicker;
import com.mtm2.jtraxx.ui.panel.PictureClipboard;
import com.mtm2.jtraxx.ui.panel.Pointer;
import com.mtm2.jtraxx.ui.panel.ViewportOverlay;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferByte;
import java.util.EnumMap;
import java.util.Map;
import javax.swing.ButtonGroup;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JSlider;
import javax.swing.JSpinner;
import javax.swing.JToggleButton;
import javax.swing.SpinnerNumberModel;

/** Shapes the ground: a click presses the brush on it; Direct Edit moves the point under the mouse with S and X. */
public final class TerrainTool extends EditorTool {
    private static final int PREVIEW_LABELS = 7;
    private static final int DIRECT_REACH = 2;

    private final TerrainEditService service = new TerrainEditService();
    private final Map<TerrainBrushTool, JToggleButton> buttons = new EnumMap<>(TerrainBrushTool.class);
    private final JSpinner width = new JSpinner(new SpinnerNumberModel(5, 1, 25, 1));
    private final JSpinner height = new JSpinner(new SpinnerNumberModel(5, 1, 25, 1));
    private final JSpinner amplitude = new JSpinner(new SpinnerNumberModel(32, -255, 255, 1));
    private final JSlider orientation = new JSlider(0, 7, 0);
    private final JSlider curvature = new JSlider(0, 6, 3);
    private final JPanel panel = new JPanel(new BorderLayout(0, 6));

    private TerrainBrushTool tool = TerrainBrushTool.RAISE;
    /** The brushes, Plane and Direct Edit each keep their own amplitude. */
    private int brushAmplitude = 32;
    private int planeAmplitude = 100;
    private int directAmplitude = 1;
    /** Built again only when a setting changes, so that random bumps come out as the preview shows them. */
    private TerrainEditBrushGrid brush;
    private TerrainEditService.HeightBlock copied;
    private boolean settingControls;

    public TerrainTool(EditorHost host) {
        super(host);
        JPanel tools = new JPanel(new GridLayout(0, 2, 4, 4));
        ButtonGroup group = new ButtonGroup();
        for (TerrainBrushTool each : TerrainBrushTool.values()) {
            JToggleButton button =
                    new JToggleButton(each == TerrainBrushTool.SINGLE ? "Direct Edit" : each.label(), each == tool);
            button.addActionListener(event -> selectTool(each));
            group.add(button);
            buttons.put(each, button);
            tools.add(button);
        }
        JPanel form = new JPanel(new GridLayout(0, 2, 6, 6));
        row(form, "Width", width);
        row(form, "Height", height);
        row(form, "Altitude", amplitude);
        row(form, "Orientation", orientation);
        row(form, "Curvature", curvature);
        panel.add(tools, BorderLayout.NORTH);
        panel.add(form, BorderLayout.CENTER);
        for (JSpinner spinner : new JSpinner[] {width, height, amplitude}) {
            spinner.addChangeListener(event -> settingsChanged());
        }
        orientation.addChangeListener(event -> settingsChanged());
        curvature.addChangeListener(event -> settingsChanged());
    }

    private static void row(JPanel form, String label, JComponent control) {
        form.add(new JLabel(label));
        form.add(control);
    }

    @Override
    JComponent panel() {
        return panel;
    }

    public int brushWidth() {
        return (Integer) width.getValue();
    }

    public int brushHeight() {
        return (Integer) height.getValue();
    }

    public void setBrushSize(int newWidth, int newHeight) {
        width.setValue(Math.max(1, Math.min(25, newWidth)));
        height.setValue(Math.max(1, Math.min(25, newHeight)));
    }

    private void selectTool(TerrainBrushTool selected) {
        tool = selected;
        settingControls = true;
        amplitude.setValue(amplitude());
        settingControls = false;
        boolean direct = tool == TerrainBrushTool.SINGLE;
        width.setEnabled(!direct);
        height.setEnabled(!direct);
        settingsChanged();
    }

    private int amplitude() {
        return switch (tool) {
            case PLANE -> planeAmplitude;
            case SINGLE -> directAmplitude;
            default -> brushAmplitude;
        };
    }

    private void settingsChanged() {
        if (settingControls) {
            return;
        }
        int value = (Integer) amplitude.getValue();
        switch (tool) {
            case PLANE -> planeAmplitude = value;
            case SINGLE -> directAmplitude = value;
            default -> brushAmplitude = value;
        }
        brush = null;
        host.view().repaint();
    }

    private TerrainEditBrushGrid brush() {
        if (brush == null) {
            brush = service.buildBrushGrid(
                    tool, brushWidth(), brushHeight(), orientation.getValue(), curvature.getValue(), amplitude());
        }
        return brush;
    }

    @Override
    void press(Pointer pointer) {
        if (tool != TerrainBrushTool.SINGLE) {
            stamp();
        }
    }

    private void stamp() {
        if (ground == null) {
            return;
        }
        TerrainEditBrushGrid pressed = brush();
        change(tool.label() + " Terrain", () ->
                service.stamp(terrain(), tool, pressed, amplitude(), ground.vertexX(), ground.vertexY()));
    }

    private void moveVertex(int amount) {
        if (ground == null) {
            return;
        }
        TerrainEditBrushGrid point = new TerrainEditBrushGrid(1, 1, new int[] {amount});
        change("Direct Edit", () -> service.stamp(
                terrain(), TerrainBrushTool.SINGLE, point, amount, ground.vertexX(), ground.vertexY()));
    }

    @Override
    boolean key(int code, boolean shift, boolean control) {
        switch (code) {
            case KeyEvent.VK_TAB -> orientation.setValue((orientation.getValue() + 1) % 8);
            case KeyEvent.VK_MINUS -> curvature.setValue(curvature.getValue() - 1);
            case KeyEvent.VK_EQUALS, KeyEvent.VK_PLUS -> curvature.setValue(curvature.getValue() + 1);
            case KeyEvent.VK_X, KeyEvent.VK_OPEN_BRACKET -> raise(-1);
            case KeyEvent.VK_S, KeyEvent.VK_CLOSE_BRACKET -> raise(1);
            case KeyEvent.VK_C -> {
                if (!control) {
                    return false;
                }
                copyArea();
            }
            case KeyEvent.VK_V -> {
                if (!control) {
                    return false;
                }
                pasteArea();
            }
            case KeyEvent.VK_SPACE -> {
                if (tool != TerrainBrushTool.SINGLE) {
                    stamp();
                }
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    private void raise(int direction) {
        if (tool == TerrainBrushTool.SINGLE) {
            moveVertex(direction * amplitude());
        } else {
            amplitude.setValue(Math.max(-255, Math.min(255, amplitude() + direction)));
        }
    }

    @Override
    void fillMenu(JPopupMenu menu) {
        boolean editable = host.isEditable();
        item(menu, "Copy Area", ground != null, this::copyArea);
        item(menu, "Paste Area", editable && ground != null && copied != null, this::pasteArea);
        menu.addSeparator();
        item(menu, "Raise/Lower...", editable, this::raiseOrLower);
        menu.addSeparator();
        item(menu, "Copy Terrain as Bitmap", true, this::copyBitmap);
        item(menu, "Paste Terrain Bitmap", editable, this::pasteBitmap);
    }

    private void copyArea() {
        if (ground != null) {
            copied = service.copy(terrain(), brush().width(), brush().height(), ground.vertexX(), ground.vertexY());
            host.status("Copied " + copied.width() + " x " + copied.height() + " points of ground");
        }
    }

    private void pasteArea() {
        if (ground != null && copied != null) {
            change("Paste Terrain", () -> service.paste(terrain(), copied, ground.vertexX(), ground.vertexY()));
        }
    }

    private void raiseOrLower() {
        int[] range = service.range(terrain());
        JSpinner increment = new JSpinner(new SpinnerNumberModel(0, -255, 255, 1));
        JCheckBox avoidClipping = new JCheckBox("Avoid clipping", true);
        JPanel form = new JPanel(new GridLayout(0, 2, 6, 6));
        row(form, "Altitude increment", increment);
        row(form, "Current minimum", new JLabel(Integer.toString(range[0])));
        row(form, "Current maximum", new JLabel(Integer.toString(range[1])));
        form.add(avoidClipping);
        int answer = JOptionPane.showConfirmDialog(host.view(), form, "Raise/Lower Terrain",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (answer == JOptionPane.OK_OPTION) {
            int amount = (Integer) increment.getValue();
            change("Raise/Lower Terrain", () -> service.raiseAll(terrain(), amount, avoidClipping.isSelected()));
        }
    }

    /** Puts the heights on the clipboard as a grey picture, north at the top. */
    public void copyBitmap() {
        if (document() == null) {
            return;
        }
        int side = terrain().getGridSize();
        BufferedImage image = new BufferedImage(side, side, BufferedImage.TYPE_BYTE_GRAY);
        byte[] pixels = ((DataBufferByte) image.getRaster().getDataBuffer()).getData();
        for (int y = 0; y < side; y++) {
            for (int x = 0; x < side; x++) {
                pixels[x + (side - 1 - y) * side] = (byte) terrain().sampleHeightByteAt(x, y);
            }
        }
        PictureClipboard.put(image);
        host.status("Copied the terrain as a " + side + " x " + side + " bitmap");
    }

    public void pasteBitmap() {
        if (document() == null) {
            return;
        }
        BufferedImage image = PictureClipboard.get();
        if (image == null) {
            host.tell("There is no bitmap on the clipboard.");
            return;
        }
        int side = terrain().getGridSize();
        if (image.getWidth() != side || image.getHeight() != side) {
            host.tell("The bitmap must be " + side + " x " + side + " pixels.");
            return;
        }
        byte[] heights = greyLevels(image, side);
        change("Paste Terrain Bitmap", () -> service.setHeights(terrain(), heights));
    }

    /** Reads grey pictures as they are stored: drawing one into another kind of picture changes its levels. */
    private static byte[] greyLevels(BufferedImage image, int side) {
        if (image.getType() == BufferedImage.TYPE_BYTE_GRAY) {
            byte[] levels = new byte[side * side];
            int[] samples = image.getRaster().getSamples(0, 0, side, side, 0, (int[]) null);
            for (int i = 0; i < levels.length; i++) {
                levels[i] = (byte) samples[i];
            }
            return levels;
        }
        BufferedImage colours = new BufferedImage(side, side, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = colours.createGraphics();
        graphics.drawImage(image, 0, 0, null);
        graphics.dispose();
        byte[] levels = new byte[side * side];
        for (int i = 0; i < levels.length; i++) {
            int rgb = colours.getRGB(i % side, i / side);
            levels[i] = (byte) (((rgb >> 16 & 255) + (rgb >> 8 & 255) + (rgb & 255)) / 3);
        }
        return levels;
    }

    @Override
    void draw(ViewportOverlay overlay, ViewportPicker picker) {
        if (ground == null) {
            return;
        }
        if (tool == TerrainBrushTool.SINGLE) {
            drawPoints(overlay, picker);
            return;
        }
        TerrainEditBrushGrid shown = brush();
        int left = ground.vertexX() - ((shown.width() - 1) >> 1);
        int bottom = ground.vertexY() - ((shown.height() - 1) >> 1);
        int side = terrain().getGridSize();
        int[][] points = new int[shown.width() * shown.height()][];
        for (int row = 0; row < shown.height(); row++) {
            for (int column = 0; column < shown.width(); column++) {
                int x = left + column;
                int y = bottom + row;
                if (x < 0 || y < 0 || x >= side || y >= side) {
                    continue;
                }
                int changed = service.stampedHeight(
                        terrain(), tool, shown, amplitude(), ground.vertexX(), ground.vertexY(), column, row);
                points[column + row * shown.width()] =
                        picker.project(x * 64, y * 64, changed < 0 ? terrain().sampleHeightByteAt(x, y) : changed);
            }
        }
        for (int row = 0; row < shown.height(); row++) {
            for (int column = 0; column < shown.width(); column++) {
                int at = column + row * shown.width();
                if (column + 1 < shown.width()) {
                    overlay.line(points[at], points[at + 1], Color.YELLOW, 1.2f);
                }
                if (row + 1 < shown.height()) {
                    overlay.line(points[at], points[at + shown.width()], Color.YELLOW, 1.2f);
                }
            }
        }
        if (shown.width() * shown.height() == 1 && points[0] != null) {
            overlay.knob(points[0], "", Color.YELLOW, Color.BLACK);
        }
        if (shown.width() <= PREVIEW_LABELS && shown.height() <= PREVIEW_LABELS) {
            for (int i = 0; i < points.length; i++) {
                int changed = service.stampedHeight(terrain(), tool, shown, amplitude(), ground.vertexX(),
                        ground.vertexY(), i % shown.width(), i / shown.width());
                if (changed >= 0) {
                    overlay.label(points[i], Integer.toString(changed), Color.WHITE);
                }
            }
        }
        drawCoordinates(overlay, picker);
    }

    /** Direct Edit: the heights around the point under the mouse. */
    private void drawPoints(ViewportOverlay overlay, ViewportPicker picker) {
        int side = terrain().getGridSize();
        CellArea around = new CellArea(
                Math.max(0, ground.vertexX() - DIRECT_REACH), Math.max(0, ground.vertexY() - DIRECT_REACH),
                Math.min(side - 1, ground.vertexX() + DIRECT_REACH),
                Math.min(side - 1, ground.vertexY() + DIRECT_REACH));
        for (int y = around.bottom(); y <= around.top(); y++) {
            for (int x = around.left(); x <= around.right(); x++) {
                boolean chosen = x == ground.vertexX() && y == ground.vertexY();
                overlay.label(corner(picker, x, y), Integer.toString(terrain().sampleHeightByteAt(x, y)),
                        chosen ? Color.YELLOW : Color.WHITE);
            }
        }
    }
}
