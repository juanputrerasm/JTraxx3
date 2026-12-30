package com.mtm2.jtraxx.ui.dialog;

import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackTexture;
import com.mtm2.jtraxx.domain.track.TrackTextureTransition;
import com.mtm2.jtraxx.ui.panel.TexturePictures;
import com.mtm2.jtraxx.ui.panel.TileGrid;
import com.mtm2.jtraxx.ui.viewport.EditorHost;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Frame;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;

/**
 * Auto Texture Transitions: which textures go inside, outside and along the edge of the ground above a height. A click
 * on a place puts the texture chosen in the Textures window there.
 */
public final class TransitionsWindow extends TrackWindow {
    private static final int EMPTY = -1;

    private final EditorHost host;
    private final Consumer<TrackTextureTransition> applyToGround;
    private final TexturePictures pictures = new TexturePictures();
    private final JComboBox<String> names = new JComboBox<>();
    private final TileGrid grid = new TileGrid(3, 3, false);
    private final TileGrid base = new TileGrid(1, 1, false);
    private final JSlider threshold = new JSlider(0, 255);
    private final JLabel thresholdText = new JLabel("255");
    private final JCheckBox invert = new JCheckBox("Invert (inner goes below the threshold)");
    private final JCheckBox fillUp = new JCheckBox("Fill up to");
    private final JCheckBox fillDown = new JCheckBox("Fill down to");
    private final JSpinner highest = new JSpinner(new SpinnerNumberModel(255, 0, 255, 1));
    private final JSpinner lowest = new JSpinner(new SpinnerNumberModel(0, 0, 255, 1));
    private final JButton create = DialogParts.button("New", "Another transition", this::create);
    private final JButton rename = DialogParts.button("Rename...", null, this::rename);
    private final JButton delete = DialogParts.button("Delete", null, this::delete);
    private final JButton apply = DialogParts.button("Apply", "Texture the chosen cells, or all of the ground", this::apply);
    /** Shown while the track has none; it joins the track with its first change. */
    private TrackTextureTransition blank = new TrackTextureTransition();
    private TrackTextureTransition current = blank;
    private boolean refreshing;

    /** @param applyToGround textures the chosen cells, or all of the ground, by a transition */
    public TransitionsWindow(Frame owner, EditorHost host, Consumer<TrackTextureTransition> applyToGround) {
        super(owner, "Auto Texture Transitions");
        this.host = host;
        this.applyToGround = applyToGround;
        names.setPreferredSize(new Dimension(170, names.getPreferredSize().height));
        names.addActionListener(event -> {
            if (!refreshing && names.getSelectedIndex() >= 0
                    && names.getSelectedIndex() < host.document().getTextureTransitions().size()) {
                current = host.document().getTextureTransitions().get(names.getSelectedIndex());
                refresh();
            }
        });
        grid.onPress((index, event) -> {
            if (index >= 0) {
                int texture = SwingUtilities.isRightMouseButton(event) ? EMPTY : host.textureToPaint();
                change("Transition Texture", transition -> transition.getGrid()[index] = texture);
            }
        });
        base.onPress((index, event) -> {
            if (index >= 0) {
                int texture = SwingUtilities.isRightMouseButton(event) ? EMPTY : host.textureToPaint();
                change("Transition Texture", transition -> transition.setBase(texture));
            }
        });
        threshold.addChangeListener(event -> {
            thresholdText.setText(Integer.toString(threshold.getValue()));
            if (!threshold.getValueIsAdjusting()) {
                change("Transition Threshold", transition -> transition.setThreshold(threshold.getValue()));
            }
        });
        invert.addActionListener(event -> change("Transition", transition -> transition.setInvert(invert.isSelected())));
        fillUp.addActionListener(event -> change("Transition", transition -> transition.setFillToMax(fillUp.isSelected())));
        fillDown.addActionListener(event -> change("Transition", transition -> transition.setFillToMin(fillDown.isSelected())));
        highest.addChangeListener(event -> change("Transition", transition -> transition.setMaxAlt((Integer) highest.getValue())));
        lowest.addChangeListener(event -> change("Transition", transition -> transition.setMinAlt((Integer) lowest.getValue())));

        JPanel outside = new JPanel(new BorderLayout(0, 2));
        outside.add(new JLabel("Base"), BorderLayout.NORTH);
        outside.add(base, BorderLayout.CENTER);
        JPanel options = new JPanel(new BorderLayout());
        options.add(new DialogParts.Form(null)
                .row(invert).row(fillUp, highest).row(fillDown, lowest)
                .row("Threshold", threshold, thresholdText), BorderLayout.NORTH);
        options.add(DialogParts.line(outside), BorderLayout.SOUTH);
        JPanel bottom = new JPanel(new BorderLayout());
        bottom.add(new JLabel("Click a place to put the chosen texture there."), BorderLayout.WEST);
        bottom.add(apply, BorderLayout.EAST);
        JPanel content = new JPanel(new BorderLayout(10, 8));
        content.add(DialogParts.line(names, create, rename, delete), BorderLayout.NORTH);
        content.add(grid, BorderLayout.WEST);
        content.add(options, BorderLayout.CENTER);
        content.add(bottom, BorderLayout.SOUTH);
        setContent(content);
        thresholdText.setPreferredSize(thresholdText.getPreferredSize());
        thresholdText.setText(Integer.toString(threshold.getValue()));
    }

    @Override
    public void refresh() {
        refreshing = true;
        TrackDocument document = host.document();
        List<TrackTextureTransition> all = document == null ? List.of() : document.getTextureTransitions();
        if (!all.contains(current)) {
            if (all.isEmpty() && current != blank) {
                blank = new TrackTextureTransition();
            }
            current = all.isEmpty() ? blank : all.get(0);
        }
        names.removeAllItems();
        all.forEach(transition -> names.addItem(transition.getName()));
        names.setSelectedIndex(all.indexOf(current));
        grid.show(Arrays.stream(current.getGrid()).mapToObj(this::tile).toList(), EMPTY);
        base.show(List.of(tile(current.getBase())), EMPTY);
        threshold.setValue(current.getThreshold());
        invert.setSelected(current.isInvert());
        fillUp.setSelected(current.isFillToMax());
        fillDown.setSelected(current.isFillToMin());
        highest.setValue(current.getMaxAlt());
        lowest.setValue(current.getMinAlt());
        boolean editable = host.isEditable();
        enable(editable, create, threshold, invert, fillUp, fillDown, highest, lowest, apply);
        enable(editable && !all.isEmpty(), rename, delete);
        refreshing = false;
    }

    private TileGrid.Tile tile(int index) {
        TrackDocument document = host.document();
        if (document == null || index < 0 || index >= document.getTextures().size()) {
            return new TileGrid.Tile("Empty", null);
        }
        TrackTexture texture = document.getTextures().get(index);
        return new TileGrid.Tile(TrackDocument.modelBasenameKey(texture.getName()), pictures.of(document, texture));
    }

    private void change(String description, Consumer<TrackTextureTransition> change) {
        if (refreshing || !host.isEditable()) {
            return;
        }
        host.edit(description, () -> {
            if (!host.document().getTextureTransitions().contains(current)) {
                host.document().getTextureTransitions().add(current);
            }
            change.accept(current);
            return true;
        });
        refresh();
    }

    private void create() {
        TrackTextureTransition added = new TrackTextureTransition();
        List<String> taken = new ArrayList<>();
        host.document().getTextureTransitions().forEach(transition -> taken.add(transition.getName()));
        for (int i = 2; taken.contains(added.getName()); i++) {
            added.setName("Transition " + i);
        }
        current = added;
        change("New Transition", transition -> { });
    }

    private void rename() {
        String name = JOptionPane.showInputDialog(this, "Name", current.getName());
        if (name != null && !name.isBlank()) {
            change("Rename Transition", transition -> transition.setName(name.strip()));
        }
    }

    private void delete() {
        host.edit("Delete Transition", () -> host.document().getTextureTransitions().remove(current));
        refresh();
    }

    private void apply() {
        if (current.getBase() < 0 || Arrays.stream(current.getGrid()).anyMatch(texture -> texture < 0)) {
            DialogParts.complain(this, getTitle(), "One or more textures not specified!");
        } else {
            applyToGround.accept(current);
        }
    }
}
