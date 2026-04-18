package com.guitarbill.jtraxx3.ui;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JSlider;
import javax.swing.WindowConstants;

/**
 * Lightweight replica of the legacy lighting dialog.
 *
 * <p>The controls are intentionally informational for now because JTraxx3 keeps
 * editor rendering neutral and does not apply game-engine lighting to the viewport.
 */
final class LightingDialog extends JDialog {
    LightingDialog(JTraxx3MainWindow owner) {
        super(owner, "Lighting", false);
        setDefaultCloseOperation(WindowConstants.HIDE_ON_CLOSE);
        setLayout(new BorderLayout(8, 8));

        JLabel note = new JLabel("Stored as track metadata only. Editor render stays neutral.");
        note.setBorder(BorderFactory.createEmptyBorder(8, 8, 0, 8));
        add(note, BorderLayout.NORTH);

        JPanel center = new JPanel(new BorderLayout(8, 8));
        center.setBorder(BorderFactory.createEmptyBorder(0, 8, 8, 8));
        center.add(buildSliderGroup(), BorderLayout.CENTER);
        center.add(buildSunPositionPanel(), BorderLayout.EAST);
        add(center, BorderLayout.CENTER);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        JButton close = new JButton("OK");
        close.addActionListener(event -> setVisible(false));
        buttons.add(close);
        add(buttons, BorderLayout.SOUTH);

        pack();
        setResizable(false);
        setLocationRelativeTo(owner);
    }

    private JPanel buildSliderGroup() {
        JPanel panel = new JPanel(new GridLayout(1, 4, 8, 0));
        panel.add(createSliderColumn("Dark", 60));
        panel.add(createSliderColumn("Bright", 93));
        panel.add(createSliderColumn("Alt. bias", 0));
        panel.add(createSliderColumn("Shadow", 0));
        return panel;
    }

    private JPanel createSliderColumn(String title, int value) {
        JPanel column = new JPanel();
        column.setLayout(new BoxLayout(column, BoxLayout.Y_AXIS));
        JLabel label = new JLabel(title + " " + value + "%");
        JSlider slider = new JSlider(JSlider.VERTICAL, 0, 100, value);
        slider.setEnabled(false);
        column.add(label);
        column.add(slider);
        return column;
    }

    private JPanel buildSunPositionPanel() {
        JPanel outer = new JPanel(new BorderLayout(4, 4));
        outer.setBorder(BorderFactory.createTitledBorder("Sun Pos."));
        JPanel grid = new JPanel(new GridLayout(3, 3, 6, 6));
        for (int i = 0; i < 9; i++) {
            if (i == 4) {
                grid.add(new JLabel(""));
                continue;
            }
            JRadioButton button = new JRadioButton();
            button.setEnabled(false);
            if (i == 5) {
                button.setSelected(true);
            }
            grid.add(button);
        }
        outer.add(grid, BorderLayout.CENTER);
        return outer;
    }
}
