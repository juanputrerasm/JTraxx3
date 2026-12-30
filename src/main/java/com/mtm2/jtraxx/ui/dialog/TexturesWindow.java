package com.mtm2.jtraxx.ui.dialog;

import com.mtm2.jtraxx.domain.track.AnimatedTexture;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackDocument.TrackOrigin;
import com.mtm2.jtraxx.domain.track.TrackTexture;
import com.mtm2.jtraxx.editor.TextureAnimationService;
import com.mtm2.jtraxx.editor.TextureEditService;
import com.mtm2.jtraxx.editor.TileCut;
import com.mtm2.jtraxx.io.tex.TextureFiles;
import com.mtm2.jtraxx.ui.panel.IndexedBitmap;
import com.mtm2.jtraxx.ui.panel.PictureClipboard;
import com.mtm2.jtraxx.ui.panel.TexturePictures;
import com.mtm2.jtraxx.ui.panel.TileGrid;
import com.mtm2.jtraxx.ui.viewport.EditorHost;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Frame;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JToggleButton;
import javax.swing.ScrollPaneConstants;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;

/** The track's terrain textures. The chosen one is what the texture and ground box tools paint with. */
public final class TexturesWindow extends TrackWindow {
    private static final String[] TYPES = {
        "Default", "Cement", "Dirt", "Water", "Mud", "Sand", "Grass", "Gravel", "Ice", "Snow", "Metal", "Wood", "Rocks"
    };
    private static final int MAX_DEPTH = 99;
    private static final int COLUMNS = 6;
    private static final int ROWS = 7;

    private final EditorHost host;
    private final TextureEditService textures = new TextureEditService();
    private final TextureAnimationService animations = new TextureAnimationService();
    private final TexturePictures pictures = new TexturePictures();
    private final TileGrid grid = new TileGrid(COLUMNS, ROWS, false);
    private final JLabel name = new JLabel(" ");
    private final JComboBox<String> type = new JComboBox<>(TYPES);
    private final JSpinner depth = new JSpinner(new SpinnerNumberModel(0, 0, MAX_DEPTH, 1));
    private final JButton loadFile = DialogParts.button("Load...", "Load textures from RAW files", this::chooseFiles);
    private final JButton cut = DialogParts.button("Cut", "Copy the chosen texture and remove it", this::cut);
    private final JButton copy = DialogParts.button("Copy", "Put the chosen texture on the clipboard", this::copy);
    private final JButton paste = DialogParts.button("Paste", "Make a texture of the picture on the clipboard", this::paste);
    private final JButton pasteTiles =
            DialogParts.button("Cut Up...", "Cut the picture on the clipboard into textures", this::pasteTiles);
    private final JButton animate =
            DialogParts.button("Animate...", "Ctrl+click other textures to make the chosen one change into them", this::animate);
    private final JButton purge = DialogParts.button("Purge", "Remove the textures that nothing uses", this::purge);
    private final JButton apply;
    private final JToggleButton showFolder = new JToggleButton("ART >>");
    private final ArtFolderPane folder;
    private TrackDocument listed;
    private byte[] listedPalette;
    private boolean refreshing;

    /** @param paint textures the chosen cells with the chosen texture */
    public TexturesWindow(Frame owner, EditorHost host, Runnable paint) {
        super(owner, "Textures");
        this.host = host;
        apply = DialogParts.button("Apply", "Texture the chosen cells", paint);
        folder = new ArtFolderPane(host, this::load);
        folder.setVisible(false);
        showFolder.setToolTipText("Show the textures in the ART folder");
        showFolder.addActionListener(event -> {
            folder.setVisible(showFolder.isSelected());
            if (showFolder.isSelected()) {
                folder.readFolder();
            }
            pack();
        });
        grid.onPress(this::pressed);
        grid.setMark(this::frameNumbers);
        type.setMaximumRowCount(TYPES.length);
        type.addActionListener(event -> changeType());
        depth.addChangeListener(event -> changeDepth());
        name.setPreferredSize(new Dimension(180, name.getPreferredSize().height));

        JPanel tools = new JPanel(new java.awt.GridLayout(2, 1, 0, 4));
        tools.add(DialogParts.line(loadFile, cut, copy, paste));
        tools.add(DialogParts.line(pasteTiles, animate, purge, showFolder));
        JPanel bottom = new JPanel(new BorderLayout(0, 4));
        JPanel first = new JPanel(new BorderLayout());
        first.add(name, BorderLayout.CENTER);
        first.add(apply, BorderLayout.EAST);
        bottom.add(first, BorderLayout.NORTH);
        bottom.add(DialogParts.line(new JLabel("Type"), type, new JLabel("Grip depth"), depth), BorderLayout.SOUTH);
        JPanel left = new JPanel(new BorderLayout(4, 6));
        left.add(tools, BorderLayout.NORTH);
        left.add(new JScrollPane(grid, ScrollPaneConstants.VERTICAL_SCROLLBAR_ALWAYS,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER), BorderLayout.CENTER);
        left.add(bottom, BorderLayout.SOUTH);
        JPanel content = new JPanel(new BorderLayout(10, 0));
        content.add(left, BorderLayout.CENTER);
        content.add(folder, BorderLayout.EAST);
        setContent(content);
        getRootPane().setDefaultButton(apply);
    }

    @Override
    public void refresh() {
        refreshing = true;
        TrackDocument document = host.document();
        List<TileGrid.Tile> tiles = new ArrayList<>();
        if (document != null) {
            for (TrackTexture texture : document.getTextures()) {
                tiles.add(new TileGrid.Tile(
                        TrackDocument.modelBasenameKey(texture.getName()), pictures.of(document, texture)));
            }
        }
        grid.show(tiles, host.chosenTexture());
        TrackTexture chosen = chosen();
        name.setText(chosen == null ? " "
                : TrackDocument.modelBasenameKey(chosen.getName()) + "   " + chosen.getWidth());
        type.setSelectedIndex(chosen == null || chosen.getType() < 0 || chosen.getType() >= TYPES.length ? -1 : chosen.getType());
        depth.setValue(chosen == null ? 1 : Math.max(0, Math.min(MAX_DEPTH, chosen.getDepth())));
        boolean editable = host.isEditable();
        enable(editable, loadFile, paste, pasteTiles, purge);
        enable(editable && chosen != null, cut, apply, type, depth);
        enable(chosen != null, copy);
        enable(editable && chosen != null && animations.of(document, chosen) != null, animate);
        if (folder.isVisible() && document != null
                && (listed != document || listedPalette != document.getPalette().getActData())) {
            folder.showPage();
        }
        listed = document;
        listedPalette = document == null ? null : document.getPalette().getActData();
        refreshing = false;
    }

    private TrackTexture chosen() {
        int index = host.chosenTexture();
        return index < 0 ? null : host.document().getTextures().get(index);
    }

    private void choose(int index) {
        host.chooseTexture(index);
        refresh();
    }

    private void pressed(int index, MouseEvent event) {
        if (index < 0) {
            return;
        }
        if (SwingUtilities.isRightMouseButton(event) || event.isPopupTrigger()) {
            choose(index);
            JPopupMenu menu = new JPopupMenu();
            for (JButton button : new JButton[] {cut, copy, animate}) {
                JMenuItem item = menu.add(button.getText());
                item.setEnabled(button.isEnabled());
                item.addActionListener(e -> button.doClick());
            }
            menu.show(grid, event.getX(), event.getY());
        } else if ((event.isControlDown() || event.isMetaDown())
                && host.chosenTexture() >= 0 && host.chosenTexture() != index) {
            addFrame(index);
        } else {
            choose(index);
            if (event.getClickCount() == 2 && apply.isEnabled()) {
                apply.doClick();
            }
        }
    }

    /** The places a texture has in the animation of the chosen one, as Traxx writes them on the tiles. */
    private String frameNumbers(int index) {
        TrackTexture chosen = chosen();
        AnimatedTexture animation = chosen == null ? null : animations.of(host.document(), chosen);
        if (animation == null || index == host.chosenTexture()) {
            return null;
        }
        String title = host.document().getTextures().get(index).getName();
        List<String> places = new ArrayList<>();
        for (int i = 1; i < animation.getFrameTextureNames().size(); i++) {
            if (TextureEditService.sameTexture(animation.getFrameTextureNames().get(i), title)) {
                places.add(Integer.toString(i));
            }
        }
        return places.isEmpty() ? null : String.join(",", places);
    }

    private void addFrame(int index) {
        TrackTexture first = chosen();
        String[] problem = new String[1];
        host.edit("Animate Texture", () -> {
            problem[0] = animations.addFrame(host.document(), first, host.document().getTextures().get(index));
            return problem[0] == null;
        });
        if (problem[0] != null) {
            DialogParts.complain(this, getTitle(), problem[0]);
        }
        host.redraw();
    }

    private void animate() {
        AnimatedTexture animation = animations.of(host.document(), chosen());
        TextureAnimationDialog dialog = new TextureAnimationDialog(this, host.document(), animation);
        List<String> frames = dialog.choose();
        if (frames == null) {
            return;
        }
        List<String> names = animation.getFrameTextureNames().stream()
                .filter(frame -> frames.contains(TrackDocument.modelBasenameKey(frame))).toList();
        host.edit("Animate Texture", () -> {
            if (frames.size() < 2) {
                host.document().getAnimatedTextures().remove(animation);
            } else {
                animation.setPeriod(dialog.period());
                List<String> kept = frames.stream().map(frame -> names.stream()
                        .filter(full -> TextureEditService.sameTexture(full, frame)).findFirst().orElse(frame)).toList();
                animation.getFrameTextureNames().clear();
                animation.getFrameTextureNames().addAll(kept);
            }
            return true;
        });
        host.redraw();
    }

    private void changeType() {
        TrackTexture chosen = chosen();
        if (!refreshing && chosen != null && type.getSelectedIndex() >= 0) {
            host.edit("Texture Type", () -> {
                chosen.setType(type.getSelectedIndex());
                return true;
            });
        }
    }

    private void changeDepth() {
        TrackTexture chosen = chosen();
        if (!refreshing && chosen != null) {
            host.edit("Texture Grip Depth", () -> {
                chosen.setDepth((Integer) depth.getValue());
                return true;
            });
        }
    }

    private void chooseFiles() {
        JFileChooser chooser = DialogParts.chooser(host.artFolder(), "Load Textures", "RAW files (*.raw)", "raw");
        chooser.setMultiSelectionEnabled(true);
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            load(Arrays.stream(chooser.getSelectedFiles()).map(File::toPath).toList());
        }
    }

    /** Adds textures to the track as one edit and chooses the first of them. */
    private void load(List<Path> files) {
        if (!host.isEditable()) {
            host.status("This track is view-only.");
            return;
        }
        TrackDocument document = host.document();
        List<TrackTexture> loaded = new ArrayList<>();
        List<String> problems = new ArrayList<>();
        for (Path file : files) {
            String title = file.getFileName().toString().toUpperCase(Locale.ROOT);
            if (document.getTextures().stream().anyMatch(texture -> TextureEditService.sameTexture(texture.getName(), title))) {
                // A page is loaded to fill in what is missing.
                if (files.size() == 1) {
                    problems.add("Texture \"" + title + "\" already loaded.");
                }
                continue;
            }
            if (document.getTextures().size() + loaded.size() >= TextureEditService.MAX_TEXTURES) {
                problems.add("The track is full: it holds " + TextureEditService.MAX_TEXTURES + " textures.");
                break;
            }
            try {
                TrackTexture texture = TextureFiles.read(document, file);
                if (texture.isBad()) {
                    problems.add("\"" + title + "\" is not a texture of 64 x 64 or 256 x 256 pixels.");
                } else {
                    loaded.add(texture);
                }
            } catch (IOException e) {
                problems.add("Error loading \"" + title + "\"!");
            }
        }
        if (!loaded.isEmpty()) {
            int first = document.getTextures().size();
            host.edit(loaded.size() == 1 ? "Load Texture" : "Load Textures", () -> document.getTextures().addAll(loaded));
            host.texturesChanged();
            choose(first);
        }
        if (!problems.isEmpty()) {
            DialogParts.complain(this, getTitle(), String.join("\n", problems.subList(0, Math.min(12, problems.size()))));
        }
    }

    private void copy() {
        PictureClipboard.put(TexturePictures.original(host.document(), chosen()));
    }

    private void cut() {
        copy();
        int index = host.chosenTexture();
        host.edit("Cut Texture", () -> {
            textures.delete(host.document(), index);
            return true;
        });
        host.texturesChanged();
        int left = host.document().getTextures().size();
        if (left > 0) {
            choose(Math.min(index, left - 1));
        } else {
            refresh();
        }
    }

    private void purge() {
        int unused = textures.unusedTextures(host.document()).size();
        if (unused == 0) {
            DialogParts.complain(this, "Purge Textures", "There are no unused textures.");
        } else if (JOptionPane.showConfirmDialog(this,
                "There are " + unused + " unused textures.\nGo ahead and remove them?", "Purge Textures",
                JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) {
            host.edit("Purge Textures", () -> {
                textures.deleteUnused(host.document());
                return true;
            });
            host.texturesChanged();
        }
    }

    /** The picture on the clipboard in 256 colours, or null after saying why there is none. */
    private BufferedImage clipboard() {
        String problem = null;
        BufferedImage picture = PictureClipboard.get();
        if (host.artFolder() == null || !java.nio.file.Files.isDirectory(host.artFolder())) {
            problem = "New textures are kept in the ART folder. Set it in Preferences first.";
        } else if (picture == null) {
            problem = "There is no picture on the clipboard.";
        }
        if (problem != null) {
            DialogParts.complain(this, getTitle(), problem);
            return null;
        }
        return picture;
    }

    private void paste() {
        BufferedImage picture = clipboard();
        if (picture == null) {
            return;
        }
        int side = picture.getWidth();
        if (side != picture.getHeight() || side != 64 && side != 256) {
            DialogParts.complain(this, getTitle(), "Bitmap must be 64x64 or 256x256.");
            return;
        }
        String title = TextureNames.ask(this, "Paste Texture", "", host.artFolder());
        if (title != null) {
            BufferedImage indexed = IndexedBitmap.indexed(picture);
            create(List.of(title), List.of(TexturePictures.pixels(indexed)), TexturePictures.palette(indexed));
        }
    }

    private void pasteTiles() {
        BufferedImage picture = clipboard();
        if (picture == null) {
            return;
        }
        if (picture.getWidth() < 64 || picture.getHeight() < 64) {
            DialogParts.complain(this, getTitle(), "Bitmap must be at least 64x64.");
            return;
        }
        TileCutDialog dialog = new TileCutDialog(
                this, picture, host.document().getTrackOrigin() == TrackOrigin.MTM2, host.artFolder());
        TileCut tiles = dialog.choose();
        if (tiles == null) {
            return;
        }
        BufferedImage indexed = IndexedBitmap.indexed(picture);
        byte[] pixels = TexturePictures.pixels(indexed);
        List<String> titles = new ArrayList<>();
        List<byte[]> pieces = new ArrayList<>();
        for (int row = 0; row < tiles.rows(); row++) {
            for (int column = 0; column < tiles.columns(); column++) {
                titles.add(TileCut.name(dialog.baseName().toLowerCase(Locale.ROOT), column, row));
                pieces.add(tiles.cut(pixels, picture.getWidth(), column, row));
            }
        }
        create(titles, pieces, TexturePictures.palette(indexed));
    }

    /** Writes textures to the ART folder and loads them. */
    private void create(List<String> titles, List<byte[]> pixels, byte[] palette) {
        List<Path> files = new ArrayList<>();
        String problem = null;
        try {
            for (int i = 0; i < titles.size(); i++) {
                files.add(TextureFiles.create(host.artFolder(), titles.get(i), pixels.get(i), palette));
            }
        } catch (IOException e) {
            problem = "Error creating \"" + titles.get(files.size()) + "\":\n" + e.getMessage();
        }
        load(files);
        if (folder.isVisible()) {
            folder.readFolder();
        }
        if (problem != null) {
            DialogParts.complain(this, getTitle(), problem);
        }
    }
}
