package com.mtm2.jtraxx.ui.dialog;

import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackModel;
import com.mtm2.jtraxx.domain.track.TrackTexture;
import com.mtm2.jtraxx.domain.track.TrackModelPolygon;
import com.mtm2.jtraxx.domain.track.TrackModelVertex;
import com.mtm2.jtraxx.domain.track.TexturePaletteRemapper;
import com.mtm2.jtraxx.io.bin.TrackModelBinDecoder;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSlider;
import javax.swing.JTextField;
import javax.swing.JTextArea;
import javax.swing.ListSelectionModel;
import javax.swing.filechooser.FileNameExtensionFilter;

public final class ModelViewerDialog extends JDialog {
    private static final int PREVIEW_SIZE = 220;

    private final TrackDocument document;
    private final Path modelsFolder;
    private final Path artFolder;
    private final TrackModelBinDecoder decoder = new TrackModelBinDecoder();
    private final DefaultListModel<ModelItem> modelListModel = new DefaultListModel<>();
    private final JList<ModelItem> modelList = new JList<>(modelListModel);
    private final JLabel previewLabel = new JLabel("No model", JLabel.CENTER);
    private final JTextField nameField = new JTextField();
    private final JTextField formatField = new JTextField();
    private final JTextField verticesField = new JTextField();
    private final JTextField polygonsField = new JTextField();
    private final JTextField baseZField = new JTextField();
    private final JTextField magnifyField = new JTextField();
    private final JTextArea metadataArea = new JTextArea(8, 24);
    private final JSlider yawSlider = new JSlider(-180, 180, 0);
    private final JSlider pitchSlider = new JSlider(-90, 90, 0);
    private TrackModel clipboard;
    private String appliedModelName;
    private boolean changed;

    public ModelViewerDialog(java.awt.Frame owner, TrackDocument document, Path modelsFolder, Path artFolder) {
        super(owner, "Models", true);
        this.document = document;
        this.modelsFolder = modelsFolder;
        this.artFolder = artFolder;
        buildUi();
        rebuildModelList(null);
        pack();
        setResizable(true);
        setLocationRelativeTo(owner);
    }

    public boolean showDialog() {
        setVisible(true);
        return changed;
    }

    public String appliedModelName() {
        return appliedModelName;
    }

    private void buildUi() {
        JPanel content = new JPanel(new BorderLayout(8, 8));
        content.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        modelList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        modelList.addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting()) {
                updateSelectionDetails();
            }
        });

        JPanel left = new JPanel(new BorderLayout(4, 4));
        left.add(buildToolbar(), BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(modelList);
        scroll.setPreferredSize(new Dimension(200, 300));
        left.add(scroll, BorderLayout.CENTER);
        content.add(left, BorderLayout.WEST);

        JPanel previewPanel = new JPanel(new BorderLayout(4, 4));
        previewLabel.setOpaque(true);
        previewLabel.setBackground(Color.BLACK);
        previewLabel.setPreferredSize(new Dimension(PREVIEW_SIZE, PREVIEW_SIZE));
        previewLabel.setBorder(BorderFactory.createLineBorder(Color.GRAY));
        previewPanel.add(previewLabel, BorderLayout.CENTER);
        yawSlider.setPreferredSize(new Dimension(PREVIEW_SIZE, 22));
        pitchSlider.setOrientation(JSlider.VERTICAL);
        pitchSlider.setPreferredSize(new Dimension(18, PREVIEW_SIZE));
        yawSlider.addChangeListener(event -> updateSelectionDetails());
        pitchSlider.addChangeListener(event -> updateSelectionDetails());
        previewPanel.add(yawSlider, BorderLayout.SOUTH);
        previewPanel.add(pitchSlider, BorderLayout.EAST);

        JPanel details = new JPanel(new GridLayout(0, 2, 4, 4));
        nameField.setEditable(true);
        formatField.setEditable(false);
        verticesField.setEditable(false);
        polygonsField.setEditable(false);
        baseZField.setEditable(false);
        magnifyField.setEditable(false);
        details.add(new JLabel("Name"));
        details.add(nameField);
        details.add(new JLabel("Format"));
        details.add(formatField);
        details.add(new JLabel("Vertices"));
        details.add(verticesField);
        details.add(new JLabel("Polygons"));
        details.add(polygonsField);
        details.add(new JLabel("Base Z"));
        details.add(baseZField);
        details.add(new JLabel("Magnify"));
        details.add(magnifyField);

        metadataArea.setEditable(false);
        metadataArea.setLineWrap(false);
        metadataArea.setWrapStyleWord(false);
        metadataArea.setFont(new java.awt.Font(java.awt.Font.MONOSPACED, java.awt.Font.PLAIN, 12));
        JScrollPane metadataScroll = new JScrollPane(metadataArea);
        metadataScroll.setBorder(BorderFactory.createTitledBorder("BIN Metadata"));

        JPanel centerPanel = new JPanel(new BorderLayout(4, 8));
        centerPanel.add(details, BorderLayout.NORTH);
        centerPanel.add(metadataScroll, BorderLayout.CENTER);

        JButton apply = new JButton("Apply");
        apply.addActionListener(event -> applySelectedModel());
        JPanel right = new JPanel(new BorderLayout(4, 8));
        right.add(previewPanel, BorderLayout.NORTH);
        right.add(centerPanel, BorderLayout.CENTER);
        right.add(apply, BorderLayout.SOUTH);
        content.add(right, BorderLayout.CENTER);

        setContentPane(content);
    }

    private JPanel buildToolbar() {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        panel.add(button("Load", this::loadModel));
        panel.add(button("Cut", this::cutModel));
        panel.add(button("Complete Cut", this::completeCutModel));
        panel.add(button("Copy", this::copyModel));
        panel.add(button("Paste", this::pasteModel));
        panel.add(button("Purge", this::purgeEmptyModels));
        return panel;
    }

    private JButton button(String label, Runnable action) {
        JButton button = new JButton(label);
        button.addActionListener(event -> action.run());
        return button;
    }

    private void rebuildModelList(String selectionName) {
        modelListModel.clear();
        Map<String, Integer> textureColors = representativeTextureColors();
        LinkedHashSet<String> seenBasenames = new LinkedHashSet<>();
        for (int i = 0; i < document.getModels().size(); i++) {
            TrackModel m = document.getModels().get(i);
            String key = modelBasenameKey(m.getName());
            if (key.isBlank()) {
                key = "__idx_" + i;
            }
            if (!seenBasenames.add(key)) {
                continue;
            }
            modelListModel.addElement(new ModelItem(i, m, hasMissingTextures(m, textureColors)));
        }
        if (selectionName != null) {
            String want = modelBasenameKey(selectionName);
            for (int i = 0; i < modelListModel.size(); i++) {
                if (Objects.equals(modelBasenameKey(modelListModel.get(i).model().getName()), want)) {
                    modelList.setSelectedIndex(i);
                    return;
                }
            }
        }
        if (!modelListModel.isEmpty()) {
            modelList.setSelectedIndex(0);
        } else {
            updateSelectionDetails();
        }
    }

    private ModelItem selectedItem() {
        return modelList.getSelectedValue();
    }

    private void updateSelectionDetails() {
        ModelItem item = selectedItem();
        if (item == null) {
            nameField.setText("");
            formatField.setText("");
            verticesField.setText("");
            polygonsField.setText("");
            baseZField.setText("");
            magnifyField.setText("");
            metadataArea.setText("");
            previewLabel.setIcon(null);
            previewLabel.setText("No model");
            return;
        }
        TrackModel model = item.model();
        nameField.setText(Objects.toString(model.getName(), ""));
        formatField.setText(Objects.toString(model.getFormat(), ""));
        verticesField.setText(Integer.toString(model.getVertices().size()));
        polygonsField.setText(Integer.toString(model.getPolygons().size()));
        baseZField.setText(Integer.toString(model.getBaseZ()));
        magnifyField.setText(Integer.toString(model.getMagnifyPower()));
        metadataArea.setText(buildMetadataSummary(model));
        metadataArea.setCaretPosition(0);
        previewLabel.setText("");
        previewLabel.setIcon(new ImageIcon(renderPreview(model)));
    }

    private BufferedImage renderPreview(TrackModel model) {
        BufferedImage image = new BufferedImage(PREVIEW_SIZE, PREVIEW_SIZE, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setColor(new Color(18, 20, 24));
        g.fillRect(0, 0, PREVIEW_SIZE, PREVIEW_SIZE);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        if (model.isMissingPodAsset()) {
            g.setColor(new Color(255, 120, 200));
            g.drawString("Missing BIN file", 8, PREVIEW_SIZE / 2);
            g.dispose();
            return image;
        }
        if (model.getVertices().isEmpty()) {
            g.setColor(Color.LIGHT_GRAY);
            g.drawString("No decoded geometry", 92, PREVIEW_SIZE / 2);
            g.dispose();
            return image;
        }

        Bounds bounds = bounds(model);
        double yaw = Math.toRadians(yawSlider.getValue());
        double pitch = Math.toRadians(pitchSlider.getValue());
        double scale = Math.min(
                (PREVIEW_SIZE - 24.0) / Math.max(1, bounds.maxSpan()),
                (PREVIEW_SIZE - 24.0) / Math.max(1, bounds.maxSpan()));
        Map<String, Integer> textureColors = representativeTextureColors();
        for (TrackModelPolygon polygon : model.getPolygons()) {
            int[] indices = polygon.vertexIndices();
            if (indices.length < 2) {
                continue;
            }
            Polygon shape = new Polygon();
            for (int index : indices) {
                TrackModelVertex vertex = vertexAt(model, index);
                if (vertex != null) {
                    int[] point = projectPreview(vertex, bounds, scale, yaw, pitch);
                    shape.addPoint(point[0], point[1]);
                }
            }
            if (shape.npoints >= 3) {
                int color = polygon.isSolidColorFace()
                        ? (0xFF000000 | (polygon.solidColorRgb() & 0x00FFFFFF))
                        : textureColors.getOrDefault(normalize(polygon.textureName()), 0xFF606060);
                g.setColor(new Color(color, true));
                g.fillPolygon(shape);
            }
            g.setColor(new Color(122, 190, 255));
            for (int i = 0; i < indices.length; i++) {
                TrackModelVertex a = vertexAt(model, indices[i]);
                TrackModelVertex b = vertexAt(model, indices[(i + 1) % indices.length]);
                if (a != null && b != null) {
                    int[] pa = projectPreview(a, bounds, scale, yaw, pitch);
                    int[] pb = projectPreview(b, bounds, scale, yaw, pitch);
                    g.drawLine(pa[0], pa[1], pb[0], pb[1]);
                }
            }
        }
        g.dispose();
        return image;
    }

    private void applyProperties() {
        ModelItem item = selectedItem();
        if (item == null) {
            return;
        }
        String oldName = item.model().getName();
        item.model().setName(blankToNull(nameField.getText()));
        changed = true;
        rebuildModelList(item.model().getName() != null ? item.model().getName() : oldName);
    }

    private void applySelectedModel() {
        ModelItem item = selectedItem();
        if (item == null) {
            return;
        }
        applyProperties();
        appliedModelName = item.model().getName();
        changed = true;
        dispose();
    }

    private void loadModel() {
        JFileChooser chooser = new JFileChooser(modelsFolder != null ? modelsFolder.toFile() : null);
        chooser.setFileFilter(new FileNameExtensionFilter("Model files (*.bin, *.lwo, *)", "bin", "lwo"));
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        Path file = chooser.getSelectedFile().toPath();
        try {
            String modelName = file.getFileName().toString().toUpperCase(Locale.ROOT);
            TrackModel model = findOrCreateModel(modelName);
            model.setData(Files.readAllBytes(file));
            decoder.decodeInto(model);
            hydrateModelTextures(model);
            changed = true;
            rebuildModelList(model.getName());
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Load Model", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void cutModel() {
        ModelItem item = selectedItem();
        if (item == null) {
            return;
        }
        clipboard = copyOf(item.model());
        document.getModels().remove(item.index());
        changed = true;
        rebuildModelList(null);
    }

    private void completeCutModel() {
        ModelItem item = selectedItem();
        if (item == null) {
            return;
        }
        String modelName = item.model().getName();
        cutModel();
        if (modelName != null && !modelName.isBlank()) {
            document.getModelTextures().removeIf(texture ->
                    texture.getName() != null && texture.getName().toUpperCase(Locale.ROOT).startsWith(prefix(modelName)));
        }
        changed = true;
    }

    private void copyModel() {
        ModelItem item = selectedItem();
        if (item != null) {
            clipboard = copyOf(item.model());
        }
    }

    private void pasteModel() {
        if (clipboard == null) {
            return;
        }
        TrackModel model = copyOf(clipboard);
        document.getModels().add(model);
        changed = true;
        rebuildModelList(model.getName());
    }

    private void purgeEmptyModels() {
        int before = document.getModels().size();
        document.getModels().removeIf(model -> model.getData() == null || model.getData().length == 0);
        int removed = before - document.getModels().size();
        if (removed > 0) {
            changed = true;
            rebuildModelList(null);
        }
        JOptionPane.showMessageDialog(this, "Purged " + removed + " empty model(s).", "Purge", JOptionPane.INFORMATION_MESSAGE);
    }

    private static TrackModel copyOf(TrackModel source) {
        TrackModel copy = new TrackModel();
        copy.setName(source.getName());
        copy.setData(source.getData() != null ? source.getData().clone() : null);
        copy.setBaseZ(source.getBaseZ());
        copy.setMagnifyPower(source.getMagnifyPower());
        copy.setFormat(source.getFormat());
        copy.setGeometryDecoded(source.isGeometryDecoded());
        copy.setRawVertexBounds(source.getRawVertexBounds());
        copy.setAnimatedTexturesSpec(source.getAnimatedTexturesSpec());
        copy.getAnimatedTextureNames().addAll(source.getAnimatedTextureNames());
        copy.getVertices().addAll(source.getVertices());
        copy.getPolygons().addAll(source.getPolygons());
        copy.setBackdrop(source.isBackdrop());
        copy.setMissingPodAsset(source.isMissingPodAsset());
        return copy;
    }

    private TrackModel findOrCreateModel(String modelName) {
        return document.getOrCreateModel(modelName);
    }

    private static String modelBasenameKey(String name) {
        return TrackDocument.modelBasenameKey(name);
    }

    private void hydrateModelTextures(TrackModel model) {
        Set<String> names = new HashSet<>();
        for (TrackModelPolygon polygon : model.getPolygons()) {
            if (polygon.textureName() != null && !polygon.textureName().isBlank()) {
                names.add(polygon.textureName());
            }
        }
        names.addAll(model.getAnimatedTextureNames());
        for (String name : names) {
            TrackTexture texture = findOrCreateModelTexture(name);
            if (texture.getData() == null || texture.getData().length == 0) {
                loadModelTexture(texture);
            }
        }
    }

    private TrackTexture findOrCreateModelTexture(String textureName) {
        String normalized = normalize(textureName);
        for (TrackTexture texture : document.getModelTextures()) {
            if (Objects.equals(normalize(texture.getName()), normalized)) {
                return texture;
            }
        }
        TrackTexture texture = new TrackTexture();
        texture.setName(textureName.toUpperCase(Locale.ROOT));
        texture.setModelTexture(true);
        document.getModelTextures().add(texture);
        return texture;
    }

    private void loadModelTexture(TrackTexture texture) {
        Path path = resolveArtPath(texture.getName());
        if (path == null) {
            return;
        }
        try {
            byte[] data = Files.readAllBytes(path);
            texture.setData(data);
            texture.setWidth(data.length == 65536 ? 256 : 64);
            texture.setHeight(data.length == 65536 ? 256 : 64);
            texture.setModelTexture(true);
            TexturePaletteRemapper.remapTexturePixelsToTrackPalette(document, effectiveArtFolder(), texture);
        } catch (IOException ignored) {
        }
    }

    private Path resolveArtPath(String textureName) {
        Path effectiveArtFolder = effectiveArtFolder();
        if (effectiveArtFolder == null || textureName == null || textureName.isBlank()) {
            return null;
        }
        String name = textureName.replace('/', '\\').trim();
        String upper = name.toUpperCase(Locale.ROOT);
        if (upper.startsWith("ART\\")) {
            name = name.substring(4);
        }
        if (!name.contains(".")) {
            name = name + ".RAW";
        }
        Path path = effectiveArtFolder.resolve(name).normalize();
        return Files.isRegularFile(path) ? path : null;
    }

    private Path effectiveArtFolder() {
        if (artFolder != null && Files.isDirectory(artFolder)) {
            return artFolder;
        }
        if (modelsFolder != null && modelsFolder.getParent() != null) {
            Path sibling = modelsFolder.getParent().resolve("ART");
            if (Files.isDirectory(sibling)) {
                return sibling;
            }
        }
        return null;
    }

    private Map<String, Integer> representativeTextureColors() {
        Map<String, Integer> colors = new HashMap<>();
        for (TrackTexture texture : document.getModelTextures()) {
            colors.put(normalize(texture.getName()), representativeTextureColor(texture));
        }
        return colors;
    }

    private int representativeTextureColor(TrackTexture texture) {
        byte[] data = texture.getData();
        byte[] act = document.getPalette().getActData();
        if (data == null || data.length == 0 || act == null || act.length < 256 * 3) {
            return 0xFF606060;
        }
        long r = 0;
        long g = 0;
        long b = 0;
        int count = 0;
        int step = Math.max(1, data.length / 256);
        for (int i = 0; i < data.length; i += step) {
            int index = Byte.toUnsignedInt(data[i]);
            r += Byte.toUnsignedInt(act[index * 3]);
            g += Byte.toUnsignedInt(act[index * 3 + 1]);
            b += Byte.toUnsignedInt(act[index * 3 + 2]);
            count++;
        }
        if (count == 0) {
            return 0xFF606060;
        }
        return 0xFF000000
                | (((int) (r / count)) << 16)
                | (((int) (g / count)) << 8)
                | ((int) (b / count));
    }

    private static Bounds bounds(TrackModel model) {
        int minX = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int minY = Integer.MAX_VALUE;
        int maxY = Integer.MIN_VALUE;
        int minZ = Integer.MAX_VALUE;
        int maxZ = Integer.MIN_VALUE;
        for (TrackModelVertex vertex : model.getVertices()) {
            minX = Math.min(minX, vertex.x());
            maxX = Math.max(maxX, vertex.x());
            minY = Math.min(minY, vertex.y());
            maxY = Math.max(maxY, vertex.y());
            minZ = Math.min(minZ, vertex.z());
            maxZ = Math.max(maxZ, vertex.z());
        }
        return new Bounds(minX, maxX, minY, maxY, minZ, maxZ);
    }

    private static TrackModelVertex vertexAt(TrackModel model, int index) {
        return index >= 0 && index < model.getVertices().size() ? model.getVertices().get(index) : null;
    }

    private static int[] projectPreview(TrackModelVertex vertex, Bounds bounds, double scale, double yaw, double pitch) {
        double x = vertex.x() - bounds.centerX();
        double y = vertex.y() - bounds.centerY();
        double z = vertex.z() - bounds.centerZ();
        double cosYaw = Math.cos(yaw);
        double sinYaw = Math.sin(yaw);
        double yawX = x * cosYaw - y * sinYaw;
        double yawY = x * sinYaw + y * cosYaw;
        double cosPitch = Math.cos(pitch);
        double sinPitch = Math.sin(pitch);
        double viewY = yawY * cosPitch - z * sinPitch;
        return new int[] {
            PREVIEW_SIZE / 2 + (int) Math.round(yawX * scale),
            PREVIEW_SIZE / 2 - (int) Math.round(viewY * scale)
        };
    }

    private static String prefix(String modelName) {
        int dot = modelName.lastIndexOf('.');
        return (dot >= 0 ? modelName.substring(0, dot) : modelName).toUpperCase(Locale.ROOT);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private static String normalize(String value) {
        return value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
    }

    private static String buildMetadataSummary(TrackModel model) {
        Map<Integer, Integer> faceTypes = new java.util.TreeMap<>();
        int solidFaces = 0;
        int transparentFaces = 0;
        int texturedFaces = 0;
        int storedHeaderFaces = 0;
        for (TrackModelPolygon polygon : model.getPolygons()) {
            faceTypes.merge(polygon.type(), 1, Integer::sum);
            if (polygon.isSolidColorFace()) {
                solidFaces++;
            } else if (polygon.textureName() != null && !polygon.textureName().isBlank()) {
                texturedFaces++;
            }
            if (polygon.usesTextureTransparency()) {
                transparentFaces++;
            }
            if (polygon.storedNormalX() != 0
                    || polygon.storedNormalY() != 0
                    || polygon.storedNormalZ() != 0
                    || polygon.faceMagic() != 0) {
                storedHeaderFaces++;
            }
        }

        StringBuilder sb = new StringBuilder();
        sb.append("Decoded geometry: ").append(model.isGeometryDecoded() ? "yes" : "no").append('\n');
        sb.append("Backdrop: ").append(model.isBackdrop() ? "yes" : "no").append('\n');
        sb.append("Missing POD asset: ").append(model.isMissingPodAsset() ? "yes" : "no").append('\n');
        if (model.getRawVertexBounds() != null) {
            sb.append("Raw bounds: ").append(model.getRawVertexBounds().describe()).append('\n');
        }
        sb.append("Animated textures: ").append(model.getAnimatedTextureNames().size()).append('\n');
        sb.append("Solid faces (0x19): ").append(solidFaces).append('\n');
        sb.append("Transparent faces (0x11/0x33): ").append(transparentFaces).append('\n');
        sb.append("Textured faces: ").append(texturedFaces).append('\n');
        sb.append("Stored face headers: ").append(storedHeaderFaces).append('/').append(model.getPolygons().size()).append('\n');
        sb.append("Face types:");
        if (faceTypes.isEmpty()) {
            sb.append(" none");
        } else {
            for (Map.Entry<Integer, Integer> entry : faceTypes.entrySet()) {
                sb.append('\n')
                        .append("  0x")
                        .append(String.format(Locale.ROOT, "%02X", entry.getKey()))
                        .append(" = ")
                        .append(entry.getValue());
            }
        }
        return sb.toString();
    }

    private record Bounds(int minX, int maxX, int minY, int maxY, int minZ, int maxZ) {
        int centerX() {
            return (minX + maxX) / 2;
        }

        int centerY() {
            return (minY + maxY) / 2;
        }

        int centerZ() {
            return (minZ + maxZ) / 2;
        }

        int maxSpan() {
            return Math.max(Math.max(maxX - minX, maxY - minY), maxZ - minZ);
        }
    }

    private boolean hasMissingTextures(TrackModel model, Map<String, Integer> textureColors) {
        for (TrackModelPolygon polygon : model.getPolygons()) {
            String name = normalize(polygon.textureName());
            if (!name.isBlank() && !textureColors.containsKey(name)) {
                return true;
            }
        }
        for (String animName : model.getAnimatedTextureNames()) {
            if (!normalize(animName).isBlank() && !textureColors.containsKey(normalize(animName))) {
                return true;
            }
        }
        return false;
    }

    private record ModelItem(int index, TrackModel model, boolean missingTextures) {
        @Override
        public String toString() {
            String base = Objects.toString(model.getName(), "<unnamed>");
            if (model.isMissingPodAsset()) {
                return base + " [missing BIN]";
            }
            return missingTextures ? base + " [missing tex]" : base;
        }
    }
}




