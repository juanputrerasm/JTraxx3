package com.mtm2.jtraxx.ui.viewport;

import com.mtm2.jtraxx.domain.track.TrackGroundBox;
import com.mtm2.jtraxx.editor.CellArea;
import com.mtm2.jtraxx.editor.ClipboardService;
import com.mtm2.jtraxx.editor.GroundBoxEditService;
import com.mtm2.jtraxx.editor.GroundBoxEditService.Paint;
import com.mtm2.jtraxx.render.pick.ViewportPicker;
import com.mtm2.jtraxx.render.pick.ViewportPicker.GroundBoxFace;
import com.mtm2.jtraxx.ui.panel.Pointer;
import com.mtm2.jtraxx.ui.panel.ViewportOverlay;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.GridLayout;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;
import javax.swing.ButtonGroup;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JRadioButton;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;

/** Places ground boxes, one to a cell, and textures their faces. */
public final class GroundBoxTool extends EditorTool {
    /** The corners of each face: 0 to 3 around the bottom, 4 to 7 around the top. */
    private static final int[][] FACES = {
        {0, 1, 5, 4}, {2, 3, 7, 6}, {1, 2, 6, 5}, {3, 0, 4, 7}, {4, 5, 6, 7}, {0, 1, 2, 3}
    };

    private final GroundBoxEditService service = new GroundBoxEditService();
    private final ClipboardService clipboard = new ClipboardService();
    private final JSpinner top = new JSpinner(new SpinnerNumberModel(128, 1, 255, 1));
    private final JSpinner bottom = new JSpinner(new SpinnerNumberModel(64, 0, 254, 1));
    private final JPanel panel = new JPanel(new BorderLayout(4, 4));

    /** What a click paints; null when it only selects. */
    private Paint paint;
    private GroundBoxFace hovered;
    /** The face of the selected box that the keys and the menu work on. */
    private int face = GroundBoxEditService.FACE_TOP;
    private TrackGroundBox copied;
    private boolean settingHeights;

    public GroundBoxTool(EditorHost host) {
        super(host);
        JPanel modes = new JPanel(new GridLayout(0, 1, 2, 2));
        ButtonGroup group = new ButtonGroup();
        addMode(modes, group, "Select", null);
        addMode(modes, group, "Paint Face", Paint.FACE);
        addMode(modes, group, "Paint Sides", Paint.SIDES);
        addMode(modes, group, "Paint Top/Bottom", Paint.TOP_AND_BOTTOM);
        addMode(modes, group, "Paint All Faces", Paint.ALL);
        JPanel heights = new JPanel(new GridLayout(0, 2, 6, 6));
        heights.add(new JLabel("Top"));
        heights.add(top);
        heights.add(new JLabel("Bottom"));
        heights.add(bottom);
        top.addChangeListener(event -> heightsChanged());
        bottom.addChangeListener(event -> heightsChanged());
        panel.add(modes, BorderLayout.NORTH);
        panel.add(heights, BorderLayout.CENTER);
    }

    private void addMode(JPanel modes, ButtonGroup group, String label, Paint mode) {
        JRadioButton button = new JRadioButton(label, mode == null);
        button.addActionListener(event -> paint = mode);
        group.add(button);
        modes.add(button);
    }

    @Override
    JComponent panel() {
        return panel;
    }

    private TrackGroundBox selected() {
        return host.selected() instanceof TrackGroundBox box ? box : null;
    }

    @Override
    void selectionChanged() {
        TrackGroundBox box = selected();
        if (box != null) {
            settingHeights = true;
            top.setValue(Math.max(1, Math.min(255, box.getUpper())));
            bottom.setValue(Math.max(0, Math.min(254, box.getLower())));
            settingHeights = false;
        }
    }

    /** The heights belong to the selected box, or to the next one inserted when none is selected. */
    private void heightsChanged() {
        TrackGroundBox box = selected();
        if (!settingHeights && box != null) {
            changeScene("Ground Box Height", () ->
                    service.setHeights(document(), box, (Integer) bottom.getValue(), (Integer) top.getValue()));
            selectionChanged();
        }
    }

    @Override
    void hover(Pointer pointer) {
        hovered = pointer == null ? null : host.picker().groundBoxFace(pointer.x(), pointer.y());
        ground = pointer == null || hovered != null ? null : host.picker().ground(pointer.x(), pointer.y());
    }

    @Override
    void press(Pointer pointer) {
        selectHovered();
        if (paint == null || hovered == null) {
            return;
        }
        int texture = host.textureToPaint();
        if (texture >= 0) {
            changeScene("Paint Ground Box", () -> service.paint(hovered.box(), hovered.face(), paint, texture));
        }
    }

    private void selectHovered() {
        if (hovered != null) {
            face = hovered.face();
        }
        host.select(hovered == null ? null : hovered.box());
    }

    @Override
    void fillMenu(JPopupMenu menu) {
        selectHovered();
        boolean editable = host.isEditable();
        boolean chosen = editable && hovered != null;
        item(menu, "Insert", editable && ground != null, this::insert);
        item(menu, "Delete", chosen, this::delete);
        menu.addSeparator();
        item(menu, "Rotate 90 deg", chosen, this::turn);
        item(menu, "Mirror", chosen, this::mirror);
        menu.addSeparator();
        item(menu, "Cut Box", chosen, () -> {
            copy();
            delete();
        });
        item(menu, "Copy Box", hovered != null, this::copy);
        item(menu, "Paste Box", editable && copied != null && ground != null, this::paste);
        menu.addSeparator();
        item(menu, "Display Textures Box", true, host::showTextures);
    }

    @Override
    boolean key(int code, boolean shift, boolean control) {
        if (control && code == KeyEvent.VK_V) {
            paste();
            return true;
        }
        if (selected() == null) {
            return false;
        }
        switch (code) {
            case KeyEvent.VK_C -> {
                if (!control) {
                    return false;
                }
                copy();
            }
            case KeyEvent.VK_R -> turn();
            case KeyEvent.VK_M -> mirror();
            case KeyEvent.VK_S, KeyEvent.VK_CLOSE_BRACKET -> raise(1);
            case KeyEvent.VK_X, KeyEvent.VK_OPEN_BRACKET -> raise(-1);
            case KeyEvent.VK_DELETE, KeyEvent.VK_BACK_SPACE -> delete();
            default -> {
                return false;
            }
        }
        return true;
    }

    private void insert() {
        TrackGroundBox[] added = new TrackGroundBox[1];
        changeScene("Insert Ground Box", () -> added[0] = service.insert(document(), ground.cellX(), ground.cellY(),
                (Integer) bottom.getValue(), (Integer) top.getValue(), host.chosenTexture()));
        selectAdded(added[0]);
    }

    private void paste() {
        if (copied == null || ground == null) {
            return;
        }
        TrackGroundBox[] added = new TrackGroundBox[1];
        changeScene("Paste Ground Box",
                () -> added[0] = service.paste(document(), copied, ground.cellX(), ground.cellY()));
        selectAdded(added[0]);
    }

    private void selectAdded(TrackGroundBox added) {
        if (added != null) {
            face = GroundBoxEditService.FACE_TOP;
            host.select(added);
        } else if (host.isEditable() && document().getGroundBoxes().size() >= GroundBoxEditService.MAX_GROUND_BOXES) {
            host.tell("The track is full: it holds " + GroundBoxEditService.MAX_GROUND_BOXES + " ground boxes.");
        } else if (host.isEditable()) {
            host.status("There is a ground box on that cell already");
        }
    }

    private void copy() {
        copied = clipboard.copyGroundBox(selected());
        host.status("Copied ground box");
    }

    private void delete() {
        TrackGroundBox box = selected();
        hovered = null;
        changeScene("Delete Ground Box", () -> service.delete(document(), box));
        host.select(null);
    }

    private void turn() {
        TrackGroundBox box = selected();
        changeScene("Rotate Ground Box Face", () -> service.rotate(box, face));
    }

    private void mirror() {
        TrackGroundBox box = selected();
        changeScene("Mirror Ground Box Face", () -> service.mirror(box, face));
    }

    /** Moves the top when the top face is chosen, otherwise the bottom. */
    private void raise(int amount) {
        JSpinner spinner = face == GroundBoxEditService.FACE_TOP ? top : bottom;
        Object value = amount > 0 ? spinner.getNextValue() : spinner.getPreviousValue();
        if (value != null) {
            spinner.setValue(value);
        }
    }

    @Override
    void draw(ViewportOverlay overlay, ViewportPicker picker) {
        TrackGroundBox box = selected();
        if (box != null) {
            drawFace(overlay, picker, box, face, Color.MAGENTA);
        }
        if (hovered != null) {
            drawFace(overlay, picker, hovered.box(), hovered.face(), Color.RED);
        } else if (ground != null) {
            drawCells(overlay, picker, CellArea.cell(ground.cellX(), ground.cellY()), Color.RED);
        }
        drawCoordinates(overlay, picker);
    }

    private static void drawFace(
            ViewportOverlay overlay, ViewportPicker picker, TrackGroundBox box, int face, Color color) {
        List<int[]> corners = new ArrayList<>();
        for (int corner : FACES[face]) {
            int around = corner & 3;
            int x = box.getX() + (around == 1 || around == 2 ? Math.max(1, box.getWidth()) : 0);
            int y = box.getY() + (around >= 2 ? Math.max(1, box.getHeight()) : 0);
            corners.add(picker.project(x * 64, y * 64, corner < 4 ? box.getLower() : box.getUpper()));
        }
        overlay.outline(corners, color, 2);
    }

    @Override
    void reset() {
        super.reset();
        hovered = null;
    }
}
