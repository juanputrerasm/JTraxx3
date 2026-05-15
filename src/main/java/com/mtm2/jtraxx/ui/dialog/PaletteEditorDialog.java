package com.mtm2.jtraxx.ui.dialog;

import com.mtm2.jtraxx.domain.track.TrackPalette;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.Graphics;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JColorChooser;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;
import javax.swing.WindowConstants;
import javax.swing.filechooser.FileNameExtensionFilter;

public final class PaletteEditorDialog extends JDialog {
    private static final int GRID_COLS = 16;
    private static final int GRID_ROWS = 16;
    private static final int CELL_SIZE = 22;

    private final TrackPalette palette;
    private final Runnable invalidate;
    private final boolean editable;
    private final byte[] working = new byte[768];

    private int selectedIndex;
    private JPanel colorGrid;
    private JLabel indexLabel;
    private JPanel previewSwatch;
    private JSlider redSlider, greenSlider, blueSlider;
    private JSpinner redSpinner, greenSpinner, blueSpinner;
    private boolean updating;

    public PaletteEditorDialog(Frame owner, TrackPalette palette, Runnable invalidate) {
        this(owner, palette, invalidate, true);
    }

    public PaletteEditorDialog(Frame owner, TrackPalette palette, Runnable invalidate, boolean editable) {
        super(owner, "Palette Editor", true);
        this.palette = palette;
        this.invalidate = invalidate != null ? invalidate : () -> { };
        this.editable = editable;
        byte[] src = palette.getActData();
        if (src != null && src.length >= 768) {
            System.arraycopy(src, 0, working, 0, 768);
        }
        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        buildUi();
        selectIndex(0);
        pack();
        setResizable(false);
        setLocationRelativeTo(owner);
    }

    private void buildUi() {
        colorGrid = buildColorGrid();
        JPanel controls = buildControls();
        JPanel buttons = buildButtons();

        JPanel content = new JPanel(new BorderLayout(8, 8));
        content.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        content.add(colorGrid, BorderLayout.CENTER);
        content.add(controls, BorderLayout.EAST);
        content.add(buttons, BorderLayout.SOUTH);
        setContentPane(content);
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

        JButton loadAct = new JButton("Load .ACT...");
        loadAct.addActionListener(e -> loadActFile());
        JButton saveAct = new JButton("Save .ACT...");
        saveAct.addActionListener(e -> saveActFile());
        redSlider.setEnabled(editable);
        greenSlider.setEnabled(editable);
        blueSlider.setEnabled(editable);
        redSpinner.setEnabled(editable);
        greenSpinner.setEnabled(editable);
        blueSpinner.setEnabled(editable);
        pickColor.setEnabled(editable);
        loadAct.setEnabled(editable);
        saveAct.setEnabled(editable);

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
        alignLeft(panel, loadAct);
        panel.add(Box.createVerticalStrut(4));
        alignLeft(panel, saveAct);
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

    private void applyToPalette() {
        byte[] dest = palette.getActData();
        if (dest == null || dest.length < 768) {
            palette.setActData(working.clone());
        } else {
            System.arraycopy(working, 0, dest, 0, 768);
        }
        invalidate.run();
    }

    private JPanel buildButtons() {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        JButton ok = new JButton("OK");
        JButton apply = new JButton("Apply");
        JButton cancel = new JButton("Cancel");
        ok.addActionListener(e -> { applyToPalette(); dispose(); });
        apply.addActionListener(e -> applyToPalette());
        cancel.addActionListener(e -> dispose());
        ok.setEnabled(editable);
        apply.setEnabled(editable);
        panel.add(ok);
        panel.add(apply);
        panel.add(cancel);
        getRootPane().setDefaultButton(ok);
        return panel;
    }

    private void loadActFile() {
        JFileChooser chooser = new JFileChooser();
        chooser.setFileFilter(new FileNameExtensionFilter("Palette files (*.act)", "act"));
        chooser.setDialogTitle("Load Palette (.ACT)");
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        Path path = chooser.getSelectedFile().toPath();
        try {
            byte[] data = Files.readAllBytes(path);
            if (data.length < 768) {
                JOptionPane.showMessageDialog(this, "File too small — expected at least 768 bytes.", "Load .ACT", JOptionPane.ERROR_MESSAGE);
                return;
            }
            System.arraycopy(data, 0, working, 0, 768);
            selectIndex(selectedIndex);
            colorGrid.repaint();
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Load .ACT", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void saveActFile() {
        JFileChooser chooser = new JFileChooser();
        chooser.setFileFilter(new FileNameExtensionFilter("Palette files (*.act)", "act"));
        chooser.setDialogTitle("Save Palette (.ACT)");
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        Path path = chooser.getSelectedFile().toPath();
        if (!path.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".act")) {
            path = path.resolveSibling(path.getFileName() + ".ACT");
        }
        try {
            Files.write(path, working);
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Save .ACT", JOptionPane.ERROR_MESSAGE);
        }
    }
}
