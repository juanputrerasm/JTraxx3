package com.mtm2.jtraxx.ui.dialog;

import com.mtm2.jtraxx.prefs.ApplicationPreferences;
import com.mtm2.jtraxx.render.api.ViewportColors;
import com.mtm2.jtraxx.render.api.ViewportDefinition.TerrainGridExtentMode;
import com.mtm2.jtraxx.render.api.ViewportDefinition.WaterRenderStyle;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.GridLayout;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JColorChooser;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.JTabbedPane;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;

/** The program options that are not in the side bar. */
public final class PreferencesDialog extends JDialog {
    private final ApplicationPreferences old;

    private final JCheckBox coordinates = new JCheckBox("Show the cell under the mouse");
    private final JCheckBox selectionText = new JCheckBox("Name objects in the view");
    private final JCheckBox underground = new JCheckBox("Show Hellbender underground objects");
    private final JComboBox<String> water = new JComboBox<>(new String[] {"Tint the ground", "Flat blue plane"});
    private final JComboBox<String> extent = new JComboBox<>(new String[] {"Square", "Round"});
    private final JSpinner gamma;
    private final JSpinner moveStep;
    private final JSpinner turnStep;
    private final JSpinner acceleration;
    private final JTextField art;
    private final JTextField models;
    private final JTextField pods;
    private final JTextField sits;
    private final JTextField sounds;
    private final JCheckBox autosave = new JCheckBox("Autosave");
    private final JSpinner minutes;
    private final JCheckBox separate = new JCheckBox("Save to a separate _autosave.txx");
    private final Color[] colors;

    /** @param applied given the changed preferences on Apply and on OK */
    public PreferencesDialog(Frame owner, ApplicationPreferences old, Consumer<ApplicationPreferences> applied) {
        super(owner, "Preferences", true);
        this.old = old;
        coordinates.setSelected(old.showViewportCoordinateLabel());
        selectionText.setSelected(old.showSelectionText());
        underground.setSelected(old.effectiveShowHellbenderUndergroundDefObjects());
        water.setSelectedIndex(old.waterRenderStyle() == WaterRenderStyle.FLAT_BLUE_GRID ? 1 : 0);
        extent.setSelectedIndex(old.terrainGridExtentMode() == TerrainGridExtentMode.CIRCULAR_XY_RADIUS ? 1 : 0);
        gamma = number(old.displayGamma(), 0.5, 2, 0.05);
        moveStep = number(old.cameraMoveStep(), 8, 256, 4);
        turnStep = number(old.cameraTurnStep(), 0.25, 10, 0.25);
        acceleration = number(old.cameraAcceleration(), 1, 4, 0.1);
        art = path(old.artFolder());
        models = path(old.modelsFolder());
        pods = path(old.podFolder());
        sits = path(old.sitFolder());
        sounds = path(old.soundFolder());
        autosave.setSelected(old.autosaveEnabled());
        minutes = number(old.autosaveIntervalMinutes(), 1, 30, 1);
        separate.setSelected(old.autosaveKeepOriginal());
        colors = new Color[] {
            new Color(old.colorSkyTop()), new Color(old.colorSkyBottom()), new Color(old.colorTopDownGrid()),
            new Color(old.colorTerrainWire()), new Color(old.colorObjOutline()), new Color(old.colorCourse())
        };

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("View", form(
                coordinates, new JLabel(), selectionText, new JLabel(), underground, new JLabel(),
                new JLabel("Water"), water, new JLabel("Draw distance"), extent, new JLabel("Gamma"), gamma));
        tabs.addTab("Camera", form(
                new JLabel("Move step"), moveStep, new JLabel("Turn step"), turnStep,
                new JLabel("Shift speeds up by"), acceleration));
        tabs.addTab("Folders", form(
                new JLabel("ART"), folder(art), new JLabel("MODELS"), folder(models), new JLabel("POD"), folder(pods),
                new JLabel("SIT"), folder(sits), new JLabel("Sound"), folder(sounds)));
        tabs.addTab("Autosave", form(
                autosave, new JLabel(), new JLabel("Every (minutes)"), minutes, separate, new JLabel()));
        String[] names = {"Sky top", "Sky bottom", "Map grid", "Terrain wire", "Object outline", "Course"};
        Component[] pickers = new Component[2 * names.length];
        for (int i = 0; i < names.length; i++) {
            pickers[2 * i] = new JLabel(names[i]);
            pickers[2 * i + 1] = colorButton(names[i], i);
        }
        tabs.addTab("Colors", form(pickers));

        JButton apply = new JButton("Apply");
        apply.addActionListener(event -> {
            offerFolders();
            applied.accept(edited());
        });
        JButton ok = new JButton("OK");
        ok.addActionListener(event -> {
            offerFolders();
            applied.accept(edited());
            dispose();
        });
        JButton cancel = new JButton("Cancel");
        cancel.addActionListener(event -> dispose());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.add(apply);
        buttons.add(ok);
        buttons.add(cancel);
        getRootPane().setDefaultButton(ok);
        add(tabs, BorderLayout.CENTER);
        add(buttons, BorderLayout.SOUTH);
        pack();
        setLocationRelativeTo(owner);
    }

    private static JPanel form(Component... cells) {
        JPanel form = new JPanel(new GridLayout(0, 2, 6, 6));
        for (Component cell : cells) {
            form.add(cell);
        }
        JPanel top = new JPanel(new BorderLayout());
        top.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        top.add(form, BorderLayout.NORTH);
        return top;
    }

    private static JSpinner number(double value, double low, double high, double step) {
        return new JSpinner(new SpinnerNumberModel(Math.max(low, Math.min(high, value)), low, high, step));
    }

    private static double value(JSpinner spinner) {
        return ((Number) spinner.getValue()).doubleValue();
    }

    private static JTextField path(Path path) {
        return new JTextField(path == null ? "" : path.toString(), 24);
    }

    private static Path path(JTextField field) {
        String text = field.getText().strip();
        return text.isEmpty() ? null : Path.of(text);
    }

    /** Asks to make the ART and MODELS folders that do not exist. */
    private void offerFolders() {
        for (JTextField field : new JTextField[] {art, models}) {
            Path folder = path(field);
            if (folder == null || Files.exists(folder) || JOptionPane.showConfirmDialog(this,
                    "The folder\n" + folder + "\ndoes not exist. Create it?", getTitle(),
                    JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
                continue;
            }
            try {
                Files.createDirectories(folder);
            } catch (IOException e) {
                DialogParts.complain(this, getTitle(), "The folder could not be created:\n" + e.getMessage());
            }
        }
    }

    private JComponent folder(JTextField field) {
        JButton browse = new JButton("Browse...");
        browse.addActionListener(event -> {
            JFileChooser chooser = new JFileChooser(field.getText().isBlank() ? null : field.getText());
            chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
            if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
                field.setText(chooser.getSelectedFile().getPath());
            }
        });
        JPanel row = new JPanel(new BorderLayout(4, 0));
        row.add(field, BorderLayout.CENTER);
        row.add(browse, BorderLayout.EAST);
        return row;
    }

    private JButton colorButton(String name, int index) {
        JButton button = new JButton();
        button.setOpaque(true);
        button.setBorderPainted(false);
        button.setBackground(colors[index]);
        button.setToolTipText(name);
        button.addActionListener(event -> {
            Color chosen = JColorChooser.showDialog(this, name, colors[index]);
            if (chosen != null) {
                colors[index] = chosen;
                button.setBackground(chosen);
            }
        });
        return button;
    }

    private ApplicationPreferences edited() {
        ViewportColors chosen = new ViewportColors(colors[0].getRGB(), colors[1].getRGB(), colors[2].getRGB(),
                colors[3].getRGB(), colors[4].getRGB(), colors[5].getRGB());
        return new ApplicationPreferences(
                underground.isSelected(), path(art), path(models), path(pods), path(sits), path(sounds),
                old.patternFile(),
                old.zoomPercent(), old.showCourses(), old.showObjects(), old.showGroundBoxes(), old.showModelGrid(),
                old.showGroundBoxGrid(), old.terrainOccludesObjectAndGroundBoxGrids(), selectionText.isSelected(),
                coordinates.isSelected(), old.showWater(), old.showBackdrop(), old.showColliderBoxes(),
                water.getSelectedIndex() == 1 ? WaterRenderStyle.FLAT_BLUE_GRID : WaterRenderStyle.TEXTURED_TINT,
                (float) value(gamma),
                extent.getSelectedIndex() == 1
                        ? TerrainGridExtentMode.CIRCULAR_XY_RADIUS : TerrainGridExtentMode.SQUARE_WORLD_AABB,
                old.cameraX(), old.cameraY(), old.cameraZ(), old.yawDegrees(), old.pitchDegrees(),
                old.lockViewAltitude(), old.sidebarViewExpanded(), old.sidebarCameraExpanded(),
                (int) value(moveStep), value(turnStep), value(acceleration), old.recentTrackPaths(),
                autosave.isSelected(), (int) value(minutes), separate.isSelected(),
                chosen.skyTop(), chosen.skyBottom(), chosen.topDownGrid(), chosen.terrainWire(), chosen.objOutline(),
                chosen.course(), old.terrainBrushWidth(), old.terrainBrushHeight(),
                old.lightDark(), old.lightBright(), old.lightAltitudeBias(), old.lightShadow());
    }
}
