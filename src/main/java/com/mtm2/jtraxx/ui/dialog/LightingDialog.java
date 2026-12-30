package com.mtm2.jtraxx.ui.dialog;

import com.mtm2.jtraxx.editor.LightingService.Settings;
import com.mtm2.jtraxx.editor.LightingService.Sun;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.GridLayout;
import java.util.EnumMap;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JSlider;
import javax.swing.SwingConstants;
import javax.swing.WindowConstants;

/** Special, Lighting: how the ground is lit when OK is pressed. */
public final class LightingDialog extends JDialog {
    private final JPanel sliders = new JPanel(new GridLayout(1, 4, 8, 0));
    private final JSlider dark;
    private final JSlider bright;
    private final JSlider altitudeBias;
    private final JSlider shadow;
    private final Map<Sun, JRadioButton> places = new EnumMap<>(Sun.class);
    private boolean accepted;

    public LightingDialog(Frame owner, Settings settings, Sun sun) {
        super(owner, "Lighting", true);
        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        dark = slider("Dark", percent(settings.dark()));
        bright = slider("Bright", percent(settings.bright()));
        altitudeBias = slider("Alt. bias", settings.altitudeBias());
        shadow = slider("Shadow", settings.shadow());
        // Dark never passes Bright: moving one takes the other along.
        dark.addChangeListener(event -> bright.setValue(Math.max(bright.getValue(), dark.getValue())));
        bright.addChangeListener(event -> dark.setValue(Math.min(dark.getValue(), bright.getValue())));

        ButtonGroup group = new ButtonGroup();
        for (Sun place : Sun.values()) {
            JRadioButton button = new JRadioButton("", place == sun);
            button.setToolTipText(place.name().charAt(0) + place.name().substring(1).toLowerCase());
            group.add(button);
            places.put(place, button);
        }
        JPanel compass = new JPanel(new GridLayout(3, 3));
        compass.setBorder(BorderFactory.createTitledBorder("Sun Pos."));
        Component[] cells = {
            new JLabel(), places.get(Sun.NORTH), new JLabel(),
            places.get(Sun.WEST), places.get(Sun.NOON), places.get(Sun.EAST),
            new JLabel(), places.get(Sun.SOUTH), new JLabel(),
        };
        for (Component cell : cells) {
            compass.add(cell);
        }
        JPanel right = new JPanel(new BorderLayout());
        right.add(compass, BorderLayout.NORTH);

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

        JPanel content = new JPanel(new BorderLayout(8, 8));
        content.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        content.add(sliders, BorderLayout.CENTER);
        content.add(right, BorderLayout.EAST);
        content.add(buttons, BorderLayout.SOUTH);
        setContentPane(content);
        pack();
        setResizable(false);
        setLocationRelativeTo(owner);
    }

    private JSlider slider(String title, int value) {
        JSlider slider = new JSlider(SwingConstants.VERTICAL, 0, 100, value);
        slider.setMajorTickSpacing(5);
        slider.setPaintTicks(true);
        JLabel label = new JLabel(value + "%", SwingConstants.CENTER);
        slider.addChangeListener(event -> label.setText(slider.getValue() + "%"));
        JPanel column = new JPanel(new BorderLayout());
        column.add(label, BorderLayout.NORTH);
        column.add(slider, BorderLayout.CENTER);
        DialogParts.titled(column, title);
        sliders.add(column);
        return slider;
    }

    private static int percent(int light) {
        return (100 * light + 127) / 255;
    }

    /** @return false when it was cancelled */
    public boolean showDialog() {
        setVisible(true);
        return accepted;
    }

    public Settings settings() {
        return new Settings(255 * dark.getValue() / 100, 255 * bright.getValue() / 100,
                altitudeBias.getValue(), shadow.getValue());
    }

    public Sun sun() {
        return places.entrySet().stream().filter(entry -> entry.getValue().isSelected())
                .map(Map.Entry::getKey).findFirst().orElse(Sun.NOON);
    }
}
