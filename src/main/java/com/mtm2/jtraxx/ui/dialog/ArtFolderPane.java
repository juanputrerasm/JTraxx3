package com.mtm2.jtraxx.ui.dialog;

import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackTexture;
import com.mtm2.jtraxx.io.tex.TextureFiles;
import com.mtm2.jtraxx.ui.panel.TexturePictures;
import com.mtm2.jtraxx.ui.panel.TileGrid;
import com.mtm2.jtraxx.ui.viewport.EditorHost;
import java.awt.BorderLayout;
import java.awt.event.MouseEvent;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.stream.Stream;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

/** The textures in the ART folder, a page at a time. A click adds one to the track. */
final class ArtFolderPane extends JPanel {
    private static final int COLUMNS = 4;
    private static final int ROWS = 6;
    private static final int PAGE = COLUMNS * ROWS;

    private final EditorHost host;
    private final Consumer<List<Path>> load;
    private final JTextField filter = new JTextField(9);
    private final TileGrid grid = new TileGrid(COLUMNS, ROWS, true);
    private final JLabel position = new JLabel(" ");
    private final JButton back = DialogParts.button("<", "Previous page", () -> turnTo(page() - 1));
    private final JButton next = DialogParts.button(">", "Next page", () -> turnTo(page() + 1));
    private List<Path> files = List.of();
    private int first;

    /** @param load adds textures to the track; one, or a page of them */
    ArtFolderPane(EditorHost host, Consumer<List<Path>> load) {
        super(new BorderLayout(4, 4));
        this.host = host;
        this.load = load;
        filter.setToolTipText("Part of a name, or a pattern with * and ?");
        filter.addActionListener(event -> readFolder());
        grid.onPress(this::pressed);
        add(DialogParts.line(filter,
                DialogParts.button("Refresh", "Look into the folder again", this::readFolder),
                DialogParts.button("Add Page", "Load every texture of this page", () -> load.accept(shown()))),
                BorderLayout.NORTH);
        add(grid, BorderLayout.CENTER);
        add(DialogParts.line(back, next, position), BorderLayout.SOUTH);
    }

    private int page() {
        return first / PAGE;
    }

    private void turnTo(int page) {
        first = Math.max(0, Math.min((files.size() - 1) / PAGE, page)) * PAGE;
        showPage();
    }

    private List<Path> shown() {
        return files.subList(first, Math.min(files.size(), first + PAGE));
    }

    /** Reads the names in the folder. */
    void readFolder() {
        try {
            files = find(host.artFolder(), filter.getText());
        } catch (IOException e) {
            files = List.of();
            DialogParts.complain(this, "Textures", "Cannot read the ART folder:\n" + e.getMessage());
        }
        first = 0;
        showPage();
    }

    /** The textures of a folder by name: files of the two sizes a texture can have. */
    static List<Path> find(Path folder, String filter) throws IOException {
        if (folder == null || !Files.isDirectory(folder)) {
            return List.of();
        }
        String pattern = pattern(filter);
        try (Stream<Path> all = Files.list(folder)) {
            return all.filter(path -> name(path).endsWith(".RAW") && title(path).matches(pattern) && isTexture(path))
                    .sorted(Comparator.comparing(ArtFolderPane::name)).toList();
        }
    }

    private static boolean isTexture(Path path) {
        try {
            long size = Files.size(path);
            return size == 64 * 64 || size == 256 * 256;
        } catch (IOException e) {
            return false;
        }
    }

    /** As Traxx: the start of a name, or a pattern when there is a star. */
    private static String pattern(String filter) {
        String text = filter.strip().toUpperCase(Locale.ROOT);
        StringBuilder pattern = new StringBuilder();
        for (char c : (text.contains("*") ? text : text + "*").toCharArray()) {
            pattern.append(c == '*' ? ".*" : c == '?' ? "." : java.util.regex.Pattern.quote(String.valueOf(c)));
        }
        return pattern.toString();
    }

    private static String name(Path path) {
        return path.getFileName().toString().toUpperCase(Locale.ROOT);
    }

    private static String title(Path path) {
        String name = name(path);
        return name.substring(0, name.lastIndexOf('.'));
    }

    /** Draws the page again, in the colours the track has now. */
    void showPage() {
        TrackDocument document = host.document();
        TexturePictures pictures = new TexturePictures();
        List<TileGrid.Tile> tiles = new ArrayList<>();
        for (Path path : document == null ? List.<Path>of() : shown()) {
            TrackTexture texture = null;
            try {
                texture = TextureFiles.read(document, path);
            } catch (IOException e) {
                // It shows as an empty tile.
            }
            tiles.add(new TileGrid.Tile(title(path), texture == null ? null : pictures.of(document, texture)));
        }
        grid.show(tiles, -1);
        back.setEnabled(first > 0);
        next.setEnabled(first + PAGE < files.size());
        position.setText(host.artFolder() == null ? "Set the ART folder in Preferences."
                : files.isEmpty() ? "No textures"
                : first + 1 + " to " + (first + shown().size()) + " of " + files.size());
    }

    private void pressed(int index, MouseEvent event) {
        if (index < 0 || index >= shown().size()) {
            return;
        }
        Path file = shown().get(index);
        if (SwingUtilities.isRightMouseButton(event) || event.isPopupTrigger()) {
            JPopupMenu menu = new JPopupMenu();
            JMenuItem rename = menu.add("Rename...");
            rename.addActionListener(e -> rename(file));
            JMenuItem delete = menu.add("Delete...");
            delete.addActionListener(e -> delete(file));
            menu.show(grid, event.getX(), event.getY());
        } else if (SwingUtilities.isLeftMouseButton(event)) {
            load.accept(List.of(file));
        }
    }

    private boolean isUsed(Path file) {
        boolean used = host.document().getTextures().stream()
                .anyMatch(texture -> TrackDocument.modelBasenameKey(texture.getName()).equals(name(file)));
        if (used) {
            DialogParts.complain(this, "Textures", "Texture \"" + name(file) + "\" is being used!");
        }
        return used;
    }

    private void delete(Path file) {
        if (isUsed(file) || JOptionPane.showConfirmDialog(this,
                "Sure you want to permanently delete \"" + name(file) + "\"?", "Delete Texture",
                JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
            return;
        }
        change(() -> {
            Path palette = TextureFiles.find(file.getParent(), title(file) + ".ACT");
            Files.deleteIfExists(file);
            if (palette != null) {
                Files.deleteIfExists(palette);
            }
        });
    }

    private void rename(Path file) {
        if (isUsed(file)) {
            return;
        }
        String title = TextureNames.ask(this, "Rename Texture", title(file), file.getParent());
        if (title != null) {
            change(() -> {
                Path palette = TextureFiles.find(file.getParent(), title(file) + ".ACT");
                Files.move(file, file.resolveSibling(title + ".raw"));
                if (palette != null) {
                    Files.move(palette, palette.resolveSibling(title + ".act"));
                }
            });
        }
    }

    private interface FileChange {
        void run() throws IOException;
    }

    private void change(FileChange change) {
        try {
            change.run();
        } catch (IOException e) {
            DialogParts.complain(this, "Textures", "The file could not be changed:\n" + e.getMessage());
        }
        int page = page();
        readFolder();
        turnTo(page);
    }
}
