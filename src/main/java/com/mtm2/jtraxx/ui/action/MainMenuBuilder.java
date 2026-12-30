package com.mtm2.jtraxx.ui.action;

import java.awt.Component;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.util.function.Consumer;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.KeyStroke;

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
        file.add(menuItemWithAccelerator("New Track", actions.newTrack(), shortcut(KeyEvent.VK_N)));
        file.add(menuItem("New MTM1 Track", actions.newMtm1Track()));
        file.add(menuItemWithAccelerator("Open Track...", actions.chooseAndOpenTrack(), shortcut(KeyEvent.VK_O)));
        file.add(menuItem("Clone SIT Track...", actions.cloneTrack()));
        JMenu recentTracksMenu = new JMenu("Load recent tracks");
        file.add(recentTracksMenu);
        file.add(menuItem("Reload Track", actions.reloadTrack()));
        JMenuItem saveItem = menuItemWithAccelerator("Save", actions.saveTxx(), shortcut(KeyEvent.VK_S));
        file.add(saveItem);
        file.add(menuItem("Save TXX As...", actions.saveTxxAs()));
        file.addSeparator();
        file.add(menuItemWithAccelerator("Write POD File...", actions.writePodFile(), shortcut(KeyEvent.VK_W)));
        file.addSeparator();
        file.add(menuItem("Export View PNG...", actions.exportCurrentViewport()));
        file.add(menuItemWithAccelerator("Print View...", actions.printView(), shortcut(KeyEvent.VK_P)));
        file.addSeparator();
        file.add(menuItem("Exit", actions.exit()));

        JMenu edit = new JMenu("Edit");
        JMenuItem undoItem = menuItemWithAccelerator("Undo", actions.undo(), shortcut(KeyEvent.VK_Z));
        edit.add(undoItem);
        JMenuItem redoItem = menuItemWithAccelerator("Redo", actions.redo(), shortcut(KeyEvent.VK_Y));
        edit.add(redoItem);
        edit.addSeparator();
        edit.add(menuItem("Track Components...", actions.showTrackComponentsDialog()));
        edit.addSeparator();
        edit.add(menuItem("Extract Models and Art...", actions.extractModelsAndArt()));
        edit.addSeparator();
        edit.add(menuItem("Preferences...", actions.showPreferencesDialog()));

        JMenu view = new JMenu("View");
        view.add(menuItem("Perspective View (3D)", actions.setPerspectiveView()));
        view.add(menuItem("Top Down View (Map)", actions.setTopDownView()));
        BarItems barItems = new BarItems(new JMenu("Bars"));
        view.add(barItems.menu());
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
        view.add(menuItem("Track Statistics...", actions.showTrackStatistics()));

        JMenu special = new JMenu("Special");
        special.add(menuItemWithoutViewportRefocus("Lighting...", actions.showLighting()));
        special.add(menuItem("Weather Mask...", actions.editWeatherMask()));
        special.add(menuItem("Random Terrain...", actions.generateRandomTerrain()));
        special.add(menuItem("Palette...", actions.showPaletteEditor()));
        special.add(menuItem("Texture Transitions...", actions.showTextureTransitions()));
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
        help.add(menuItemWithoutViewportRefocus("Contents", actions.showHelp()));
        help.add(menuItemWithoutViewportRefocus("Keyboard Summary", actions.showKeyboardSummary()));
        help.addSeparator();
        help.add(menuItem("About JTraxx", actions.showAboutDialog()));

        menuBar.add(file);
        menuBar.add(edit);
        menuBar.add(view);
        menuBar.add(special);
        menuBar.add(navigation);
        menuBar.add(help);
        return new Components(menuBar, recentTracksMenu, barItems, lockAltitudeItem, undoItem, redoItem, saveItem);
    }

    /** Command on a Mac, Ctrl elsewhere. */
    private static KeyStroke shortcut(int keyCode) {
        int mask = java.awt.GraphicsEnvironment.isHeadless()
                ? InputEvent.CTRL_DOWN_MASK
                : java.awt.Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();
        return KeyStroke.getKeyStroke(keyCode, mask);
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

    private JMenuItem menuItemWithAccelerator(String label, Runnable action, KeyStroke accelerator) {
        JMenuItem item = new JMenuItem(label);
        item.setAccelerator(accelerator);
        item.addActionListener(event -> action.run());
        return item;
    }

    public record Components(
            JMenuBar menuBar,
            JMenu recentTracksMenu,
            BarItems barItems,
            JCheckBoxMenuItem lockAltitudeItem,
            JMenuItem undoItem,
            JMenuItem redoItem,
            JMenuItem saveItem) {
    }

    /** The menu that shows and hides the bars around the picture. */
    public record BarItems(JMenu menu) {
        public void show(String name, Component bar) {
            JCheckBoxMenuItem item = new JCheckBoxMenuItem(name, true);
            item.addActionListener(event -> bar.setVisible(item.isSelected()));
            menu.add(item);
        }
    }

    public record Actions(
            Runnable newTrack,
            Runnable newMtm1Track,
            Runnable chooseAndOpenTrack,
            Runnable reloadTrack,
            Runnable saveTxx,
            Runnable saveTxxAs,
            Runnable writePodFile,
            Runnable exportCurrentViewport,
            Runnable printView,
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
            Runnable showHelp,
            Runnable showKeyboardSummary,
            Runnable showAboutDialog,
            Runnable cloneTrack,
            Runnable showTrackStatistics,
            Runnable undo,
            Runnable redo,
            Runnable showPaletteEditor,
            Runnable showTextureTransitions) {
    }
}
