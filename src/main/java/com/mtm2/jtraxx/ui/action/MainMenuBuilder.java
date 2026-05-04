package com.mtm2.jtraxx.ui.action;

import java.util.function.Consumer;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;

/**
 * Builds the main application menu bar.
 */
public final class MainMenuBuilder {
    private final Runnable refocusViewport;

    public MainMenuBuilder(Runnable refocusViewport) {
        this.refocusViewport = refocusViewport != null ? refocusViewport : () -> { };
    }

    public Components build(Actions actions) {
        JMenuBar menuBar = new JMenuBar();

        JMenu file = new JMenu("File");
        file.add(disabledMenuItem("New"));
        file.add(menuItem("Open Track...", actions.chooseAndOpenTrack()));
        JMenu recentTracksMenu = new JMenu("Load recent tracks");
        file.add(recentTracksMenu);
        file.add(menuItem("Reload Track", actions.reloadTrack()));
        file.add(menuItem("Save TXX As...", actions.saveTxxAs()));
        file.addSeparator();
        file.add(menuItem("Write POD File...", actions.writePodFile()));
        file.addSeparator();
        file.add(menuItem("Export View PNG...", actions.exportCurrentViewport()));
        file.addSeparator();
        file.add(menuItem("Exit", actions.exit()));

        JMenu edit = new JMenu("Edit");
        edit.add(menuItem("Track Components...", actions.showTrackComponentsDialog()));
        edit.addSeparator();
        edit.add(menuItem("Extract Models and Art...", actions.extractModelsAndArt()));
        edit.addSeparator();
        edit.add(menuItem("Preferences...", actions.showPreferencesDialog()));

        JMenu view = new JMenu("View");
        view.add(menuItem("Perspective View (3D)", actions.setPerspectiveView()));
        view.add(menuItem("Top Down View (Map)", actions.setTopDownView()));
        view.addSeparator();
        view.add(menuItem("Textures...", actions.showTextureViewer()));
        view.add(menuItem("Models...", actions.showModelViewer()));
        view.add(menuItem("Patterns...", actions.showPatternsDialog()));
        view.addSeparator();
        view.add(menuItem("Cycle Grid", actions.cycleGrid()));
        view.add(menuItem("Zoom In", actions.zoomIn()));
        view.add(menuItem("Zoom Out", actions.zoomOut()));
        view.add(menuItem("Reset Camera", actions.resetCamera()));
        view.addSeparator();
        view.add(menuItem("Track Summary", actions.showTrackSummary()));

        JMenu special = new JMenu("Special");
        special.add(menuItemWithoutViewportRefocus("Lighting...", actions.showLighting()));
        special.add(menuItem("Weather Mask...", actions.editWeatherMask()));
        special.add(menuItem("Random Terrain...", actions.generateRandomTerrain()));
        edit.addSeparator();
        edit.add(menuItem("Copy Terrain as Bitmap", actions.copyTerrainAsBitmap()));
        edit.add(menuItem("Paste Terrain Bitmap", actions.pasteTerrainBitmap()));

        JMenu navigation = new JMenu("Navigation");
        navigation.add(menuItem("Save Location", actions.saveCurrentLocation()));
        navigation.add(menuItem("Return To Location", actions.returnToSavedLocation()));
        JCheckBoxMenuItem lockAltitudeItem = new JCheckBoxMenuItem("Lock View Altitude");
        lockAltitudeItem.addActionListener(event -> actions.lockViewAltitude().accept(lockAltitudeItem.isSelected()));
        navigation.add(lockAltitudeItem);

        JMenu help = new JMenu("Help");
        help.add(menuItem("Keyboard Shortcuts", actions.showKeyboardShortcutsDialog()));
        help.addSeparator();
        help.add(menuItem("About JTraxx", actions.showAboutDialog()));

        menuBar.add(file);
        menuBar.add(edit);
        menuBar.add(view);
        menuBar.add(special);
        menuBar.add(navigation);
        menuBar.add(help);
        return new Components(menuBar, recentTracksMenu, lockAltitudeItem);
    }

    private JMenuItem menuItem(String label, Runnable action) {
        JMenuItem item = new JMenuItem(label);
        item.addActionListener(event -> {
            action.run();
            refocusViewport.run();
        });
        return item;
    }

    private JMenuItem menuItemWithoutViewportRefocus(String label, Runnable action) {
        JMenuItem item = new JMenuItem(label);
        item.addActionListener(event -> action.run());
        return item;
    }

    private static JMenuItem disabledMenuItem(String label) {
        JMenuItem item = new JMenuItem(label);
        item.setEnabled(false);
        return item;
    }

    public record Components(JMenuBar menuBar, JMenu recentTracksMenu, JCheckBoxMenuItem lockAltitudeItem) {
    }

    public record Actions(
            Runnable chooseAndOpenTrack,
            Runnable reloadTrack,
            Runnable saveTxxAs,
            Runnable writePodFile,
            Runnable exportCurrentViewport,
            Runnable exit,
            Runnable showTrackComponentsDialog,
            Runnable extractModelsAndArt,
            Runnable showPreferencesDialog,
            Runnable setPerspectiveView,
            Runnable setTopDownView,
            Runnable showTextureViewer,
            Runnable showModelViewer,
            Runnable showPatternsDialog,
            Runnable cycleGrid,
            Runnable zoomIn,
            Runnable zoomOut,
            Runnable resetCamera,
            Runnable showTrackSummary,
            Runnable showLighting,
            Runnable editWeatherMask,
            Runnable generateRandomTerrain,
            Runnable copyTerrainAsBitmap,
            Runnable pasteTerrainBitmap,
            Runnable saveCurrentLocation,
            Runnable returnToSavedLocation,
            Consumer<Boolean> lockViewAltitude,
            Runnable showKeyboardShortcutsDialog,
            Runnable showAboutDialog) {
    }
}
