package com.mtm2.jtraxx.ui.viewport;

import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackTerrain;
import com.mtm2.jtraxx.editor.CellArea;
import com.mtm2.jtraxx.render.pick.ViewportPicker;
import com.mtm2.jtraxx.ui.panel.Pointer;
import com.mtm2.jtraxx.ui.panel.ViewportOverlay;
import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import javax.swing.JComponent;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;

/**
 * One editing mode: what the mouse and the keys do in it, and what it draws over the picture. The mouse goes through
 * {@link #hover} before every press.
 */
abstract class EditorTool {
    protected final EditorHost host;
    /** The ground under the mouse, or null. */
    protected ViewportPicker.Ground ground;

    EditorTool(EditorHost host) {
        this.host = host;
    }

    /** Controls for the side bar, or null. */
    JComponent panel() {
        return null;
    }

    /** The mouse is over a pixel; null when it has left the picture. */
    void hover(Pointer pointer) {
        ground = pointer == null ? null : host.picker().ground(pointer.x(), pointer.y());
    }

    void press(Pointer pointer) {
    }

    /** The mouse moves with the button held, once the press is old enough not to be a click. */
    void drag(Pointer pointer, int dx, int dy) {
    }

    void release() {
    }

    void doubleClick(Pointer pointer) {
    }

    /** Fills the menu of a right click. */
    abstract void fillMenu(JPopupMenu menu);

    /**
     * A key goes down.
     *
     * @param code a {@code KeyEvent.VK_} value
     * @return whether the key means something here
     */
    boolean key(int code, boolean shift, boolean control) {
        return false;
    }

    abstract void draw(ViewportOverlay overlay, ViewportPicker picker);

    /** Another object, ground box or truck was chosen, or the chosen one changed. */
    void selectionChanged() {
    }

    /** The mode ends or another track opens: forget what was chosen. */
    void reset() {
        ground = null;
    }

    protected final TrackDocument document() {
        return host.document();
    }

    protected final TrackTerrain terrain() {
        return host.document().getTerrain();
    }

    protected static void item(JPopupMenu menu, String text, boolean enabled, Runnable action) {
        JMenuItem item = new JMenuItem(text);
        item.setEnabled(enabled);
        item.addActionListener(event -> action.run());
        menu.add(item);
    }

    /** Edits the ground, a texture or a course: only the picture changes. */
    protected final void change(String description, Runnable change) {
        if (host.edit(description, always(change))) {
            host.redraw();
            host.status(description);
        }
    }

    /** Edits something the scene list shows. */
    protected final void changeScene(String description, Runnable change) {
        if (host.edit(description, always(change))) {
            host.sceneChanged();
            host.status(description);
        }
    }

    private static BooleanSupplier always(Runnable change) {
        return () -> {
            change.run();
            return true;
        };
    }

    /** Outlines cells along the ground. */
    protected final void drawCells(ViewportOverlay overlay, ViewportPicker picker, CellArea area, Color color) {
        List<int[]> outline = new ArrayList<>();
        for (int x = area.left(); x <= area.right(); x++) {
            outline.add(corner(picker, x, area.bottom()));
        }
        for (int y = area.bottom(); y <= area.top(); y++) {
            outline.add(corner(picker, area.right() + 1, y));
        }
        for (int x = area.right() + 1; x > area.left(); x--) {
            outline.add(corner(picker, x, area.top() + 1));
        }
        for (int y = area.top() + 1; y > area.bottom(); y--) {
            outline.add(corner(picker, area.left(), y));
        }
        overlay.outline(outline, color, 2);
    }

    protected final int[] corner(ViewportPicker picker, int x, int y) {
        int last = terrain().getGridSize() - 1;
        int cell = Math.min(last, x) + Math.min(last, y) * terrain().getGridSize();
        return picker.project(x * 64, y * 64, terrain().sampleHeight(cell));
    }

    protected final void drawCoordinates(ViewportOverlay overlay, ViewportPicker picker) {
        if (ground != null && host.showsCoordinates()) {
            int[] at = picker.project(ground.position());
            if (at != null) {
                overlay.label(new int[] {at[0] + 16, at[1] - 16},
                        ground.cellX() + ", " + ground.cellY() + "  height " + ground.height(), Color.YELLOW);
            }
        }
    }
}
