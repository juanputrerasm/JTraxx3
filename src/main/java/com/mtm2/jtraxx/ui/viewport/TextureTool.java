package com.mtm2.jtraxx.ui.viewport;

import com.mtm2.jtraxx.domain.track.TrackTexture;
import com.mtm2.jtraxx.domain.track.TrackTextureTransition;
import com.mtm2.jtraxx.editor.CellArea;
import com.mtm2.jtraxx.editor.PatternService;
import com.mtm2.jtraxx.editor.TextureEditService;
import com.mtm2.jtraxx.io.tex.TextureFiles;
import com.mtm2.jtraxx.io.txp.TexturePattern;
import com.mtm2.jtraxx.render.pick.ViewportPicker;
import com.mtm2.jtraxx.ui.panel.Pointer;
import com.mtm2.jtraxx.ui.panel.ViewportOverlay;
import java.awt.Color;
import java.awt.GridLayout;
import java.awt.event.KeyEvent;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;

/**
 * Textures the ground. With painting on, the mouse carries a brush that paints and that every command works on; with
 * painting off, clicks choose the cells the commands work on.
 */
public final class TextureTool extends EditorTool {
    private static final int INDEX = 0x0FFF;

    private final TextureEditService service = new TextureEditService();
    private final PatternService patterns = new PatternService();
    private final JCheckBox painting = new JCheckBox("Paint Mode");
    private final JSpinner width = new JSpinner(new SpinnerNumberModel(1, 1, PatternService.MAX_SIDE, 1));
    private final JSpinner height = new JSpinner(new SpinnerNumberModel(1, 1, PatternService.MAX_SIDE, 1));
    private final JLabel textureName = new JLabel("Texture: none");
    private final JPanel panel = new JPanel(new GridLayout(0, 1, 6, 6));

    private CellArea selection;
    private CellArea copied;
    private TexturePattern pattern;
    private boolean loadsPatternTextures;
    /** What Paste Area pastes: the pattern chosen last, or the area copied last. */
    private boolean pastesPattern;
    private boolean stroking;

    public TextureTool(EditorHost host) {
        super(host);
        JPanel size = new JPanel(new GridLayout(0, 2, 6, 6));
        size.add(new JLabel("Width"));
        size.add(width);
        size.add(new JLabel("Height"));
        size.add(height);
        JButton textures = new JButton("Textures...");
        textures.addActionListener(event -> host.showTextures());
        JButton patternList = new JButton("Patterns...");
        patternList.addActionListener(event -> host.showPatterns());
        painting.addActionListener(event -> {
            selection = null;
            host.view().repaint();
        });
        panel.add(painting);
        panel.add(size);
        panel.add(textureName);
        panel.add(textures);
        panel.add(patternList);
    }

    @Override
    JComponent panel() {
        return panel;
    }

    /** Shows the name of the texture to paint with. */
    public void showTextureName(String name) {
        textureName.setText("Texture: " + (name == null ? "none" : name));
    }

    /** The cells chosen with painting off, or null. */
    public CellArea selection() {
        return selection;
    }

    /** The cells a command works on, or null. */
    private CellArea area() {
        if (!painting.isSelected()) {
            return selection;
        }
        return ground == null ? null : CellArea.brush(
                ground.cellX(), ground.cellY(), (Integer) width.getValue(), (Integer) height.getValue(),
                terrain().getGridSize());
    }

    @Override
    void press(Pointer pointer) {
        if (ground == null) {
            return;
        }
        if (painting.isSelected()) {
            int texture = host.textureToPaint();
            stroking = texture >= 0 && host.begin("Paint Texture");
            paintStroke();
        } else if (pointer.shift() && selection != null) {
            selection = selection.extendedTo(ground.cellX(), ground.cellY());
        } else {
            selection = CellArea.cell(ground.cellX(), ground.cellY());
        }
    }

    @Override
    void drag(Pointer pointer, int dx, int dy) {
        paintStroke();
    }

    private void paintStroke() {
        if (stroking && ground != null) {
            service.paint(terrain(), area(), host.chosenTexture());
            host.redraw();
        }
    }

    @Override
    void release() {
        if (stroking) {
            stroking = false;
            host.commit();
        }
    }

    @Override
    void fillMenu(JPopupMenu menu) {
        if (!painting.isSelected() && ground != null
                && (selection == null || !selection.contains(ground.cellX(), ground.cellY()))) {
            selection = CellArea.cell(ground.cellX(), ground.cellY());
        }
        CellArea area = area();
        boolean editable = host.isEditable() && area != null;
        item(menu, "Rotate 90 deg", editable, () -> turnCells(area));
        item(menu, "Mirror", editable, () -> mirrorCells(area));
        menu.addSeparator();
        item(menu, "Rotate Area 90 deg", editable, () -> turnArea(area));
        item(menu, "Mirror Area", editable, () -> mirrorArea(area));
        item(menu, "Copy Area", area != null, () -> copyArea(area));
        item(menu, pastesPattern ? "Paste Pattern" : "Paste Area",
                editable && (pastesPattern || copied != null), () -> pasteArea(area));
        menu.addSeparator();
        item(menu, "Select", ground != null, this::takeTexture);
        item(menu, "Replace", editable, () -> replace(area));
        item(menu, "Flood Fill", editable && ground != null, this::fill);
        menu.addSeparator();
        item(menu, "Display Textures Box", true, host::showTextures);
        item(menu, "Display Patterns Box", true, host::showPatterns);
    }

    @Override
    boolean key(int code, boolean shift, boolean control) {
        CellArea area = area();
        if (area == null) {
            return false;
        }
        switch (code) {
            case KeyEvent.VK_R -> {
                if (control) {
                    turnCells(area);
                } else {
                    turnArea(area);
                }
            }
            case KeyEvent.VK_M -> {
                if (control) {
                    mirrorCells(area);
                } else {
                    mirrorArea(area);
                }
            }
            case KeyEvent.VK_SPACE -> paintArea();
            case KeyEvent.VK_C -> {
                if (!control) {
                    return false;
                }
                copyArea(area);
            }
            case KeyEvent.VK_V -> {
                if (!control) {
                    return false;
                }
                pasteArea(area);
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    /** Gives the chosen cells, or those under the brush, the chosen texture. */
    public void paintArea() {
        CellArea area = area();
        if (area == null) {
            host.tell("Choose cells on the ground first.");
            return;
        }
        int texture = host.textureToPaint();
        if (texture >= 0) {
            change("Paint Texture", () -> service.paint(terrain(), area, texture));
        }
    }

    private void turnCells(CellArea area) {
        change("Rotate Texture", () -> service.rotate(terrain(), area));
    }

    private void mirrorCells(CellArea area) {
        change("Mirror Texture", () -> service.mirror(terrain(), area));
    }

    private void turnArea(CellArea area) {
        change("Rotate Texture Area", () -> service.rotateArea(terrain(), area));
    }

    private void mirrorArea(CellArea area) {
        change("Mirror Texture Area", () -> service.mirrorArea(terrain(), area));
    }

    private void copyArea(CellArea area) {
        copied = area;
        pastesPattern = false;
        host.status("Copied " + area.width() + " x " + area.height() + " cells");
    }

    private void pasteArea(CellArea area) {
        if (pastesPattern) {
            pastePattern(area);
        } else if (copied != null) {
            change("Paste Texture Area", () -> service.paste(terrain(), copied, area));
        }
    }

    /** Takes the texture under the mouse to paint with. */
    private void takeTexture() {
        int index = service.word(terrain(), ground.cellX(), ground.cellY()) & INDEX;
        if (index < document().getTextures().size()) {
            host.chooseTexture(index);
        }
    }

    private void replace(CellArea area) {
        if (!area.isSingleCell()) {
            host.tell("Must have single square selected!");
            return;
        }
        int texture = host.textureToPaint();
        if (texture >= 0) {
            change("Replace Texture", () -> service.replaceAll(terrain(), area.left(), area.bottom(), texture));
        }
    }

    private void fill() {
        int texture = host.textureToPaint();
        if (texture >= 0) {
            change("Flood Fill", () -> service.fill(terrain(), ground.cellX(), ground.cellY(), texture));
        }
    }

    /** Textures the chosen cells by a transition; the whole map when fewer than two are chosen. */
    public void applyTransition(TrackTextureTransition transition) {
        CellArea area = selection == null || selection.isSingleCell()
                ? TextureEditService.wholeMap(terrain()) : selection;
        change("Apply Transition", () -> service.applyTransition(terrain(), area, transition));
    }

    /**
     * Makes the brush as large as a pattern and lets Paste Area paste it.
     *
     * @param loadsTextures loads the textures the track lacks without asking
     */
    public void usePattern(TexturePattern chosen, boolean loadsTextures) {
        pattern = chosen;
        loadsPatternTextures = loadsTextures;
        pastesPattern = true;
        width.setValue(chosen.getWidth());
        height.setValue(chosen.getHeight());
        host.status("Paste Area now pastes the pattern " + chosen.getName());
    }

    /** A pattern of the chosen cells, or null after telling the user why there is none. */
    public TexturePattern buildPattern(String name) {
        CellArea area = selection;
        TexturePattern built = area == null ? null : patterns.build(document(), area, name);
        if (built == null) {
            host.tell("Turn Paint Mode off and choose from 2 to 16 x 16 cells first.");
        }
        return built;
    }

    private void pastePattern(CellArea area) {
        List<String> missing = patterns.missingTextures(document(), pattern);
        if (!missing.isEmpty() && !loadsPatternTextures
                && JOptionPane.showConfirmDialog(host.view(),
                        "Some textures are not loaded into your track.\nLoad them automatically?",
                        "Textures not Loaded", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
            return;
        }
        List<TrackTexture> loaded = new ArrayList<>();
        for (String name : missing) {
            String file = name.substring(name.lastIndexOf('\\') + 1);
            Path path = TextureFiles.find(host.artFolder(), file);
            try {
                if (path == null) {
                    throw new IOException("not in the ART folder");
                }
                loaded.add(TextureFiles.read(document(), path));
            } catch (IOException e) {
                host.tell("Can't load texture: \"" + file + "\"!");
                return;
            }
        }
        change("Paste Pattern", () -> {
            document().getTextures().addAll(loaded);
            patterns.paste(document(), pattern, area);
        });
        if (!loaded.isEmpty()) {
            host.texturesChanged();
        }
    }

    @Override
    void draw(ViewportOverlay overlay, ViewportPicker picker) {
        CellArea area = area();
        if (area != null) {
            drawCells(overlay, picker, area, painting.isSelected() ? Color.RED : Color.MAGENTA);
        }
        drawCoordinates(overlay, picker);
    }

    @Override
    void reset() {
        super.reset();
        release();
        selection = null;
        copied = null;
    }
}
