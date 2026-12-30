package com.mtm2.jtraxx.ui.dialog;

import com.mtm2.jtraxx.domain.track.ArenaParameters;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackDocument.TrackType;
import com.mtm2.jtraxx.domain.track.TrackModel;
import com.mtm2.jtraxx.domain.track.TrackTexture;
import com.mtm2.jtraxx.editor.PaletteService;
import com.mtm2.jtraxx.io.stock.StockAssets;
import com.mtm2.jtraxx.io.tex.FolderAssets;
import com.mtm2.jtraxx.prefs.ApplicationPreferences;
import com.mtm2.jtraxx.ui.TrackRaceTypeUi;
import com.mtm2.jtraxx.ui.panel.IndexedBitmap;
import com.mtm2.jtraxx.ui.panel.PictureClipboard;
import com.mtm2.jtraxx.ui.panel.UiImageSupport;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Frame;
import java.awt.GridLayout;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JSpinner;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;

/** The parts of a track that are not on the map: its names, pictures, backdrop, sounds, palette and kind of race. */
public final class TrackComponentsDialog extends JDialog {
    private static final List<String[]> STOCK_MUSIC = List.of(
            new String[] {"AZTEC", "Excavation"},
            new String[] {"BREAK", "B'neck, C98, Torture, Arena, H'cube"},
            new String[] {"FARM", "Farm Road"},
            new String[] {"GRAVEX", "Graveyard"},
            new String[] {"ROCKX", "Heights, Outback, Pyramid"},
            new String[] {"SCRAP", "Scrapyard"},
            new String[] {"SPLASH", "Pre-race"},
            new String[] {"SURF", "Tumbleweed, Sidewinder"},
            new String[] {"VOODOO", "Voodoo Island"});
    private static final String MUSIC_FOLDER = "MUSIC\\";

    private final TrackDocument document;
    private final ApplicationPreferences folders;
    private final boolean editable;
    private final boolean mtm2;

    private final JTextField trackName;
    private final JTextField comment;
    private final PictureField icon;
    private final PictureField browsePicture;
    private final JTextField backdropName = new JTextField(12);
    private final JButton arenaButton = DialogParts.button("Arena...", "Where the arena stands", this::showArena);
    private final JComboBox<String> soundTheme = new JComboBox<>(StockAssets.SOUND_THEMES.toArray(String[]::new));
    private final JComboBox<String> palette = new JComboBox<>(StockAssets.PALETTE_NAMES.toArray(String[]::new));
    private final JSpinner waterLevel;
    private final JLabel musicLabel = new JLabel();
    private final Map<TrackType, JRadioButton> types = new EnumMap<>(TrackType.class);

    private final int paletteBefore;
    private final ArenaParameters arena = new ArenaParameters();
    private byte[] music;
    private TrackModel backdrop;
    /** A backdrop that is loaded brings its textures, which Cancel takes away again. */
    private final List<TrackTexture> modelTexturesBefore;
    private boolean accepted;

    public TrackComponentsDialog(
            Frame owner, TrackDocument document, ApplicationPreferences folders, boolean editable) {
        super(owner, "Track Components", true);
        this.document = document;
        this.folders = folders;
        this.editable = editable;
        mtm2 = document.isMtm2();
        trackName = new JTextField(document.getTrackName(), 30);
        comment = new JTextField(document.getComment(), 30);
        icon = mtm2
                ? new PictureField("Icon Bitmap", 32, 24, 2, document.getLargeBitmap(), true)
                : new PictureField("Zoom Bitmap", 640, 480, 0.4, document.getLargeBitmap(), false);
        browsePicture = new PictureField("Browse Bitmap", 257, 210, 1, document.getSmallBitmap(), false);
        waterLevel = new JSpinner(new SpinnerNumberModel(clamp(document.getWaterLevel(), 0, 255), 0, 255, 1));
        soundTheme.setSelectedIndex(clamp(document.getAmbientSound(), 0, StockAssets.SOUND_THEMES.size() - 1));
        paletteBefore = StockAssets.paletteNumber(document.getPalette().getActData());
        if (paletteBefore == StockAssets.CUSTOM_PALETTE) {
            palette.addItem("Custom");
        }
        palette.setSelectedIndex(paletteBefore);
        music = document.getMusicData();
        backdrop = document.getBackdrop();
        modelTexturesBefore = List.copyOf(document.getModelTextures());
        copy(document.getArena(), arena);
        backdropName.setEditable(false);
        showBackdrop();
        showMusic();
        DialogParts.finish(this, content(), this::accept, editable);
    }

    /** @return whether the track was changed */
    public boolean showDialog() {
        setVisible(true);
        if (!accepted) {
            document.getModelTextures().retainAll(modelTexturesBefore);
        }
        return accepted;
    }

    private Component content() {
        DialogParts.Form names = new DialogParts.Form(null).row("Track Name", trackName).row("Comment", comment);
        JPanel pictures = new JPanel(new BorderLayout(10, 0));
        pictures.add(icon, BorderLayout.WEST);
        pictures.add(browsePicture, BorderLayout.CENTER);

        JButton loadBackdrop = DialogParts.button("Load...", "Load a backdrop or arena model", this::loadBackdrop);
        JButton noBackdrop = DialogParts.button("None", "A track without a backdrop", () -> {
            backdrop = null;
            arena.setArena(false);
            showBackdrop();
        });
        JButton stockMusic = DialogParts.button("Stock...", "Choose music of the game", this::chooseStockMusic);
        JButton loadMusic = DialogParts.button("Load...", mtm2 ? "Load a WAV file" : "Load a MOD file", this::loadMusic);
        JButton saveMusic = DialogParts.button("Save As...", "Save the music to a file", this::saveMusic);
        JButton noMusic = DialogParts.button("None", "A track without music", () -> {
            music = null;
            showMusic();
        });
        DialogParts.Form form = new DialogParts.Form(null)
                .row("Backdrop", DialogParts.line(backdropName, loadBackdrop, noBackdrop, arenaButton))
                .row("Sound Theme", soundTheme)
                .row("Color Palette", palette)
                .row("Water Level", DialogParts.line(waterLevel))
                .row("Music", DialogParts.line(stockMusic, loadMusic, saveMusic, noMusic, musicLabel));

        JPanel bottom = new JPanel(new BorderLayout(6, 0));
        bottom.add(form, BorderLayout.CENTER);
        bottom.add(typePanel(), BorderLayout.EAST);
        JPanel content = new JPanel(new BorderLayout(6, 6));
        content.add(names, BorderLayout.NORTH);
        content.add(pictures, BorderLayout.CENTER);
        content.add(bottom, BorderLayout.SOUTH);

        for (JComponent field : List.of(trackName, comment, loadBackdrop, noBackdrop, loadMusic, noMusic)) {
            field.setEnabled(editable);
        }
        for (JComponent field : List.of(soundTheme, palette, waterLevel, stockMusic)) {
            field.setEnabled(editable && mtm2);
        }
        return content;
    }

    private JComponent typePanel() {
        JPanel panel = new JPanel(new GridLayout(0, 1));
        panel.setBorder(BorderFactory.createTitledBorder("Type"));
        if (!isMonsterTruckTrack()) {
            panel.add(new JLabel(TrackRaceTypeUi.displayName(document)));
            return panel;
        }
        ButtonGroup group = new ButtonGroup();
        for (TrackType type : List.of(TrackType.CIRCUIT, TrackType.RALLY, TrackType.RUMBLE, TrackType.DRAG)) {
            JRadioButton button = new JRadioButton(TrackRaceTypeUi.label(type), document.getTrackType() == type);
            button.setEnabled(editable && (mtm2 || type != TrackType.RUMBLE));
            group.add(button);
            types.put(type, button);
            panel.add(button);
        }
        return panel;
    }

    private boolean isMonsterTruckTrack() {
        return switch (document.getTrackOrigin()) {
            case CPR, TERMINAL_VELOCITY, HELLBENDER -> false;
            default -> true;
        };
    }

    private void accept() {
        accepted = true;
        document.setTrackName(trackName.getText());
        document.setComment(comment.getText());
        types.forEach((type, button) -> {
            if (button.isSelected()) {
                document.setTrackType(type);
            }
        });
        if (mtm2) {
            document.setWaterLevel((Integer) waterLevel.getValue());
            document.setAmbientSound(soundTheme.getSelectedIndex());
        }
        document.setLargeBitmap(icon.file);
        document.setSmallBitmap(browsePicture.file);
        document.setMusicData(music);
        copy(arena, document.getArena());
        if (backdrop != document.getBackdrop()) {
            document.setBackdrop(backdrop);
        }
        int chosen = palette.getSelectedIndex();
        if (chosen != paletteBefore && chosen < StockAssets.CUSTOM_PALETTE) {
            PaletteService.selectStock(document, chosen);
        }
        dispose();
    }

    // Backdrop

    private void loadBackdrop() {
        Path folder = folders.modelsFolder();
        JFileChooser chooser = DialogParts.chooser(folder, "Load backdrop BIN file", "BIN files (*.bin)", "bin");
        JCheckBox isArena = new JCheckBox("Arena");
        isArena.setToolTipText("The model stands on the map instead of around it");
        chooser.setAccessory(isArena);
        String[] usual = usualBackdrops(folder);
        if (usual.length > 0) {
            JComboBox<String> list = new JComboBox<>(usual);
            list.setToolTipText("Files whose names look like a backdrop or an arena");
            list.addActionListener(
                    event -> chooser.setSelectedFile(folder.resolve(list.getSelectedItem().toString()).toFile()));
            chooser.setAccessory(new DialogParts.Form(null).row(isArena).row(list));
        }
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        List<String> missing = new ArrayList<>();
        TrackModel model = FolderAssets.readModel(
                document, chooser.getSelectedFile().toPath(), folders.artFolder(), missing);
        if (model.getVertices().isEmpty()) {
            DialogParts.complain(this, "Bad Backdrop", "Error loading backdrop model.");
            return;
        }
        if (!missing.isEmpty()) {
            DialogParts.complain(this, "Backdrop", "These files are missing or cannot be read:\n\n"
                    + String.join("\n", missing));
        }
        model.setBackdrop(true);
        backdrop = model;
        arena.setArena(isArena.isSelected());
        showBackdrop();
    }

    /** What Traxx lists first: {@code *drop*; *drp*; *fixd*; arena*}. */
    private static String[] usualBackdrops(Path folder) {
        if (folder == null || !Files.isDirectory(folder)) {
            return new String[0];
        }
        try (Stream<Path> files = Files.list(folder)) {
            return files.map(file -> file.getFileName().toString())
                    .filter(name -> name.toLowerCase().matches("(.*(drop|drp|fixd).*|arena.*)\\.bin"))
                    .sorted(String.CASE_INSENSITIVE_ORDER).toArray(String[]::new);
        } catch (IOException e) {
            return new String[0];
        }
    }

    private void showBackdrop() {
        backdropName.setText(backdrop == null ? "" : TrackDocument.modelBasenameKey(backdrop.getName()));
        arenaButton.setEnabled(backdrop != null && arena.isArena());
    }

    private void showArena() {
        ArenaPropertiesDialog dialog = new ArenaPropertiesDialog(this, arena, editable);
        if (dialog.showDialog()) {
            dialog.applyTo(arena);
        }
    }

    private static void copy(ArenaParameters from, ArenaParameters to) {
        to.setArena(from.isArena());
        to.setX(from.getX());
        to.setY(from.getY());
        to.setSx(from.getSx());
        to.setSy(from.getSy());
        to.setAnchorX(from.getAnchorX());
        to.setAnchorY(from.getAnchorY());
    }

    // Music

    private void showMusic() {
        if (music == null || music.length == 0) {
            musicLabel.setText("none");
        } else {
            String name = stockMusicName();
            musicLabel.setText(name != null ? name : (mtm2 ? "WAV, " : "MOD, ") + music.length / 1024 + " KB");
        }
    }

    /** The name of the game's music; null for the track's own. */
    private String stockMusicName() {
        if (music == null) {
            return null;
        }
        String text = new String(music, 0, Math.min(32, music.length), StandardCharsets.ISO_8859_1);
        if (!text.startsWith("MUSIC") || text.length() <= MUSIC_FOLDER.length()) {
            return null;
        }
        return text.substring(MUSIC_FOLDER.length()).split("[.\0]")[0];
    }

    private void chooseStockMusic() {
        String name = stockMusicName();
        String chosen = new StockListDialog(this, "Stock Music", STOCK_MUSIC, name != null ? name : "BREAK").choose();
        if (chosen != null) {
            music = Arrays.copyOf((MUSIC_FOLDER + chosen + ".WAV").getBytes(StandardCharsets.US_ASCII), 20);
            showMusic();
        }
    }

    private void loadMusic() {
        Path path = mtm2
                ? DialogParts.open(this, folders.soundFolder(), "Load music WAV file", "Music WAV files (*.wav)", "wav")
                : DialogParts.open(this, folders.soundFolder(), "Load music MOD file", "Music MOD files (*.mod)", "mod");
        if (path != null) {
            try {
                music = Files.readAllBytes(path);
                showMusic();
            } catch (IOException e) {
                DialogParts.complain(this, "Music", "Cannot read " + path + ":\n" + e.getMessage());
            }
        }
    }

    private void saveMusic() {
        if (music == null || stockMusicName() != null) {
            DialogParts.complain(this, "Music", "The track has no music of its own to save.");
            return;
        }
        String extension = music[0] == 'R' && music[1] == 'I' ? "wav" : "mod";
        write(DialogParts.save(
                this, folders.soundFolder(), "Save music file", "Music (*." + extension + ")", extension), music);
    }

    private void write(Path path, byte[] data) {
        if (path != null) {
            try {
                Files.write(path, data);
            } catch (IOException e) {
                DialogParts.complain(this, getTitle(), "Cannot write " + path + ":\n" + e.getMessage());
            }
        }
    }

    private static int clamp(int value, int least, int most) {
        return Math.max(least, Math.min(most, value));
    }

    /** A picture of the game's menus with buttons to change it. */
    private final class PictureField extends JPanel {
        private final int width;
        private final int height;
        private final double scale;
        private final JLabel view = new JLabel();
        private byte[] file;

        PictureField(String title, int width, int height, double scale, byte[] file, boolean hasStock) {
            super(new BorderLayout(4, 4));
            this.width = width;
            this.height = height;
            this.scale = scale;
            this.file = file;
            view.setHorizontalAlignment(JLabel.CENTER);
            add(view, BorderLayout.CENTER);
            List<JButton> buttons = new ArrayList<>(List.of(
                    DialogParts.button("Load...", "Load a picture", this::load),
                    DialogParts.button("Paste", "Take the picture on the clipboard", this::paste)));
            if (hasStock) {
                buttons.add(DialogParts.button("Stock...", "Choose an icon of the game", this::chooseStock));
            }
            buttons.forEach(button -> button.setEnabled(editable));
            buttons.add(DialogParts.button("Copy", "Put the picture on the clipboard", this::copy));
            buttons.add(DialogParts.button("Save As...", "Save the picture to a file", this::save));
            JPanel grid = new JPanel(new GridLayout(0, hasStock ? 1 : 4, 2, 2));
            buttons.forEach(grid::add);
            add(grid, BorderLayout.SOUTH);
            show(file);
            DialogParts.titled(this, title + " (" + width + "x" + height + ")");
        }

        private BufferedImage picture() {
            BufferedImage stock = StockIconPickerDialog.picture(file);
            return stock != null ? stock : UiImageSupport.decodeImage(file);
        }

        private void show(byte[] newFile) {
            file = newFile;
            BufferedImage picture = picture();
            view.setText(picture == null ? "none" : null);
            view.setIcon(picture == null ? null : new ImageIcon(picture.getScaledInstance(
                    (int) (width * scale), (int) (height * scale), scale < 1 ? Image.SCALE_SMOOTH : Image.SCALE_FAST)));
        }

        /** Keeps a bitmap the game can show as it is, whatever its size, as Traxx does; makes one of the rest. */
        private void take(BufferedImage picture) {
            show(IndexedBitmap.from(picture, width, height));
        }

        private void load() {
            Path path = DialogParts.open(
                    this, null, "Load bitmap file", "Pictures (*.bmp, *.png, *.jpg, *.gif)", "bmp", "png", "jpg", "jpeg", "gif");
            if (path == null) {
                return;
            }
            try {
                byte[] data = Files.readAllBytes(path);
                BufferedImage picture = UiImageSupport.decodeImage(data);
                if (picture == null) {
                    DialogParts.complain(this, "Load bitmap file", path.getFileName() + " is not a picture that can be read.");
                } else if (IndexedBitmap.isUsable(data)) {
                    show(data);
                } else {
                    take(picture);
                }
            } catch (IOException e) {
                DialogParts.complain(this, "Load bitmap file", "Cannot read " + path + ":\n" + e.getMessage());
            }
        }

        private void paste() {
            BufferedImage picture = PictureClipboard.get();
            if (picture == null) {
                DialogParts.complain(this, "Paste", "There is no picture on the clipboard.");
            } else {
                take(picture);
            }
        }

        private void copy() {
            BufferedImage picture = picture();
            if (picture != null) {
                PictureClipboard.put(picture);
            }
        }

        private void save() {
            if (file == null || StockIconPickerDialog.picture(file) != null) {
                DialogParts.complain(this, "Save bitmap file", "The track has no picture of its own to save.");
            } else {
                write(DialogParts.save(this, null, "Save bitmap file", "Bitmap files (*.bmp)", "bmp"), file);
            }
        }

        private void chooseStock() {
            byte[] chosen = new StockIconPickerDialog(TrackComponentsDialog.this).choose();
            if (chosen != null) {
                show(chosen);
            }
        }
    }
}
