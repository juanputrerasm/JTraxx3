package com.mtm2.jtraxx.ui.viewport;

import com.mtm2.jtraxx.domain.track.TrackBox;
import com.mtm2.jtraxx.domain.track.TrackBoxObjectType;
import com.mtm2.jtraxx.editor.CellArea;
import com.mtm2.jtraxx.editor.ClipboardService;
import com.mtm2.jtraxx.editor.ObjectEditService;
import com.mtm2.jtraxx.render.pick.ViewportPicker;
import com.mtm2.jtraxx.ui.panel.Pointer;
import com.mtm2.jtraxx.ui.panel.ViewportOverlay;
import java.awt.Color;
import java.awt.event.KeyEvent;
import java.util.List;
import javax.swing.JPopupMenu;

/** Places objects: the mouse drags them over the ground, or turns them with Shift. */
public final class ObjectTool extends EditorTool {
    private static final double RADIANS_PER_PIXEL = 0.008;

    private final ObjectEditService service = new ObjectEditService();
    private final ClipboardService clipboard = new ClipboardService();
    private TrackBox copied;
    private boolean moving;

    public ObjectTool(EditorHost host) {
        super(host);
    }

    private TrackBox selected() {
        return host.selected() instanceof TrackBox box ? box : null;
    }

    @Override
    void press(Pointer pointer) {
        selectAt(pointer);
    }

    private void selectAt(Pointer pointer) {
        int index = host.picker().object(pointer.x(), pointer.y());
        host.select(index < 0 ? null : document().getBoxes().get(index));
    }

    @Override
    void drag(Pointer pointer, int dx, int dy) {
        TrackBox box = selected();
        if (box == null) {
            return;
        }
        ViewportPicker.Ground target = host.picker().ground(pointer.x(), pointer.y());
        if (!pointer.shift() && target == null) {
            return;
        }
        if (!moving) {
            moving = host.begin("Move Object");
            if (!moving) {
                return;
            }
        }
        if (pointer.shift()) {
            service.rotate(box, RADIANS_PER_PIXEL * dx);
        } else {
            service.place(terrain(), box, target.x(), target.y());
            ground = target;
        }
        host.redraw();
    }

    @Override
    void release() {
        if (moving) {
            moving = false;
            host.commit();
            host.sceneChanged();
        }
    }

    @Override
    void doubleClick(Pointer pointer) {
        if (selected() != null) {
            host.showProperties();
        }
    }

    @Override
    void fillMenu(JPopupMenu menu) {
        boolean editable = host.isEditable();
        TrackBox box = selected();
        item(menu, "Insert", editable && ground != null, this::insert);
        item(menu, "Delete", editable && box != null, this::delete);
        menu.addSeparator();
        item(menu, "Properties", editable && box != null, host::showProperties);
        menu.addSeparator();
        item(menu, "Copy Object", box != null, this::copy);
        item(menu, "Paste Object", editable && copied != null && ground != null, this::paste);
        menu.addSeparator();
        item(menu, "Display Models Box", true, host::showModels);
    }

    private void insert() {
        TrackBox[] added = new TrackBox[1];
        changeScene("Insert Object", () -> added[0] = service.insert(document(), ground.x(), ground.y()));
        selectAdded(added[0]);
    }

    private void paste() {
        if (copied == null || ground == null) {
            return;
        }
        TrackBox[] added = new TrackBox[1];
        changeScene("Paste Object", () -> added[0] = service.paste(document(), copied, ground.x(), ground.y()));
        selectAdded(added[0]);
        if (added[0] != null && added[0].getType() != copied.getType()) {
            host.tell("The track holds no more objects of type " + TrackBoxObjectType.label(copied.getType())
                    + ". The copy is a default object.");
        }
    }

    private void selectAdded(TrackBox added) {
        if (added != null) {
            host.select(added);
        } else if (host.isEditable()) {
            host.tell("The track is full: it holds " + ObjectEditService.MAX_OBJECTS + " objects.");
        }
    }

    private void copy() {
        if (selected() != null) {
            copied = clipboard.copyBox(selected());
            host.status("Copied object");
        }
    }

    private void delete() {
        TrackBox box = selected();
        if (box != null) {
            changeScene("Delete Object", () -> document().getBoxes().removeIf(each -> each == box));
            host.select(null);
        }
    }

    /** The next object in the picture, from the nearest to the farthest and round again. */
    private void selectNext() {
        List<TrackBox> shown = host.picker().visibleObjects();
        if (!shown.isEmpty()) {
            int now = -1;
            for (int i = 0; i < shown.size(); i++) {
                if (shown.get(i) == selected()) {
                    now = i;
                }
            }
            host.select(shown.get((now + 1) % shown.size()));
        }
    }

    @Override
    boolean key(int code, boolean shift, boolean control) {
        if (code == KeyEvent.VK_TAB) {
            selectNext();
            return true;
        }
        if (control && !shift && code == KeyEvent.VK_C) {
            copy();
            return true;
        }
        if (control && !shift && code == KeyEvent.VK_V) {
            paste();
            return true;
        }
        TrackBox box = selected();
        if (box == null) {
            return false;
        }
        boolean both = shift && control;
        int size = both ? 25 : shift ? 10 : 1;
        int step = both ? 100 : shift ? 10 : 1;
        int rise = both ? 10 : shift ? 500 : 100;
        int tilt = both ? 1 : shift ? 10 : 100;
        int turn = both ? 1 : shift ? 1000 : control ? 10 : 100;
        switch (code) {
            case KeyEvent.VK_1 -> resize(box, size, 0, 0);
            case KeyEvent.VK_2 -> resize(box, -size, 0, 0);
            case KeyEvent.VK_3 -> resize(box, 0, size, 0);
            case KeyEvent.VK_4 -> resize(box, 0, -size, 0);
            case KeyEvent.VK_5 -> resize(box, 0, 0, size);
            case KeyEvent.VK_6 -> resize(box, 0, 0, -size);
            case KeyEvent.VK_C -> move(box, -step, 0);
            case KeyEvent.VK_D -> move(box, step, 0);
            case KeyEvent.VK_F -> move(box, 0, step);
            case KeyEvent.VK_V -> move(box, 0, -step);
            case KeyEvent.VK_G -> tilt(box, tilt, 0);
            case KeyEvent.VK_B -> tilt(box, -tilt, 0);
            case KeyEvent.VK_H -> tilt(box, 0, tilt);
            case KeyEvent.VK_N -> tilt(box, 0, -tilt);
            case KeyEvent.VK_R -> turn(box, turn);
            case KeyEvent.VK_T -> turn(box, -turn);
            case KeyEvent.VK_S, KeyEvent.VK_CLOSE_BRACKET -> raise(box, rise);
            case KeyEvent.VK_X, KeyEvent.VK_OPEN_BRACKET -> raise(box, -rise);
            case KeyEvent.VK_DELETE, KeyEvent.VK_BACK_SPACE -> delete();
            case KeyEvent.VK_ENTER -> host.showProperties();
            default -> {
                return false;
            }
        }
        return true;
    }

    private void resize(TrackBox box, int width, int length, int height) {
        changeScene("Resize Object", () -> service.resize(box, width, length, height));
    }

    private void move(TrackBox box, int dx, int dy) {
        changeScene("Move Object", () -> service.move(terrain(), box, dx, dy));
    }

    private void tilt(TrackBox box, int phi, int theta) {
        changeScene("Tilt Object", () -> service.tilt(box, phi, theta));
    }

    private void turn(TrackBox box, int hundredths) {
        changeScene("Rotate Object", () -> service.rotate(box, Math.toRadians(hundredths / 100.0)));
    }

    private void raise(TrackBox box, int hundredths) {
        changeScene("Raise/Lower Object", () -> service.raise(terrain(), box, hundredths));
    }

    @Override
    void draw(ViewportOverlay overlay, ViewportPicker picker) {
        if (ground != null) {
            drawCells(overlay, picker, CellArea.cell(ground.cellX(), ground.cellY()), Color.RED);
        }
        TrackBox box = selected();
        if (box != null) {
            int[] at = picker.project(box.getPosition());
            String name = box.getModelName() == null || box.getModelName().isBlank()
                    ? TrackBoxObjectType.label(box.getType()) : box.getModelName();
            overlay.label(at == null ? null : new int[] {at[0] + 12, at[1] + 22}, name, Color.YELLOW);
        }
        drawCoordinates(overlay, picker);
    }

    @Override
    void reset() {
        super.reset();
        release();
    }
}
