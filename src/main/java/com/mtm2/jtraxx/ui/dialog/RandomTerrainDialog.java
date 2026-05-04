package com.mtm2.jtraxx.ui.dialog;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.image.BufferedImage;
import java.util.Random;
import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;

public final class RandomTerrainDialog extends JDialog {
    private static final int SIZE = 256;

    private final JLabel previewLabel = new JLabel();
    private final JSpinner seedSpinner = new JSpinner(new SpinnerNumberModel(0, 0, Integer.MAX_VALUE, 1));
    private final JSlider baseSlider = new JSlider(0, 255, 100);
    private final JSlider rangeSlider = new JSlider(0, 255, 70);
    private final JSlider smoothSlider = new JSlider(0, 8, 3);
    private byte[] generated = new byte[SIZE * SIZE];
    private boolean accepted;

    public RandomTerrainDialog(java.awt.Frame owner) {
        super(owner, "Random Terrain", true);
        buildUi();
        rebuild();
        pack();
        setResizable(false);
        setLocationRelativeTo(owner);
    }

    public boolean showDialog() {
        setVisible(true);
        return accepted;
    }

    public byte[] terrain() {
        return generated.clone();
    }

    private void buildUi() {
        JPanel content = new JPanel(new BorderLayout(10, 10));
        content.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        previewLabel.setPreferredSize(new Dimension(SIZE, SIZE));
        previewLabel.setBorder(BorderFactory.createLineBorder(Color.GRAY));
        content.add(previewLabel, BorderLayout.CENTER);

        JPanel controls = new JPanel(new GridLayout(0, 2, 6, 6));
        controls.setBorder(BorderFactory.createTitledBorder("Settings"));
        controls.add(new JLabel("Seed"));
        controls.add(seedSpinner);
        controls.add(new JLabel("Ground Level"));
        controls.add(baseSlider);
        controls.add(new JLabel("Height Range"));
        controls.add(rangeSlider);
        controls.add(new JLabel("Smooth Passes"));
        controls.add(smoothSlider);
        content.add(controls, BorderLayout.EAST);

        JButton rebuild = new JButton("Rebuild");
        rebuild.addActionListener(event -> rebuild());
        JButton randomSeed = new JButton("Random Seed");
        randomSeed.addActionListener(event -> {
            seedSpinner.setValue(new Random().nextInt(Integer.MAX_VALUE));
            rebuild();
        });
        JButton ok = new JButton("OK");
        ok.addActionListener(event -> {
            accepted = true;
            dispose();
        });
        JButton cancel = new JButton("Cancel");
        cancel.addActionListener(event -> dispose());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.add(rebuild);
        buttons.add(randomSeed);
        buttons.add(ok);
        buttons.add(cancel);
        content.add(buttons, BorderLayout.SOUTH);
        setContentPane(content);
    }

    private void rebuild() {
        generated = generate(
                ((Number) seedSpinner.getValue()).longValue(),
                baseSlider.getValue(),
                rangeSlider.getValue(),
                smoothSlider.getValue());
        previewLabel.setIcon(new ImageIcon(preview(generated)));
    }

    private static byte[] generate(long seed, int base, int range, int smoothPasses) {
        Random random = new Random(seed);
        byte[] data = new byte[SIZE * SIZE];
        for (int i = 0; i < data.length; i++) {
            int value = base + random.nextInt(range * 2 + 1) - range;
            data[i] = (byte) clamp(value, 0, 255);
        }
        byte[] scratch = new byte[data.length];
        for (int pass = 0; pass < smoothPasses; pass++) {
            for (int y = 0; y < SIZE; y++) {
                for (int x = 0; x < SIZE; x++) {
                    int sum = 0;
                    int count = 0;
                    for (int yy = Math.max(0, y - 1); yy <= Math.min(SIZE - 1, y + 1); yy++) {
                        for (int xx = Math.max(0, x - 1); xx <= Math.min(SIZE - 1, x + 1); xx++) {
                            sum += Byte.toUnsignedInt(data[xx + yy * SIZE]);
                            count++;
                        }
                    }
                    scratch[x + y * SIZE] = (byte) (sum / count);
                }
            }
            byte[] swap = data;
            data = scratch;
            scratch = swap;
        }
        return data;
    }

    private static BufferedImage preview(byte[] data) {
        BufferedImage image = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
        for (int i = 0; i < data.length; i++) {
            int v = Byte.toUnsignedInt(data[i]);
            image.setRGB(i % SIZE, i / SIZE, 0xFF000000 | (v << 16) | (v << 8) | v);
        }
        return image;
    }

    private static int clamp(int value, int min, int max) {
        if (value < min) {
            return min;
        }
        if (value > max) {
            return max;
        }
        return value;
    }
}



