package com.mtm2.jtraxx.ui.dialog;

import com.mtm2.jtraxx.domain.track.AnimatedTexture;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackTexture;
import com.mtm2.jtraxx.domain.track.TexturePaletteRemapper;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Rectangle;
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
import javax.swing.DefaultListModel;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;

public final class TextureViewerDialog extends JDialog {
    private static final int TILE_SIZE = 64;
    private static final int TRACK_COLUMNS = 4;
    private static final int TRACK_ROWS = 4;
    private static final int BROWSER_COLUMNS = 4;
    private static final int BROWSER_ROWS = 6;

    private final TrackDocument document;
    private final Path artFolder;
    private final JPanel trackGrid = new JPanel(new GridLayout(0, TRACK_COLUMNS, 2, 2));
    private final JPanel browserGrid = new JPanel(new GridLayout(BROWSER_ROWS, BROWSER_COLUMNS, 2, 2));
    private final JScrollPane trackScrollPane = new JScrollPane();
    private final JTextField searchField = new JTextField("*");
    private final JTextField selectedNameField = new JTextField();
    private final JSpinner typeSpinner = new JSpinner(new SpinnerNumberModel(0, 0, 9999, 1));
    private final JSpinner depthSpinner = new JSpinner(new SpinnerNumberModel(1, 0, 9999, 1));
    private final List<Path> browserTextures = new ArrayList<>();
    private int browserPage;
    private int selectedTrackIndex = -1;
    private String selectedBrowserName;
    private String appliedTextureName;
    private boolean changed;
    private final Runnable invalidateTextureRenderCaches;

    public TextureViewerDialog(
            java.awt.Frame owner,
            TrackDocument document,
            Path artFolder,
            String initialTextureName,
            Runnable invalidateTextureRenderCaches) {
        super(owner, "Textures", true);
        this.document = document;
        this.artFolder = artFolder;
        this.invalidateTextureRenderCaches =
                invalidateTextureRenderCaches != null ? invalidateTextureRenderCaches : () -> { };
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

    public boolean showDialog() {
        setVisible(true);
        return changed;
    }

    public String appliedTextureName() {
        return appliedTextureName;
    }

    private void buildUi() {
        JPanel content = new JPanel(new BorderLayout(8, 8));
        content.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        JPanel left = new JPanel(new BorderLayout(4, 4));
        left.add(toolbar(), BorderLayout.NORTH);
        trackScrollPane.setViewportView(trackGrid);
        trackScrollPane.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        trackScrollPane.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED);
        trackScrollPane.getVerticalScrollBar().setUnitIncrement(TILE_SIZE + 4);
        trackScrollPane.setPreferredSize(new Dimension(TRACK_COLUMNS * (TILE_SIZE + 6), TRACK_ROWS * (TILE_SIZE + 18) + 24));
        JPanel trackPanel = new JPanel(new BorderLayout(4, 0));
        trackPanel.add(trackScrollPane, BorderLayout.CENTER);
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
        panel.add(button("Paste Composite", this::pasteCompositeTextures));
        panel.add(button("Animate", this::editAnimatedTexture));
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
        trackGrid.removeAll();
        List<Integer> terrainTextureIndices = terrainTextureIndices();
        int n = terrainTextureIndices.size();
        int rows = Math.max(1, (n + TRACK_COLUMNS - 1) / TRACK_COLUMNS);
        trackGrid.setLayout(new GridLayout(rows, TRACK_COLUMNS, 2, 2));
        int cells = rows * TRACK_COLUMNS;
        for (int i = 0; i < cells; i++) {
            int index = i < n ? terrainTextureIndices.get(i) : -1;
            TrackTexture texture = index >= 0 ? document.getTextures().get(index) : null;
            JLabel tile = tile(texture != null ? texture.getName() : "", texture);
            tile.setBorder(BorderFactory.createLineBorder(
                    index == selectedTrackIndex ? Color.RED : Color.GRAY, index == selectedTrackIndex ? 2 : 1));
            if (texture != null) {
                tile.addMouseListener(new MouseAdapter() {
                    @Override
                    public void mouseClicked(MouseEvent event) {
                        selectedTrackIndex = index;
                        updateSelectedTrackFields();
                        rebuildTrackGrid();
                    }
                });
            }
            trackGrid.add(tile);
        }
        trackGrid.revalidate();
        trackGrid.repaint();
        SwingUtilities.invokeLater(this::scrollSelectedTrackTileIntoView);
    }

    private List<Integer> terrainTextureIndices() {
        List<Integer> indices = new ArrayList<>();
        for (int i = 0; i < document.getTextures().size(); i++) {
            if (!document.getTextures().get(i).isModelTexture()) {
                indices.add(i);
            }
        }
        return indices;
    }

    private void scrollSelectedTrackTileIntoView() {
        if (selectedTrackIndex < 0) {
            return;
        }
        List<Integer> terrainTextureIndices = terrainTextureIndices();
        int visibleIndex = terrainTextureIndices.indexOf(selectedTrackIndex);
        if (visibleIndex < 0 || visibleIndex >= trackGrid.getComponentCount()) {
            return;
        }
        Component tile = trackGrid.getComponent(visibleIndex);
        Rectangle bounds = tile.getBounds();
        trackGrid.scrollRectToVisible(bounds);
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
                        if (event.getClickCount() >= 2) {
                            addTextureToTrack(texturePath);
                            rebuildBrowserGrid();
                            return;
                        }
                        selectedBrowserName = name;
                        selectedNameField.setText(name);
                        updateBrowserSelectionHighlight();
                    }
                });
            }
            browserGrid.add(tile);
        }
        browserGrid.revalidate();
        browserGrid.repaint();
    }

    /** Updates browser tile borders without rebuilding tiles (so double-click is delivered to the same component). */
    private void updateBrowserSelectionHighlight() {
        for (Component c : browserGrid.getComponents()) {
            if (c instanceof JLabel label) {
                boolean sel = Objects.equals(label.getText(), selectedBrowserName);
                label.setBorder(BorderFactory.createLineBorder(sel ? Color.RED : Color.GRAY));
            }
        }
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
            addTextureToTrack(browserTextures.get(start + i), false);
        }
        rebuildTrackGrid();
    }

    private void addTextureToTrack(Path texturePath) {
        addTextureToTrack(texturePath, true);
    }

    /**
     * @param refreshTrackGrid when false, caller must call {@link #rebuildTrackGrid()} after a batch.
     */
    private void addTextureToTrack(Path texturePath, boolean refreshTrackGrid) {
        String name = texturePath.getFileName().toString().toUpperCase(Locale.ROOT);
        for (int i = 0; i < document.getTextures().size(); i++) {
            if (Objects.equals(normalize(document.getTextures().get(i).getName()), normalize(name))) {
                document.getTextures().get(i).setModelTexture(false);
                selectedTrackIndex = i;
                updateSelectedTrackFields();
                if (refreshTrackGrid) {
                    rebuildTrackGrid();
                }
                return;
            }
        }
        TrackTexture texture = textureFromFile(texturePath);
        texture.setName(name);
        texture.setModelTexture(false);
        texture.setType(((Number) typeSpinner.getValue()).intValue());
        texture.setDepth(((Number) depthSpinner.getValue()).intValue());
        document.getTextures().add(texture);
        TexturePaletteRemapper.remapTexturePixelsToTrackPalette(document, artFolder, texture);
        invalidateTextureRenderCaches.run();
        selectedTrackIndex = document.getTextures().size() - 1;
        updateSelectedTrackFields();
        changed = true;
        if (refreshTrackGrid) {
            rebuildTrackGrid();
        }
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
            TrackTexture texture = document.getTextures().get(i);
            if (!texture.isModelTexture() && Objects.equals(normalize(texture.getName()), normalize(initialTextureName))) {
                selectedTrackIndex = i;
                updateSelectedTrackFields();
                return;
            }
        }
        List<Integer> terrainTextureIndices = terrainTextureIndices();
        if (!terrainTextureIndices.isEmpty()) {
            selectedTrackIndex = terrainTextureIndices.get(0);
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

    private void pasteCompositeTextures() {
        java.awt.datatransfer.Clipboard clipboard = java.awt.Toolkit.getDefaultToolkit().getSystemClipboard();
        java.awt.Image clipImage;
        try {
            clipImage = (java.awt.Image) clipboard.getData(java.awt.datatransfer.DataFlavor.imageFlavor);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "No image on clipboard.", "Paste Composite", JOptionPane.WARNING_MESSAGE);
            return;
        }
        BufferedImage image = toBufferedImage(clipImage);
        if (image.getWidth() < 64 || image.getHeight() < 64) {
            JOptionPane.showMessageDialog(this, "Clipboard image must be at least 64×64 pixels.", "Paste Composite", JOptionPane.WARNING_MESSAGE);
            return;
        }

        JTextField baseNameField = new JTextField(6);
        JSpinner colsSpinner = new JSpinner(new SpinnerNumberModel(2, 1, 16, 1));
        JSpinner rowsSpinner = new JSpinner(new SpinnerNumberModel(1, 1, 16, 1));
        JPanel form = new JPanel(new GridLayout(0, 2, 8, 4));
        form.add(new JLabel("Base name (1–6 chars):"));
        form.add(baseNameField);
        form.add(new JLabel("Columns:"));
        form.add(colsSpinner);
        form.add(new JLabel("Rows:"));
        form.add(rowsSpinner);

        int result = JOptionPane.showConfirmDialog(this, form, "Paste Composite", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (result != JOptionPane.OK_OPTION) return;

        String baseName = baseNameField.getText().trim().toUpperCase(Locale.ROOT);
        if (baseName.isEmpty() || baseName.length() > 6) {
            JOptionPane.showMessageDialog(this, "Base name must be 1–6 characters.", "Paste Composite", JOptionPane.WARNING_MESSAGE);
            return;
        }
        int cols = ((Number) colsSpinner.getValue()).intValue();
        int rows = ((Number) rowsSpinner.getValue()).intValue();
        if (cols * rows < 2) {
            JOptionPane.showMessageDialog(this, "Columns × Rows must be at least 2.", "Paste Composite", JOptionPane.WARNING_MESSAGE);
            return;
        }

        int[] palette = buildPalette();
        int srcTileW = image.getWidth() / cols;
        int srcTileH = image.getHeight() / rows;
        int tileW = Math.max(64, (srcTileW / 64) * 64);
        int tileH = Math.max(64, (srcTileH / 64) * 64);

        for (int row = 0; row < rows; row++) {
            for (int col = 0; col < cols; col++) {
                String name = String.format("%s%X%X.RAW", baseName, col, row);
                BufferedImage tile = new BufferedImage(tileW, tileH, BufferedImage.TYPE_INT_ARGB);
                java.awt.Graphics2D tg = tile.createGraphics();
                tg.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                tg.drawImage(image.getSubimage(col * srcTileW, row * srcTileH, srcTileW, srcTileH), 0, 0, tileW, tileH, null);
                tg.dispose();

                byte[] data = quantizeToPalette(tile, palette, tileW, tileH);
                TrackTexture texture = new TrackTexture();
                texture.setName(name);
                texture.setWidth(tileW);
                texture.setHeight(tileH);
                texture.setData(data);
                texture.setModelTexture(false);

                boolean replaced = false;
                for (int i = 0; i < document.getTextures().size(); i++) {
                    if (Objects.equals(normalize(document.getTextures().get(i).getName()), normalize(name))) {
                        document.getTextures().set(i, texture);
                        replaced = true;
                        break;
                    }
                }
                if (!replaced) {
                    document.getTextures().add(texture);
                }
            }
        }
        changed = true;
        invalidateTextureRenderCaches.run();
        rebuildTrackGrid();
    }

    private void editAnimatedTexture() {
        if (selectedTrackIndex < 0 || selectedTrackIndex >= document.getTextures().size()) {
            JOptionPane.showMessageDialog(this, "Select a texture first.", "Animate", JOptionPane.WARNING_MESSAGE);
            return;
        }
        String selectedName = document.getTextures().get(selectedTrackIndex).getName();

        AnimatedTexture existing = null;
        for (AnimatedTexture at : document.getAnimatedTextures()) {
            if (at.getFrameTextureNames().stream().anyMatch(n -> Objects.equals(normalize(n), normalize(selectedName)))) {
                existing = at;
                break;
            }
        }

        DefaultListModel<String> listModel = new DefaultListModel<>();
        int initialPeriod = 10;
        boolean isNew = existing == null;
        if (!isNew) {
            existing.getFrameTextureNames().forEach(listModel::addElement);
            initialPeriod = existing.getPeriod();
        } else {
            listModel.addElement(selectedName);
        }

        JList<String> frameList = new JList<>(listModel);
        frameList.setVisibleRowCount(6);
        JSpinner periodSpinner = new JSpinner(new SpinnerNumberModel(initialPeriod, 1, 9999, 1));

        JPanel frameButtons = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        JButton addFrame = new JButton("Add Current");
        addFrame.addActionListener(ev -> {
            String name = document.getTextures().get(selectedTrackIndex).getName();
            if (!listModel.contains(name)) listModel.addElement(name);
        });
        JButton removeFrame = new JButton("Remove");
        removeFrame.addActionListener(ev -> {
            int idx = frameList.getSelectedIndex();
            if (idx >= 0 && listModel.size() > 1) listModel.remove(idx);
        });
        frameButtons.add(addFrame);
        frameButtons.add(removeFrame);

        JPanel form = new JPanel(new BorderLayout(4, 4));
        form.setBorder(BorderFactory.createEmptyBorder(8, 8, 4, 8));
        JPanel header = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        header.add(new JLabel("Period (frames):"));
        header.add(periodSpinner);
        form.add(header, BorderLayout.NORTH);
        form.add(new JScrollPane(frameList), BorderLayout.CENTER);
        form.add(frameButtons, BorderLayout.SOUTH);

        JDialog dlg = new JDialog(this, "Animate Texture", true);
        dlg.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);

        JPanel bottomButtons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 4));
        JButton ok = new JButton("OK");
        JButton cancel = new JButton("Cancel");
        JButton delete = new JButton("Delete Animation");
        delete.setEnabled(!isNew);
        AnimatedTexture existingFinal = existing;

        delete.addActionListener(ev -> {
            document.getAnimatedTextures().remove(existingFinal);
            changed = true;
            dlg.dispose();
        });
        ok.addActionListener(ev -> {
            List<String> names = new ArrayList<>();
            for (int i = 0; i < listModel.size(); i++) names.add(listModel.get(i));
            if (names.size() < 2) {
                JOptionPane.showMessageDialog(dlg, "An animation needs at least 2 frames.", "Animate", JOptionPane.WARNING_MESSAGE);
                return;
            }
            int period = ((Number) periodSpinner.getValue()).intValue();
            if (!isNew) {
                existingFinal.getFrameTextureNames().clear();
                existingFinal.getFrameTextureNames().addAll(names);
                existingFinal.setPeriod(period);
            } else {
                AnimatedTexture newAt = new AnimatedTexture();
                newAt.setPeriod(period);
                newAt.getFrameTextureNames().addAll(names);
                document.getAnimatedTextures().add(newAt);
            }
            changed = true;
            dlg.dispose();
        });
        cancel.addActionListener(ev -> dlg.dispose());
        bottomButtons.add(delete);
        bottomButtons.add(ok);
        bottomButtons.add(cancel);

        dlg.setLayout(new BorderLayout());
        dlg.add(form, BorderLayout.CENTER);
        dlg.add(bottomButtons, BorderLayout.SOUTH);
        dlg.getRootPane().setDefaultButton(ok);
        dlg.pack();
        dlg.setResizable(false);
        dlg.setLocationRelativeTo(this);
        dlg.setVisible(true);
    }

    private static byte[] quantizeToPalette(BufferedImage image, int[] palette, int width, int height) {
        byte[] data = new byte[width * height];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int argb = image.getRGB(x, y);
                int r = (argb >> 16) & 0xFF;
                int g = (argb >> 8) & 0xFF;
                int b = argb & 0xFF;
                int best = 0;
                int bestDist = Integer.MAX_VALUE;
                for (int i = 0; i < palette.length; i++) {
                    int dr = r - ((palette[i] >> 16) & 0xFF);
                    int dg = g - ((palette[i] >> 8) & 0xFF);
                    int db = b - (palette[i] & 0xFF);
                    int dist = dr * dr + dg * dg + db * db;
                    if (dist < bestDist) {
                        bestDist = dist;
                        best = i;
                        if (dist == 0) break;
                    }
                }
                data[y * width + x] = (byte) best;
            }
        }
        return data;
    }

    private static BufferedImage toBufferedImage(java.awt.Image img) {
        if (img instanceof BufferedImage bi) return bi;
        BufferedImage bi = new BufferedImage(img.getWidth(null), img.getHeight(null), BufferedImage.TYPE_INT_ARGB);
        java.awt.Graphics2D g = bi.createGraphics();
        g.drawImage(img, 0, 0, null);
        g.dispose();
        return bi;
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




