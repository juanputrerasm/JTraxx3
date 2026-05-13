package com.mtm2.jtraxx.ui.action;

import java.awt.Insets;
import javax.swing.AbstractButton;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JToggleButton;
import javax.swing.JToolBar;

/**
 * Builds the main application toolbar.
 */
public final class MainToolbarBuilder {
    private final Runnable refocusViewport;

    public MainToolbarBuilder(Runnable refocusViewport) {
        this.refocusViewport = refocusViewport != null ? refocusViewport : () -> { };
    }

    public JToolBar build(Controls controls, Actions actions) {
        JToolBar toolBar = new JToolBar();
        toolBar.setFloatable(false);

        JButton newTrackButton = new JButton("New");
        newTrackButton.setFocusable(false);
        newTrackButton.setMargin(new Insets(4, 8, 4, 8));
        newTrackButton.addActionListener(event -> actions.newTrack().run());
        installViewportRefocus(newTrackButton);
        toolBar.add(newTrackButton);
        toolBar.add(toolButton("Open", actions.chooseAndOpenTrack()));
        toolBar.add(toolButton("Save", actions.saveTxxAs()));
        toolBar.addSeparator();
        toolBar.add(toolButton("Components", actions.showTrackComponentsDialog()));
        toolBar.add(toolButton("Write POD", actions.writePodFile()));
        toolBar.addSeparator();
        toolBar.add(configureViewButton(controls.perspectiveButton(), actions.setPerspectiveView()));
        toolBar.add(configureViewButton(controls.topDownButton(), actions.setTopDownView()));
        toolBar.addSeparator();

        controls.gridModeButton().setFocusable(false);
        controls.gridModeButton().addActionListener(event -> actions.cycleGrid().run());
        installViewportRefocus(controls.gridModeButton());
        toolBar.add(controls.gridModeButton());
        toolBar.addSeparator();

        ButtonGroup modeGroup = new ButtonGroup();
        modeGroup.add(controls.terrainModeButton());
        modeGroup.add(controls.texturesModeButton());
        modeGroup.add(controls.courseModeButton());
        modeGroup.add(controls.objectsModeButton());
        modeGroup.add(controls.groundBoxesModeButton());
        toolBar.add(modeToolbarButton(controls.terrainModeButton()));
        toolBar.add(modeToolbarButton(controls.texturesModeButton()));
        toolBar.add(modeToolbarButton(controls.courseModeButton()));
        toolBar.add(modeToolbarButton(controls.objectsModeButton()));
        toolBar.add(modeToolbarButton(controls.groundBoxesModeButton()));
        return toolBar;
    }

    private JButton toolButton(String label, Runnable action) {
        JButton button = new JButton(label);
        button.setFocusable(false);
        button.setMargin(new Insets(4, 8, 4, 8));
        button.addActionListener(event -> action.run());
        installViewportRefocus(button);
        return button;
    }

    private JButton configureViewButton(JButton button, Runnable action) {
        button.setFocusable(false);
        button.setMargin(new Insets(4, 8, 4, 8));
        button.addActionListener(event -> action.run());
        installViewportRefocus(button);
        return button;
    }

    private JToggleButton modeToolbarButton(JToggleButton button) {
        button.setFocusable(false);
        return button;
    }

    private void installViewportRefocus(AbstractButton button) {
        if (button != null) {
            button.addActionListener(event -> refocusViewport.run());
        }
    }

    public record Controls(
            JButton perspectiveButton,
            JButton topDownButton,
            JButton gridModeButton,
            JToggleButton terrainModeButton,
            JToggleButton texturesModeButton,
            JToggleButton courseModeButton,
            JToggleButton objectsModeButton,
            JToggleButton groundBoxesModeButton) {
    }

    public record Actions(
            Runnable newTrack,
            Runnable chooseAndOpenTrack,
            Runnable saveTxxAs,
            Runnable showTrackComponentsDialog,
            Runnable writePodFile,
            Runnable setPerspectiveView,
            Runnable setTopDownView,
            Runnable cycleGrid) {
    }
}
