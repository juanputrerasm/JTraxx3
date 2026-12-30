package com.mtm2.jtraxx.ui.viewport;

import com.mtm2.jtraxx.render.api.ViewportDefinition.EditorMode;
import com.mtm2.jtraxx.ui.panel.Pointer;
import com.mtm2.jtraxx.ui.panel.RenderViewportPanel;
import com.mtm2.jtraxx.ui.panel.ViewportOverlay;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import javax.swing.JComponent;
import javax.swing.JPopupMenu;
import javax.swing.SwingUtilities;
import javax.swing.event.PopupMenuEvent;
import javax.swing.event.PopupMenuListener;

/** Passes the mouse and the keys to the tool of the current editing mode. The map view takes no edits. */
public final class ViewportController implements RenderViewportPanel.MouseHandler {
    private static final Set<Integer> MENU_KEYS = Set.of(
            KeyEvent.VK_N, KeyEvent.VK_O, KeyEvent.VK_S, KeyEvent.VK_W, KeyEvent.VK_Y, KeyEvent.VK_Z);

    private final EditorHost host;
    private final Map<EditorMode, EditorTool> tools = new EnumMap<>(EditorMode.class);
    private final TerrainTool terrain;
    private final TextureTool textures;
    private final CourseTool courses;
    private EditorTool tool;
    private EditorMode mode = EditorMode.OBJECTS;
    private boolean enabled = true;
    private Pointer pointer;
    /** The mouse leaves the picture for the menu, but the menu's commands are about where it was. */
    private boolean menuOpen;

    public ViewportController(EditorHost host, RenderViewportPanel panel) {
        this.host = host;
        terrain = new TerrainTool(host);
        textures = new TextureTool(host);
        courses = new CourseTool(host);
        tools.put(EditorMode.TERRAIN, terrain);
        tools.put(EditorMode.TEXTURES, textures);
        tools.put(EditorMode.COURSE, courses);
        tools.put(EditorMode.OBJECTS, new ObjectTool(host));
        tools.put(EditorMode.GROUND_BOXES, new GroundBoxTool(host));
        tool = tools.get(mode);
        panel.setMouseHandler(this);
        panel.setOverlaySource(this::draw);
        panel.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent event) {
                if (isActive() && !belongsToMenuBar(event) && tool.key(event.getKeyCode(),
                        event.isShiftDown(), event.isControlDown() || event.isMetaDown())) {
                    event.consume();
                    host.view().repaint();
                }
            }
        });
    }

    /** Save, Undo and the like, which reach the menu bar only when nothing here takes the key. */
    private static boolean belongsToMenuBar(KeyEvent event) {
        boolean copyOrPaste = event.getKeyCode() == KeyEvent.VK_C || event.getKeyCode() == KeyEvent.VK_V;
        return event.isAltDown() || event.isMetaDown() && !copyOrPaste
                || event.isControlDown() && !event.isShiftDown() && MENU_KEYS.contains(event.getKeyCode());
    }

    public TerrainTool terrain() {
        return terrain;
    }

    public TextureTool textures() {
        return textures;
    }

    public CourseTool courses() {
        return courses;
    }

    /** The side bar controls of a mode, or null. */
    public JComponent panel(EditorMode of) {
        return tools.get(of).panel();
    }

    public EditorMode mode() {
        return mode;
    }

    /** Changes the mode, which forgets what was chosen in the one before. */
    public void setMode(EditorMode next) {
        if (next != mode) {
            tool.reset();
            mode = next;
            tool = tools.get(next);
            tool.selectionChanged();
            hoverAgain();
        }
    }

    /** Off in the map view. */
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        if (!enabled) {
            tool.reset();
        }
    }

    /** Another track is open. */
    public void trackOpened() {
        pointer = null;
        tools.values().forEach(EditorTool::reset);
        courses.selectMain();
    }

    /** The view moved, or an undo changed the track: something else may be under the mouse. */
    public void hoverAgain() {
        if (isActive() && !menuOpen) {
            tool.hover(pointer);
        }
        host.view().repaint();
    }

    public void selectionChanged() {
        tool.selectionChanged();
        host.view().repaint();
    }

    private boolean isActive() {
        return enabled && host.document() != null && host.picker() != null;
    }

    private void draw(ViewportOverlay overlay) {
        if (isActive()) {
            tool.draw(overlay, host.picker());
        }
    }

    @Override
    public void moved(Pointer to) {
        if (!menuOpen) {
            pointer = to;
            hoverAgain();
        }
    }

    @Override
    public void pressed(Pointer at) {
        if (isActive()) {
            moved(at);
            tool.press(at);
            host.view().repaint();
        }
    }

    @Override
    public void dragged(Pointer to, int dx, int dy) {
        if (isActive()) {
            pointer = to;
            if (mode == EditorMode.TEXTURES) {
                tool.hover(to);
            }
            tool.drag(to, dx, dy);
            host.view().repaint();
        }
    }

    @Override
    public void released() {
        if (isActive()) {
            tool.release();
            hoverAgain();
        }
    }

    @Override
    public void doubleClicked(Pointer at) {
        if (isActive()) {
            tool.doubleClick(at);
        }
    }

    @Override
    public void menuAsked(Pointer at, int panelX, int panelY) {
        if (!isActive()) {
            return;
        }
        if (mode == EditorMode.OBJECTS) {
            tool.press(at);
        }
        JPopupMenu menu = new JPopupMenu();
        tool.fillMenu(menu);
        menu.addPopupMenuListener(new PopupMenuListener() {
            @Override
            public void popupMenuWillBecomeVisible(PopupMenuEvent event) {
                menuOpen = true;
            }

            @Override
            public void popupMenuWillBecomeInvisible(PopupMenuEvent event) {
                // The chosen command runs before this does.
                SwingUtilities.invokeLater(() -> menuOpen = false);
            }

            @Override
            public void popupMenuCanceled(PopupMenuEvent event) {
            }
        });
        menu.show(host.view(), panelX, panelY);
        host.view().repaint();
    }
}
