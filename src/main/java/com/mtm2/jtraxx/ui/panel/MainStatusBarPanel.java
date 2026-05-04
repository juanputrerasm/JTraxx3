package com.mtm2.jtraxx.ui.panel;

import java.awt.BorderLayout;
import java.awt.Dimension;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.UIManager;

/**
 * Bottom status strip for the desktop shell.
 */
public final class MainStatusBarPanel extends JPanel {

    public MainStatusBarPanel(
            JLabel statusLabel,
            JProgressBar loadProgressBar,
            JLabel cameraLocationLabel,
            JLabel controlsLabel) {
        super(new BorderLayout());
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, UIManager.getColor("Separator.foreground")),
                BorderFactory.createEmptyBorder(4, 8, 4, 8)));

        JPanel left = new JPanel(new BorderLayout(8, 0));
        left.setOpaque(false);
        loadProgressBar.setStringPainted(true);
        loadProgressBar.setVisible(false);
        loadProgressBar.setValue(0);
        loadProgressBar.setPreferredSize(new Dimension(150, loadProgressBar.getPreferredSize().height));
        left.add(statusLabel, BorderLayout.WEST);
        left.add(loadProgressBar, BorderLayout.CENTER);
        add(left, BorderLayout.WEST);

        cameraLocationLabel.setBorder(BorderFactory.createEmptyBorder(0, 24, 0, 0));
        add(cameraLocationLabel, BorderLayout.CENTER);
        add(controlsLabel, BorderLayout.EAST);
    }
}
