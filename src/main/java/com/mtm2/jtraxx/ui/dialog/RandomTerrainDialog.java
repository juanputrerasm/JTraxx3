package com.mtm2.jtraxx.ui.dialog;

import com.mtm2.jtraxx.editor.TerrainGenerator;
import com.mtm2.jtraxx.editor.TerrainGenerator.Settings;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.GridLayout;
import java.awt.image.BufferedImage;
import java.util.Random;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JSlider;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;
import javax.swing.WindowConstants;

/** Generate Terrain, with a preview that follows the settings. North is at its top. */
public final class RandomTerrainDialog extends JDialog {
    private static final int SIDE = 256;

    private final TerrainGenerator generator = new TerrainGenerator();
    private final JLabel preview = new JLabel();
    private final JRadioButton classic;
    private final JRadioButton fractal;
    private final JSpinner seed;
    private final JLabel groundLabel = new JLabel();
    private final JLabel hillLabel = new JLabel();
    private final JLabel valleyLabel = new JLabel();
    private final JLabel smoothnessLabel = new JLabel();
    private final JSlider ground;
    private final JSlider hill;
    private final JSlider valley;
    private final JSlider smoothness;
    private byte[] terrain;
    private boolean accepted;

    public RandomTerrainDialog(Frame owner, Settings settings) {
        super(owner, "Generate Terrain", true);
        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        classic = new JRadioButton("Classic", !settings.fractal());
        fractal = new JRadioButton("Fractal", settings.fractal());
        ButtonGroup modes = new ButtonGroup();
        modes.add(classic);
        modes.add(fractal);
        seed = new JSpinner(new SpinnerNumberModel(settings.seed(), Integer.MIN_VALUE, Integer.MAX_VALUE, 1));
        seed.setEditor(new JSpinner.NumberEditor(seed, "0"));
        ground = new JSlider(0, 255, settings.ground());
        hill = new JSlider(0, 255, settings.hill());
        valley = new JSlider(0, 255, settings.valley());
        smoothness = new JSlider(0, 100, settings.smoothness());

        JButton random = new JButton("Random");
        random.addActionListener(event -> seed.setValue(new Random().nextInt(256)));
        JPanel controls = new JPanel(new GridLayout(0, 1, 0, 2));
        JPanel mode = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        mode.add(classic);
        mode.add(fractal);
        controls.add(mode);
        JPanel seedRow = new JPanel(new BorderLayout(6, 0));
        seedRow.add(new JLabel("Seed"), BorderLayout.WEST);
        seedRow.add(seed, BorderLayout.CENTER);
        seedRow.add(random, BorderLayout.EAST);
        controls.add(seedRow);
        controls.add(groundLabel);
        controls.add(ground);
        controls.add(hillLabel);
        controls.add(hill);
        controls.add(valleyLabel);
        controls.add(valley);
        controls.add(smoothnessLabel);
        controls.add(smoothness);

        classic.addItemListener(event -> rebuild());
        seed.addChangeListener(event -> rebuild());
        for (JSlider slider : new JSlider[] {ground, hill, valley, smoothness}) {
            slider.addChangeListener(event -> rebuild());
        }

        JButton ok = new JButton("OK");
        ok.addActionListener(event -> {
            accepted = true;
            dispose();
        });
        JButton cancel = new JButton("Cancel");
        cancel.addActionListener(event -> dispose());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.add(ok);
        buttons.add(cancel);
        getRootPane().setDefaultButton(ok);

        preview.setBorder(BorderFactory.createLineBorder(Color.GRAY));
        rebuild();
        JPanel content = new JPanel(new BorderLayout(10, 10));
        content.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        content.add(preview, BorderLayout.WEST);
        content.add(controls, BorderLayout.CENTER);
        content.add(buttons, BorderLayout.SOUTH);
        setContentPane(content);
        pack();
        setResizable(false);
        setLocationRelativeTo(owner);
    }

    private void rebuild() {
        groundLabel.setText("Ground level: " + ground.getValue());
        hillLabel.setText((classic.isSelected() ? "Max hill height: " : "Max range: ") + hill.getValue());
        valleyLabel.setText((classic.isSelected() ? "Min valley depth: " : "Roughness: ") + valley.getValue());
        smoothnessLabel.setText("Smoothness: " + smoothness.getValue() + "%");
        ground.setEnabled(classic.isSelected());
        groundLabel.setEnabled(classic.isSelected());
        terrain = generator.generate(settings());
        BufferedImage image = new BufferedImage(SIDE, SIDE, BufferedImage.TYPE_INT_RGB);
        for (int i = 0; i < terrain.length; i++) {
            image.setRGB(i % SIDE, SIDE - 1 - i / SIDE, Byte.toUnsignedInt(terrain[i]) * 0x010101);
        }
        preview.setIcon(new ImageIcon(image));
    }

    /** @return false when it was cancelled */
    public boolean showDialog() {
        setVisible(true);
        return accepted;
    }

    public Settings settings() {
        return new Settings(fractal.isSelected(), ((Number) seed.getValue()).intValue(), ground.getValue(),
                hill.getValue(), valley.getValue(), smoothness.getValue());
    }

    public byte[] terrain() {
        return terrain;
    }
}
