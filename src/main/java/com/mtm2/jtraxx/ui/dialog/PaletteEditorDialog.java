package com.mtm2.jtraxx.ui.dialog;

import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.editor.OptimalPalette;
import com.mtm2.jtraxx.editor.PaletteService;
import com.mtm2.jtraxx.io.tex.PaletteFiles;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.Graphics;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JColorChooser;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;

/** The track's 256 colours. */
public final class PaletteEditorDialog extends JDialog {
    private static final int GRID_COLS = 16;
    private static final int GRID_ROWS = 16;
    private static final int CELL_SIZE = 22;

    private final TrackDocument document;
    private final Path folder;
    private final boolean editable;
    private boolean accepted;
    private final byte[] working = new byte[768];

    private int selectedIndex;
    private JPanel colorGrid;
    private JLabel indexLabel;
    private JPanel previewSwatch;
    private JSlider redSlider, greenSlider, blueSlider;
    private JSpinner redSpinner, greenSpinner, blueSpinner;
    private boolean updating;

    /** @param folder where palettes are looked for */
    public PaletteEditorDialog(Frame owner, TrackDocument document, Path folder, boolean trackIsEditable) {
        super(owner, "Track Palette", true);
        this.document = document;
        this.folder = folder;
        editable = trackIsEditable && document.isMtm2();
        byte[] colours = document.getPalette().getActData();
        if (colours != null) {
            System.arraycopy(colours, 0, working, 0, Math.min(colours.length, working.length));
        }
        colorGrid = buildColorGrid();
        JPanel content = new JPanel(new BorderLayout(8, 8));
        content.add(colorGrid, BorderLayout.CENTER);
        content.add(buildControls(), BorderLayout.EAST);
        if (!document.isMtm2()) {
            content.add(new JLabel("An MTM1 track always has the game's palette."), BorderLayout.SOUTH);
        }
        selectIndex(0);
        DialogParts.finish(this, content, this::accept, editable);
    }

    private JPanel buildColorGrid() {
        JPanel grid = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                for (int row = 0; row < GRID_ROWS; row++) {
                    for (int col = 0; col < GRID_COLS; col++) {
                        int idx = row * GRID_COLS + col;
                        int r = Byte.toUnsignedInt(working[idx * 3]);
                        int gv = Byte.toUnsignedInt(working[idx * 3 + 1]);
                        int b = Byte.toUnsignedInt(working[idx * 3 + 2]);
                        g.setColor(new Color(r, gv, b));
                        g.fillRect(col * CELL_SIZE, row * CELL_SIZE, CELL_SIZE, CELL_SIZE);
                        if (idx == selectedIndex) {
                            g.setColor(Color.WHITE);
                            g.drawRect(col * CELL_SIZE, row * CELL_SIZE, CELL_SIZE - 1, CELL_SIZE - 1);
                            g.setColor(Color.BLACK);
                            g.drawRect(col * CELL_SIZE + 1, row * CELL_SIZE + 1, CELL_SIZE - 3, CELL_SIZE - 3);
                        }
                    }
                }
            }
        };
        grid.setPreferredSize(new Dimension(GRID_COLS * CELL_SIZE, GRID_ROWS * CELL_SIZE));
        grid.setBorder(BorderFactory.createLineBorder(Color.GRAY));
        grid.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                int col = e.getX() / CELL_SIZE;
                int row = e.getY() / CELL_SIZE;
                if (col >= 0 && col < GRID_COLS && row >= 0 && row < GRID_ROWS) {
                    selectIndex(row * GRID_COLS + col);
                }
            }
        });
        return grid;
    }

    private JPanel buildControls() {
        indexLabel = new JLabel("Index: 0");

        previewSwatch = new JPanel();
        previewSwatch.setPreferredSize(new Dimension(40, 40));
        previewSwatch.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        previewSwatch.setOpaque(true);
        previewSwatch.setBorder(BorderFactory.createLineBorder(Color.BLACK));

        redSlider = new JSlider(0, 255, 0);
        greenSlider = new JSlider(0, 255, 0);
        blueSlider = new JSlider(0, 255, 0);
        redSpinner = new JSpinner(new SpinnerNumberModel(0, 0, 255, 1));
        greenSpinner = new JSpinner(new SpinnerNumberModel(0, 0, 255, 1));
        blueSpinner = new JSpinner(new SpinnerNumberModel(0, 0, 255, 1));

        wireSliderSpinner(redSlider, redSpinner, 0);
        wireSliderSpinner(greenSlider, greenSpinner, 1);
        wireSliderSpinner(blueSlider, blueSpinner, 2);

        JButton pickColor = new JButton("Pick Color...");
        pickColor.addActionListener(e -> {
            Color current = new Color(
                    Byte.toUnsignedInt(working[selectedIndex * 3]),
                    Byte.toUnsignedInt(working[selectedIndex * 3 + 1]),
                    Byte.toUnsignedInt(working[selectedIndex * 3 + 2]));
            Color chosen = JColorChooser.showDialog(this, "Pick Color", current);
            if (chosen != null) {
                setSliders(chosen.getRed(), chosen.getGreen(), chosen.getBlue());
            }
        });

        JButton make = DialogParts.button(
                "New", "Make the palette that suits the track's textures", this::makeFromTextures);
        JButton open = DialogParts.button("Open...", "Load a .PAL or .ACT file", this::open);
        JButton savePal = DialogParts.button("Save .PAL...", "Save for a paint program", () -> save("pal"));
        JButton saveAct = DialogParts.button("Save .ACT...", "Save as the games have it", () -> save("act"));
        redSlider.setEnabled(editable);
        greenSlider.setEnabled(editable);
        blueSlider.setEnabled(editable);
        redSpinner.setEnabled(editable);
        greenSpinner.setEnabled(editable);
        blueSpinner.setEnabled(editable);
        pickColor.setEnabled(editable);
        make.setEnabled(editable);
        open.setEnabled(editable);

        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 0));
        panel.add(indexLabel);
        panel.add(Box.createVerticalStrut(4));
        panel.add(previewSwatch);
        panel.add(Box.createVerticalStrut(8));
        addRgbRow(panel, "R:", redSlider, redSpinner);
        addRgbRow(panel, "G:", greenSlider, greenSpinner);
        addRgbRow(panel, "B:", blueSlider, blueSpinner);
        panel.add(Box.createVerticalStrut(8));
        alignLeft(panel, pickColor);
        panel.add(Box.createVerticalStrut(8));
        panel.add(new javax.swing.JSeparator());
        panel.add(Box.createVerticalStrut(8));
        for (JButton button : new JButton[] {make, open, savePal, saveAct}) {
            alignLeft(panel, button);
        }
        return panel;
    }

    private static void addRgbRow(JPanel parent, String label, JSlider slider, JSpinner spinner) {
        JPanel row = new JPanel(new BorderLayout(4, 0));
        row.add(new JLabel(label), BorderLayout.WEST);
        slider.setPreferredSize(new Dimension(120, slider.getPreferredSize().height));
        row.add(slider, BorderLayout.CENTER);
        spinner.setPreferredSize(new Dimension(55, spinner.getPreferredSize().height));
        row.add(spinner, BorderLayout.EAST);
        parent.add(row);
        parent.add(Box.createVerticalStrut(2));
    }

    private static void alignLeft(JPanel parent, JButton button) {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        row.add(button);
        parent.add(row);
    }

    private void wireSliderSpinner(JSlider slider, JSpinner spinner, int channel) {
        slider.addChangeListener(e -> {
            if (updating) return;
            updating = true;
            spinner.setValue(slider.getValue());
            updating = false;
            writeChannel(channel, slider.getValue());
        });
        spinner.addChangeListener(e -> {
            if (updating) return;
            updating = true;
            slider.setValue(((Number) spinner.getValue()).intValue());
            updating = false;
            writeChannel(channel, slider.getValue());
        });
    }

    private void writeChannel(int channel, int value) {
        working[selectedIndex * 3 + channel] = (byte) value;
        updatePreview();
        colorGrid.repaint();
    }

    private void setSliders(int r, int g, int b) {
        updating = true;
        redSlider.setValue(r);
        greenSlider.setValue(g);
        blueSlider.setValue(b);
        redSpinner.setValue(r);
        greenSpinner.setValue(g);
        blueSpinner.setValue(b);
        updating = false;
        working[selectedIndex * 3] = (byte) r;
        working[selectedIndex * 3 + 1] = (byte) g;
        working[selectedIndex * 3 + 2] = (byte) b;
        updatePreview();
        colorGrid.repaint();
    }

    private void selectIndex(int index) {
        selectedIndex = index;
        indexLabel.setText("Index: " + index);
        int r = Byte.toUnsignedInt(working[index * 3]);
        int g = Byte.toUnsignedInt(working[index * 3 + 1]);
        int b = Byte.toUnsignedInt(working[index * 3 + 2]);
        updating = true;
        redSlider.setValue(r);
        greenSlider.setValue(g);
        blueSlider.setValue(b);
        redSpinner.setValue(r);
        greenSpinner.setValue(g);
        blueSpinner.setValue(b);
        updating = false;
        updatePreview();
        colorGrid.repaint();
    }

    private void updatePreview() {
        int r = Byte.toUnsignedInt(working[selectedIndex * 3]);
        int g = Byte.toUnsignedInt(working[selectedIndex * 3 + 1]);
        int b = Byte.toUnsignedInt(working[selectedIndex * 3 + 2]);
        previewSwatch.setBackground(new Color(r, g, b));
    }

    private void makeFromTextures() {
        byte[] made = OptimalPalette.of(document);
        if (made == null) {
            DialogParts.complain(this, getTitle(), "The track has no textures to take the colours from.");
        } else {
            take(made);
        }
    }

    private void take(byte[] colours) {
        System.arraycopy(colours, 0, working, 0, working.length);
        selectIndex(selectedIndex);
    }

    private void open() {
        Path path = DialogParts.open(
                this, folder, "Open Palette File", "Palettes (*.pal, *.act)", "pal", "act");
        if (path != null) {
            try {
                take(PaletteFiles.read(path));
            } catch (IOException e) {
                DialogParts.complain(this, getTitle(), e.getMessage());
            }
        }
    }

    private void save(String extension) {
        Path path = DialogParts.save(
                this, folder, "Write Palette File", "Palette (*." + extension + ")", extension);
        if (path != null) {
            try {
                PaletteFiles.write(path, working);
            } catch (IOException e) {
                DialogParts.complain(this, getTitle(), "Cannot write " + path + ":\n" + e.getMessage());
            }
        }
    }

    private void accept() {
        accepted = !Arrays.equals(working, document.getPalette().getActData());
        if (accepted) {
            PaletteService.selectCustom(document, working);
        }
        dispose();
    }

    /** @return whether the track's palette was changed */
    public boolean showDialog() {
        setVisible(true);
        return accepted;
    }
}
