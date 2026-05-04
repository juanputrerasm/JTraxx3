package com.mtm2.jtraxx.ui.panel;

import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSlider;

/**
 * Compact map summary panel shown above the editor sidebar.
 */
public final class MapAreaPanel extends JPanel {

    public MapAreaPanel(
            JLabel trackLabel,
            RenderViewportPanel miniMapPanel,
            JLabel visibleGridLabel,
            JSlider visibleGridSlider) {
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setBorder(BorderFactory.createEmptyBorder(8, 8, 0, 8));

        trackLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        trackLabel.setFont(trackLabel.getFont().deriveFont(Font.BOLD));
        miniMapPanel.setAlignmentX(Component.CENTER_ALIGNMENT);
        visibleGridLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        visibleGridSlider.setAlignmentX(Component.CENTER_ALIGNMENT);
        visibleGridSlider.setMaximumSize(new Dimension(180, visibleGridSlider.getPreferredSize().height));

        add(trackLabel);
        add(Box.createVerticalStrut(4));
        add(miniMapPanel);
        add(Box.createVerticalStrut(8));
        add(visibleGridLabel);
        add(visibleGridSlider);
    }
}
