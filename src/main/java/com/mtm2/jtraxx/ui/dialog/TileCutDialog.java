package com.mtm2.jtraxx.ui.dialog;

import com.mtm2.jtraxx.editor.TileCut;
import com.mtm2.jtraxx.io.tex.TextureFiles;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import javax.swing.ButtonGroup;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JSpinner;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;

/** Cut Textures from Bitmap: shows where a picture will be cut. */
final class TileCutDialog extends JDialog {
    private static final int VIEW = 384;

    private final BufferedImage picture;
    private final Path folder;
    private final JSpinner top = new JSpinner();
    private final JSpinner left = new JSpinner();
    private final JRadioButton small = new JRadioButton("64 x 64");
    private final JRadioButton large = new JRadioButton("256 x 256");
    private final JCheckBox overlap = new JCheckBox("Overlap for MTM2 alignment");
    private final JSpinner rows = new JSpinner();
    private final JSpinner columns = new JSpinner();
    private final JTextField baseName = new JTextField(8);
    private final Preview preview = new Preview();
    private boolean fitting;
    private boolean accepted;

    /** @param folder where the textures will go; their names must be new there */
    TileCutDialog(Window owner, BufferedImage picture, boolean overlaps, Path folder) {
        super(owner, "Cut Textures from Bitmap", ModalityType.APPLICATION_MODAL);
        this.picture = picture;
        this.folder = folder;
        ButtonGroup sizes = new ButtonGroup();
        sizes.add(small);
        sizes.add(large);
        small.setSelected(true);
        large.setEnabled(picture.getWidth() >= 256 && picture.getHeight() >= 256);
        overlap.setSelected(overlaps);
        overlap.setToolTipText("Neighbours share 4 pixels, because MTM2 leaves out the edges of a texture");
        for (JSpinner spinner : new JSpinner[] {top, left}) {
            spinner.setModel(new SpinnerNumberModel(0, 0, 1 << 16, 1));
        }
        rows.setModel(new SpinnerNumberModel(TileCut.MAX_SIDE, 1, TileCut.MAX_SIDE, 1));
        columns.setModel(new SpinnerNumberModel(TileCut.MAX_SIDE, 1, TileCut.MAX_SIDE, 1));
        for (JSpinner spinner : new JSpinner[] {top, left, rows, columns}) {
            spinner.addChangeListener(event -> fit());
        }
        for (var button : new javax.swing.AbstractButton[] {small, large, overlap}) {
            button.addActionListener(event -> fit());
        }
        fit();

        JPanel content = new JPanel(new BorderLayout(10, 0));
        content.add(preview, BorderLayout.CENTER);
        JPanel side = new JPanel(new BorderLayout());
        side.add(new DialogParts.Form(null)
                .row("Texture Base Name", baseName).row("Top Offset", top).row("Left Offset", left)
                .row(small).row(large).row(overlap).row("Rows", rows).row("Columns", columns), BorderLayout.NORTH);
        content.add(side, BorderLayout.EAST);
        DialogParts.finish(this, content, this::accept, true);
    }

    /** @return how to cut, or null when cancelled */
    TileCut choose() {
        setVisible(true);
        return accepted ? cut() : null;
    }

    String baseName() {
        return TextureNames.title(baseName.getText());
    }

    private static int value(JSpinner spinner) {
        return (Integer) spinner.getValue();
    }

    private TileCut cut() {
        return new TileCut(value(left), value(top), large.isSelected() ? 256 : 64, overlap.isSelected(),
                value(rows), value(columns));
    }

    /** Keeps every texture inside the picture. */
    private void fit() {
        if (fitting) {
            return;
        }
        fitting = true;
        int size = large.isSelected() ? 256 : 64;
        limit(top, picture.getHeight() - size);
        limit(left, picture.getWidth() - size);
        limit(rows, TileCut.most(picture.getHeight(), value(top), size, overlap.isSelected()));
        limit(columns, TileCut.most(picture.getWidth(), value(left), size, overlap.isSelected()));
        fitting = false;
        preview.repaint();
    }

    private static void limit(JSpinner spinner, int most) {
        ((SpinnerNumberModel) spinner.getModel()).setMaximum(most);
        if (value(spinner) > most) {
            spinner.setValue(most);
        }
    }

    private void accept() {
        TileCut cut = cut();
        String base = baseName();
        String problem = TextureNames.problem(base, TileCut.MAX_BASE_NAME);
        if (problem == null && cut.rows() * cut.columns() < 2) {
            problem = "Must divide into at least 2 textures.";
        }
        for (int i = 0; problem == null && i < cut.rows() * cut.columns(); i++) {
            String name = TileCut.name(base, i % cut.columns(), i / cut.columns());
            if (TextureFiles.exists(folder, name)) {
                problem = "\"" + name + "\" is not unique.\nPlease try a different name.";
            }
        }
        if (problem != null) {
            DialogParts.complain(this, getTitle(), problem);
            return;
        }
        accepted = true;
        dispose();
    }

    /** The picture with the cuts drawn over it. */
    private final class Preview extends JComponent {
        Preview() {
            setPreferredSize(new Dimension(VIEW, VIEW));
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            double scale = Math.min((getWidth() - 1.0) / picture.getWidth(), (getHeight() - 1.0) / picture.getHeight());
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(picture, 0, 0, (int) (picture.getWidth() * scale), (int) (picture.getHeight() * scale), null);
            g.setColor(Color.RED);
            TileCut cut = cut();
            // With an overlap the cuts run in the middle of the shared pixels.
            int inset = cut.overlap() ? 2 : 0;
            int[] x = new int[cut.columns() + 1];
            int[] y = new int[cut.rows() + 1];
            for (int i = 0; i < x.length; i++) {
                x[i] = (int) ((cut.x(i) + inset) * scale);
            }
            for (int i = 0; i < y.length; i++) {
                y[i] = (int) ((cut.y(i) + inset) * scale);
            }
            for (int across : x) {
                g.drawLine(across, y[0], across, y[y.length - 1]);
            }
            for (int down : y) {
                g.drawLine(x[0], down, x[x.length - 1], down);
            }
            g.dispose();
        }
    }
}
