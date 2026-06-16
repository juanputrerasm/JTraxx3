package com.mtm2.jtraxx.ui.dialog;

import com.mtm2.jtraxx.render.api.LightingSettings;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.GridLayout;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JSlider;
import javax.swing.WindowConstants;

public final class LightingDialog extends JDialog {
    private final JSlider darkSlider;
    private final JLabel darkLabel;
    private final JSlider brightSlider;
    private final JLabel brightLabel;
    private final JRadioButton[] sunButtons = new JRadioButton[9];
    private final Runnable onChange;

    public LightingDialog(Frame owner, Runnable onChange) {
        super(owner, "Lighting", false);
        this.onChange = onChange != null ? onChange : () -> {};
        setDefaultCloseOperation(WindowConstants.HIDE_ON_CLOSE);
        setLayout(new BorderLayout(8, 8));

        darkSlider = new JSlider(JSlider.VERTICAL, 0, 100, 100);
        darkLabel = new JLabel("100%");
        brightSlider = new JSlider(JSlider.VERTICAL, 0, 100, 100);
        brightLabel = new JLabel("100%");

        JPanel center = new JPanel(new BorderLayout(8, 8));
        center.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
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

    public LightingSettings getLightingSettings() {
        float dark = darkSlider.getValue() / 100.0f;
        float bright = brightSlider.getValue() / 100.0f;
        int sunIndex = selectedSunIndex();
        return new LightingSettings(sunIndex, dark, Math.max(dark, bright));
    }

    private int selectedSunIndex() {
        for (int i = 0; i < sunButtons.length; i++) {
            if (sunButtons[i] != null && sunButtons[i].isSelected()) {
                return i;
            }
        }
        return 5;
    }

    private JPanel buildSliderGroup() {
        JPanel panel = new JPanel(new GridLayout(1, 2, 8, 0));
        panel.add(createSliderColumn("Dark", darkSlider, darkLabel));
        panel.add(createSliderColumn("Bright", brightSlider, brightLabel));
        return panel;
    }

    private JPanel createSliderColumn(String title, JSlider slider, JLabel label) {
        slider.addChangeListener(e -> {
            label.setText(slider.getValue() + "%");
            onChange.run();
        });
        JPanel column = new JPanel();
        column.setLayout(new BoxLayout(column, BoxLayout.Y_AXIS));
        column.add(label);
        column.add(slider);
        column.setBorder(BorderFactory.createTitledBorder(title));
        return column;
    }

    private JPanel buildSunPositionPanel() {
        JPanel outer = new JPanel(new BorderLayout(4, 4));
        outer.setBorder(BorderFactory.createTitledBorder("Sun Pos."));
        JPanel grid = new JPanel(new GridLayout(3, 3, 6, 6));
        ButtonGroup group = new ButtonGroup();
        for (int i = 0; i < 9; i++) {
            if (i == 4) {
                grid.add(new JLabel(""));
                sunButtons[i] = null;
                continue;
            }
            JRadioButton btn = new JRadioButton();
            btn.setSelected(i == 5);
            group.add(btn);
            btn.addActionListener(e -> onChange.run());
            sunButtons[i] = btn;
            grid.add(btn);
        }
        outer.add(grid, BorderLayout.CENTER);
        return outer;
    }
}
