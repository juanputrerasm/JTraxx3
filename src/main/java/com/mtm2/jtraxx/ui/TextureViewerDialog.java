package com.mtm2.jtraxx.ui;

import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackDocument.TrackTexture;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSlider;
import javax.swing.JSpinner;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;

final class TextureViewerDialog extends JDialog {
    private static final int TILE_SIZE = 64;
    private static final int TRACK_COLUMNS = 4;
    private static final int TRACK_ROWS = 4;
    private static final int BROWSER_COLUMNS = 4;
    private static final int BROWSER_ROWS = 6;

    private final TrackDocument document;
    private final Path artFolder;
    private final JPanel trackGrid = new JPanel(new GridLayout(TRACK_ROWS, TRACK_COLUMNS, 2, 2));
    private final JPanel browserGrid = new JPanel(new GridLayout(BROWSER_ROWS, BROWSER_COLUMNS, 2, 2));
    private final JSlider trackPageSlider = new JSlider(JSlider.VERTICAL, 0, 0, 0);
    private final JTextField searchField = new JTextField("*");
    private final JTextField selectedNameField = new JTextField();
    private final JSpinner typeSpinner = new JSpinner(new SpinnerNumberModel(0, 0, 9999, 1));
    private final JSpinner depthSpinner = new JSpinner(new SpinnerNumberModel(1, 0, 9999, 1));
    private final List<Path> browserTextures = new ArrayList<>();
    private int trackPage;
    private int browserPage;
    private int selectedTrackIndex = -1;
    private String selectedBrowserName;
    private String appliedTextureName;
    private boolean changed;

    TextureViewerDialog(java.awt.Frame owner, TrackDocument document, Path artFolder, String initialTextureName) {
        super(owner, "Textures", true);
        this.document = document;
        this.artFolder = artFolder;
        this.appliedTextureName = initialTextureName;
        buildUi();
        refreshBrowser();
        selectInitialTrackTexture(initialTextureName);
        rebuildTrackGrid();
        rebuildBrowserGrid();
        pack();
        setResizable(false);
        setLocationRelativeTo(owner);
    }

    boolean showDialog() {
        setVisible(true);
        return changed;
    }

    String appliedTextureName() {
        return appliedTextureName;
    }

    private void buildUi() {
        JPanel content = new JPanel(new BorderLayout(8, 8));
        content.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        JPanel left = new JPanel(new BorderLayout(4, 4));
        left.add(toolbar(), BorderLayout.NORTH);
        trackGrid.setPreferredSize(new Dimension(TRACK_COLUMNS * (TILE_SIZE + 2), TRACK_ROWS * (TILE_SIZE + 2)));
        JPanel trackPanel = new JPanel(new BorderLayout(4, 0));
        trackPanel.add(trackGrid, BorderLayout.CENTER);
        trackPageSlider.setSnapToTicks(true);
        trackPageSlider.setPaintTicks(true);
        trackPageSlider.setPreferredSize(new Dimension(18, TRACK_ROWS * (TILE_SIZE + 2)));
        trackPageSlider.addChangeListener(event -> {
            int value = trackPageSlider.getValue();
            if (value != trackPage) {
                trackPage = value;
                rebuildTrackGrid();
            }
        });
        trackPanel.add(trackPageSlider, BorderLayout.EAST);
        left.add(trackPanel, BorderLayout.CENTER);
        left.add(propertiesPanel(), BorderLayout.SOUTH);
        content.add(left, BorderLayout.CENTER);

        JPanel right = new JPanel(new BorderLayout(4, 4));
        right.add(browserControls(), BorderLayout.NORTH);
        browserGrid.setPreferredSize(new Dimension(BROWSER_COLUMNS * (TILE_SIZE + 6), BROWSER_ROWS * (TILE_SIZE + 18)));
        right.add(new JScrollPane(browserGrid), BorderLayout.CENTER);
        right.add(browserPageButtons(), BorderLayout.SOUTH);
        content.add(right, BorderLayout.EAST);
        setContentPane(content);
    }

    private JPanel toolbar() {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        panel.add(button("Load >>", this::refreshBrowser));
        panel.add(button("Cut", this::cutSelectedTrackTexture));
        panel.add(button("Copy", this::copySelectedTrackTexture));
        panel.add(button("Paste", this::pasteCopiedTrackTexture));
        panel.add(button("Purge", this::purgeMissingTrackTextures));
        return panel;
    }

    private JPanel propertiesPanel() {
        JPanel panel = new JPanel(new BorderLayout(6, 0));
        selectedNameField.setEditable(false);
        panel.add(selectedNameField, BorderLayout.CENTER);
        JPanel form = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        form.add(new JLabel("Type"));
        form.add(typeSpinner);
        form.add(new JLabel("Grip depth"));
        form.add(depthSpinner);
        JButton apply = new JButton("Apply");
        apply.addActionListener(event -> applySelection());
        form.add(apply);
        panel.add(form, BorderLayout.EAST);
        return panel;
    }

    private JPanel browserControls() {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        searchField.setColumns(8);
        JButton refresh = new JButton("Refresh");
        refresh.addActionListener(event -> refreshBrowser());
        JButton addPage = new JButton("Add Page");
        addPage.addActionListener(event -> addBrowserPageToTrack());
        panel.add(searchField);
        panel.add(refresh);
        panel.add(addPage);
        return panel;
    }

    private JPanel browserPageButtons() {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        JButton prev = new JButton("<");
        prev.addActionListener(event -> {
            browserPage = Math.max(0, browserPage - 1);
            rebuildBrowserGrid();
        });
        JButton next = new JButton(">");
        next.addActionListener(event -> {
            int maxPage = Math.max(0, (browserTextures.size() - 1) / (BROWSER_COLUMNS * BROWSER_ROWS));
            browserPage = Math.min(maxPage, browserPage + 1);
            rebuildBrowserGrid();
        });
        panel.add(prev);
        panel.add(next);
        return panel;
    }

    private JButton button(String label, Runnable action) {
        JButton button = new JButton(label);
        button.addActionListener(event -> action.run());
        return button;
    }

    private void rebuildTrackGrid() {
        updateTrackPageSlider();
        trackGrid.removeAll();
        int pageSize = TRACK_COLUMNS * TRACK_ROWS;
        int start = trackPage * pageSize;
        for (int i = 0; i < pageSize; i++) {
            int index = start + i;
            TrackTexture texture = index < document.getTextures().size() ? document.getTextures().get(index) : null;
            JLabel tile = tile(texture != null ? texture.getName() : "", texture);
            tile.setBorder(BorderFactory.createLineBorder(index == selectedTrackIndex ? Color.RED : Color.GRAY, index == selectedTrackIndex ? 2 : 1));
            tile.addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent event) {
                    if (index < document.getTextures().size()) {
                        selectedTrackIndex = index;
                        updateSelectedTrackFields();
                        rebuildTrackGrid();
                    }
                }
            });
            trackGrid.add(tile);
        }
        trackGrid.revalidate();
        trackGrid.repaint();
    }

    private void updateTrackPageSlider() {
        int pageSize = TRACK_COLUMNS * TRACK_ROWS;
        int maxPage = Math.max(0, (document.getTextures().size() - 1) / pageSize);
        trackPage = Math.min(trackPage, maxPage);
        if (trackPageSlider.getMinimum() != 0) {
            trackPageSlider.setMinimum(0);
        }
        if (trackPageSlider.getMaximum() != maxPage) {
            trackPageSlider.setMaximum(maxPage);
        }
        if (trackPageSlider.getMajorTickSpacing() != 1) {
            trackPageSlider.setMajorTickSpacing(1);
        }
        if (trackPageSlider.getValue() != trackPage) {
            trackPageSlider.setValue(trackPage);
        }
        trackPageSlider.setEnabled(maxPage > 0);
    }

    private void rebuildBrowserGrid() {
        browserGrid.removeAll();
        int pageSize = BROWSER_COLUMNS * BROWSER_ROWS;
        int start = browserPage * pageSize;
        for (int i = 0; i < pageSize; i++) {
            int textureIndex = start + i;
            Path texturePath = textureIndex < browserTextures.size() ? browserTextures.get(textureIndex) : null;
            String name = texturePath != null ? texturePath.getFileName().toString().toUpperCase(Locale.ROOT) : "";
            JLabel tile = tile(name, texturePath != null ? textureFromFile(texturePath) : null, texturePath);
            tile.setBorder(BorderFactory.createLineBorder(Objects.equals(name, selectedBrowserName) ? Color.RED : Color.GRAY));
            if (texturePath != null) {
                tile.addMouseListener(new MouseAdapter() {
                    @Override
                    public void mouseClicked(MouseEvent event) {
                        selectedBrowserName = name;
                        if (event.getClickCount() >= 2) {
                            addTextureToTrack(texturePath);
                        } else {
                            selectedNameField.setText(name);
                        }
                        rebuildBrowserGrid();
                    }
                });
            }
            browserGrid.add(tile);
        }
        browserGrid.revalidate();
        browserGrid.repaint();
    }

    private JLabel tile(String name, TrackTexture texture) {
        return tile(name, texture, null);
    }

    private JLabel tile(String name, TrackTexture texture, Path texturePath) {
        JLabel label = new JLabel(name, JLabel.CENTER);
        label.setVerticalTextPosition(JLabel.BOTTOM);
        label.setHorizontalTextPosition(JLabel.CENTER);
        label.setPreferredSize(new Dimension(TILE_SIZE, TILE_SIZE + 14));
        label.setIcon(new ImageIcon(texture != null ? textureImage(texture, TILE_SIZE, texturePath) : emptyImage()));
        return label;
    }

    private void refreshBrowser() {
        browserTextures.clear();
        browserPage = 0;
        if (artFolder != null && Files.isDirectory(artFolder)) {
            String pattern = searchField.getText() == null ? "*" : searchField.getText().trim().toUpperCase(Locale.ROOT);
            if (pattern.isBlank()) {
                pattern = "*";
            }
            try (var stream = Files.list(artFolder)) {
                String finalPattern = pattern.replace("*", "");
                stream
                        .filter(Files::isRegularFile)
                        .filter(path -> path.getFileName().toString().toUpperCase(Locale.ROOT).endsWith(".RAW"))
                        .filter(path -> finalPattern.isBlank()
                                || path.getFileName().toString().toUpperCase(Locale.ROOT).contains(finalPattern))
                        .sorted(Comparator.comparing(path -> path.getFileName().toString(), String.CASE_INSENSITIVE_ORDER))
                        .forEach(browserTextures::add);
            } catch (IOException ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(), "Textures", JOptionPane.ERROR_MESSAGE);
            }
        }
        rebuildBrowserGrid();
    }

    private void addBrowserPageToTrack() {
        int pageSize = BROWSER_COLUMNS * BROWSER_ROWS;
        int start = browserPage * pageSize;
        for (int i = 0; i < pageSize && start + i < browserTextures.size(); i++) {
            addTextureToTrack(browserTextures.get(start + i));
        }
        if (selectedTrackIndex >= 0) {
            trackPage = selectedTrackIndex / (TRACK_COLUMNS * TRACK_ROWS);
        }
        rebuildTrackGrid();
    }

    private void addTextureToTrack(Path texturePath) {
        String name = texturePath.getFileName().toString().toUpperCase(Locale.ROOT);
        for (int i = 0; i < document.getTextures().size(); i++) {
            if (Objects.equals(normalize(document.getTextures().get(i).getName()), normalize(name))) {
                selectedTrackIndex = i;
                trackPage = selectedTrackIndex / (TRACK_COLUMNS * TRACK_ROWS);
                updateSelectedTrackFields();
                return;
            }
        }
        TrackTexture texture = textureFromFile(texturePath);
        texture.setName(name);
        texture.setType(((Number) typeSpinner.getValue()).intValue());
        texture.setDepth(((Number) depthSpinner.getValue()).intValue());
        document.getTextures().add(texture);
        selectedTrackIndex = document.getTextures().size() - 1;
        trackPage = selectedTrackIndex / (TRACK_COLUMNS * TRACK_ROWS);
        updateSelectedTrackFields();
        changed = true;
    }

    private void applySelection() {
        if (selectedTrackIndex >= 0 && selectedTrackIndex < document.getTextures().size()) {
            TrackTexture texture = document.getTextures().get(selectedTrackIndex);
            texture.setType(((Number) typeSpinner.getValue()).intValue());
            texture.setDepth(((Number) depthSpinner.getValue()).intValue());
            appliedTextureName = texture.getName();
            changed = true;
            dispose();
        } else if (selectedBrowserName != null) {
            for (Path path : browserTextures) {
                if (Objects.equals(path.getFileName().toString().toUpperCase(Locale.ROOT), selectedBrowserName)) {
                    addTextureToTrack(path);
                    applySelection();
                    return;
                }
            }
        }
    }

    private void updateSelectedTrackFields() {
        if (selectedTrackIndex < 0 || selectedTrackIndex >= document.getTextures().size()) {
            selectedNameField.setText("");
            return;
        }
        TrackTexture texture = document.getTextures().get(selectedTrackIndex);
        selectedNameField.setText(texture.getName());
        typeSpinner.setValue(texture.getType());
        depthSpinner.setValue(texture.getDepth());
        appliedTextureName = texture.getName();
    }

    private void selectInitialTrackTexture(String initialTextureName) {
        for (int i = 0; i < document.getTextures().size(); i++) {
            if (Objects.equals(normalize(document.getTextures().get(i).getName()), normalize(initialTextureName))) {
                selectedTrackIndex = i;
                trackPage = selectedTrackIndex / (TRACK_COLUMNS * TRACK_ROWS);
                updateSelectedTrackFields();
                return;
            }
        }
        if (!document.getTextures().isEmpty()) {
            selectedTrackIndex = 0;
            trackPage = 0;
            updateSelectedTrackFields();
        }
    }

    private TrackTexture copiedTrackTexture;

    private void cutSelectedTrackTexture() {
        if (selectedTrackIndex < 0 || selectedTrackIndex >= document.getTextures().size()) {
            return;
        }
        copiedTrackTexture = copyOf(document.getTextures().get(selectedTrackIndex));
        document.getTextures().remove(selectedTrackIndex);
        selectedTrackIndex = Math.min(selectedTrackIndex, document.getTextures().size() - 1);
        changed = true;
        updateSelectedTrackFields();
        rebuildTrackGrid();
    }

    private void copySelectedTrackTexture() {
        if (selectedTrackIndex >= 0 && selectedTrackIndex < document.getTextures().size()) {
            copiedTrackTexture = copyOf(document.getTextures().get(selectedTrackIndex));
        }
    }

    private void pasteCopiedTrackTexture() {
        if (copiedTrackTexture == null) {
            return;
        }
        document.getTextures().add(copyOf(copiedTrackTexture));
        selectedTrackIndex = document.getTextures().size() - 1;
        trackPage = selectedTrackIndex / (TRACK_COLUMNS * TRACK_ROWS);
        changed = true;
        updateSelectedTrackFields();
        rebuildTrackGrid();
    }

    private void purgeMissingTrackTextures() {
        document.getTextures().removeIf(texture -> texture.getData() == null || texture.getData().length == 0);
        selectedTrackIndex = Math.min(selectedTrackIndex, document.getTextures().size() - 1);
        changed = true;
        updateSelectedTrackFields();
        rebuildTrackGrid();
    }

    private TrackTexture textureFromFile(Path path) {
        TrackTexture texture = new TrackTexture();
        texture.setName(path.getFileName().toString().toUpperCase(Locale.ROOT));
        try {
            byte[] data = Files.readAllBytes(path);
            texture.setData(data);
            texture.setWidth(data.length == 65536 ? 256 : 64);
            texture.setHeight(data.length == 65536 ? 256 : 64);
        } catch (IOException ignored) {
            texture.setWidth(64);
            texture.setHeight(64);
        }
        return texture;
    }

    private BufferedImage textureImage(TrackTexture texture, int size, Path texturePath) {
        int width = Math.max(1, texture.getWidth());
        int height = Math.max(1, texture.getHeight());
        byte[] data = texture.getData();
        BufferedImage source = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        int[] palette = texturePath == null ? buildPalette() : buildPaletteForTexture(texturePath);
        if (data != null) {
            int limit = Math.min(data.length, width * height);
            for (int i = 0; i < limit; i++) {
                source.setRGB(i % width, i / width, palette[Byte.toUnsignedInt(data[i])]);
            }
        }
        BufferedImage scaled = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        java.awt.Graphics2D g = scaled.createGraphics();
        g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.drawImage(source, 0, 0, size, size, null);
        g.dispose();
        return scaled;
    }

    private BufferedImage emptyImage() {
        BufferedImage image = new BufferedImage(TILE_SIZE, TILE_SIZE, BufferedImage.TYPE_INT_ARGB);
        java.awt.Graphics2D g = image.createGraphics();
        g.setColor(Color.DARK_GRAY);
        g.fillRect(0, 0, TILE_SIZE, TILE_SIZE);
        g.dispose();
        return image;
    }

    private int[] buildPalette() {
        byte[] act = document.getPalette().getActData();
        int[] palette = paletteFromAct(act);
        if (palette != null) {
            return palette;
        }
        palette = new int[256];
        for (int i = 0; i < palette.length; i++) {
            palette[i] = 0xFF000000 | (i << 16) | (i << 8) | i;
        }
        return palette;
    }

    private int[] buildPaletteForTexture(Path texturePath) {
        Path actPath = replaceExtension(texturePath, ".ACT");
        if (Files.isRegularFile(actPath)) {
            try {
                int[] palette = paletteFromAct(Files.readAllBytes(actPath));
                if (palette != null) {
                    return palette;
                }
            } catch (IOException ignored) {
                // Fall back to the track palette when a companion ACT cannot be read.
            }
        }
        return buildPalette();
    }

    private static int[] paletteFromAct(byte[] act) {
        if (act == null || act.length < 256 * 3) {
            return null;
        }
        int[] palette = new int[256];
        for (int i = 0; i < palette.length; i++) {
            int offset = i * 3;
            int r = Byte.toUnsignedInt(act[offset]);
            int g = Byte.toUnsignedInt(act[offset + 1]);
            int b = Byte.toUnsignedInt(act[offset + 2]);
            palette[i] = 0xFF000000 | (r << 16) | (g << 8) | b;
        }
        return palette;
    }

    private static Path replaceExtension(Path path, String extension) {
        String name = path.getFileName().toString();
        int dot = name.lastIndexOf('.');
        String base = dot >= 0 ? name.substring(0, dot) : name;
        Path parent = path.getParent();
        Path sibling = Path.of(base + extension);
        return parent == null ? sibling : parent.resolve(sibling);
    }

    private static TrackTexture copyOf(TrackTexture source) {
        TrackTexture copy = new TrackTexture();
        copy.setName(source.getName());
        copy.setWidth(source.getWidth());
        copy.setHeight(source.getHeight());
        copy.setData(source.getData() != null ? source.getData().clone() : null);
        copy.setType(source.getType());
        copy.setDepth(source.getDepth());
        copy.setBad(source.isBad());
        copy.setModelTexture(false);
        return copy;
    }

    private static String normalize(String value) {
        return value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
    }
}
