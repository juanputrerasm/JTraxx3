package com.mtm2.jtraxx.ui;

import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackDocument.TrackModel;
import com.mtm2.jtraxx.domain.track.TrackModelPolygon;
import com.mtm2.jtraxx.domain.track.TrackModelVertex;
import com.mtm2.jtraxx.io.pod.TrackModelBinDecoder;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Objects;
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
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.filechooser.FileNameExtensionFilter;

final class ModelViewerDialog extends JDialog {
    private static final int PREVIEW_SIZE = 320;

    private final TrackDocument document;
    private final Path modelsFolder;
    private final TrackModelBinDecoder decoder = new TrackModelBinDecoder();
    private final DefaultListModel<ModelItem> modelListModel = new DefaultListModel<>();
    private final JList<ModelItem> modelList = new JList<>(modelListModel);
    private final JLabel previewLabel = new JLabel("No model", JLabel.CENTER);
    private final JTextField nameField = new JTextField();
    private final JLabel detailsLabel = new JLabel(" ");
    private TrackModel clipboard;
    private boolean changed;

    ModelViewerDialog(java.awt.Frame owner, TrackDocument document, Path modelsFolder) {
        super(owner, "Models", true);
        this.document = document;
        this.modelsFolder = modelsFolder;
        buildUi();
        rebuildModelList(null);
        setMinimumSize(new Dimension(820, 520));
        pack();
        setLocationRelativeTo(owner);
    }

    boolean showDialog() {
        setVisible(true);
        return changed;
    }

    private void buildUi() {
        JPanel content = new JPanel(new BorderLayout(10, 10));
        content.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        modelList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        modelList.addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting()) {
                updateSelectionDetails();
            }
        });
        JScrollPane scroll = new JScrollPane(modelList);
        scroll.setPreferredSize(new Dimension(260, 420));
        content.add(scroll, BorderLayout.WEST);

        JPanel center = new JPanel(new BorderLayout(8, 8));
        previewLabel.setOpaque(true);
        previewLabel.setBackground(Color.BLACK);
        previewLabel.setPreferredSize(new Dimension(PREVIEW_SIZE, PREVIEW_SIZE));
        previewLabel.setBorder(BorderFactory.createLineBorder(Color.GRAY));
        center.add(previewLabel, BorderLayout.CENTER);
        center.add(detailsLabel, BorderLayout.SOUTH);
        content.add(center, BorderLayout.CENTER);

        JPanel right = new JPanel(new BorderLayout(0, 8));
        right.add(buildPropertiesPanel(), BorderLayout.NORTH);
        right.add(buildButtonsPanel(), BorderLayout.SOUTH);
        content.add(right, BorderLayout.EAST);

        setContentPane(content);
    }

    private JPanel buildPropertiesPanel() {
        JPanel panel = new JPanel(new BorderLayout(0, 8));
        JPanel form = new JPanel(new GridLayout(0, 2, 6, 6));
        form.setBorder(BorderFactory.createTitledBorder("Properties"));
        form.add(new JLabel("Name"));
        form.add(nameField);
        JButton apply = new JButton("Apply");
        apply.addActionListener(event -> applyProperties());
        panel.add(form, BorderLayout.CENTER);
        panel.add(apply, BorderLayout.SOUTH);
        return panel;
    }

    private JPanel buildButtonsPanel() {
        JPanel panel = new JPanel(new GridLayout(0, 1, 0, 6));
        panel.setBorder(BorderFactory.createTitledBorder("Commands"));
        panel.add(button("Load...", this::loadModel));
        panel.add(button("Cut", this::cutModel));
        panel.add(button("Complete Cut", this::completeCutModel));
        panel.add(button("Copy", this::copyModel));
        panel.add(button("Paste", this::pasteModel));
        panel.add(button("Purge Empty", this::purgeEmptyModels));
        panel.add(button("Close", this::dispose));
        return panel;
    }

    private JButton button(String label, Runnable action) {
        JButton button = new JButton(label);
        button.addActionListener(event -> action.run());
        return button;
    }

    private void rebuildModelList(String selectionName) {
        modelListModel.clear();
        for (int i = 0; i < document.getModels().size(); i++) {
            modelListModel.addElement(new ModelItem(i, document.getModels().get(i)));
        }
        if (selectionName != null) {
            for (int i = 0; i < modelListModel.size(); i++) {
                if (Objects.equals(normalize(modelListModel.get(i).model().getName()), normalize(selectionName))) {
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
            detailsLabel.setText("No model selected");
            previewLabel.setIcon(null);
            previewLabel.setText("No model");
            return;
        }
        TrackModel model = item.model();
        nameField.setText(Objects.toString(model.getName(), ""));
        int bytes = model.getData() != null ? model.getData().length : 0;
        detailsLabel.setText(model.getFormat()
                + ", vertices " + model.getVertices().size()
                + ", polygons " + model.getPolygons().size()
                + ", " + bytes + " bytes");
        previewLabel.setText("");
        previewLabel.setIcon(new ImageIcon(renderPreview(model)));
    }

    private BufferedImage renderPreview(TrackModel model) {
        BufferedImage image = new BufferedImage(PREVIEW_SIZE, PREVIEW_SIZE, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setColor(new Color(18, 20, 24));
        g.fillRect(0, 0, PREVIEW_SIZE, PREVIEW_SIZE);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        if (model.getVertices().isEmpty()) {
            g.setColor(Color.LIGHT_GRAY);
            g.drawString("No decoded geometry", 92, PREVIEW_SIZE / 2);
            g.dispose();
            return image;
        }

        Bounds bounds = bounds(model);
        double scale = Math.min(
                (PREVIEW_SIZE - 40.0) / Math.max(1, bounds.maxX() - bounds.minX()),
                (PREVIEW_SIZE - 40.0) / Math.max(1, bounds.maxY() - bounds.minY()));
        g.setColor(new Color(122, 190, 255));
        for (TrackModelPolygon polygon : model.getPolygons()) {
            int[] indices = polygon.vertexIndices();
            for (int i = 0; i < indices.length; i++) {
                TrackModelVertex a = vertexAt(model, indices[i]);
                TrackModelVertex b = vertexAt(model, indices[(i + 1) % indices.length]);
                if (a != null && b != null) {
                    g.drawLine(projectX(a, bounds, scale), projectY(a, bounds, scale),
                            projectX(b, bounds, scale), projectY(b, bounds, scale));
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

    private void loadModel() {
        JFileChooser chooser = new JFileChooser(modelsFolder != null ? modelsFolder.toFile() : null);
        chooser.setFileFilter(new FileNameExtensionFilter("Model files (*.bin, *.lwo, *)", "bin", "lwo"));
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        Path file = chooser.getSelectedFile().toPath();
        try {
            TrackModel model = selectedItem() != null ? selectedItem().model() : new TrackModel();
            if (selectedItem() == null) {
                document.getModels().add(model);
            }
            model.setName(file.getFileName().toString().toUpperCase(Locale.ROOT));
            model.setData(Files.readAllBytes(file));
            decoder.decodeInto(model);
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
        copy.setFormat(source.getFormat());
        copy.setGeometryDecoded(source.isGeometryDecoded());
        copy.setAnimatedTexturesSpec(source.getAnimatedTexturesSpec());
        copy.getAnimatedTextureNames().addAll(source.getAnimatedTextureNames());
        copy.getVertices().addAll(source.getVertices());
        copy.getPolygons().addAll(source.getPolygons());
        copy.setBackdrop(source.isBackdrop());
        return copy;
    }

    private static Bounds bounds(TrackModel model) {
        int minX = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int minY = Integer.MAX_VALUE;
        int maxY = Integer.MIN_VALUE;
        for (TrackModelVertex vertex : model.getVertices()) {
            minX = Math.min(minX, vertex.x());
            maxX = Math.max(maxX, vertex.x());
            minY = Math.min(minY, vertex.y());
            maxY = Math.max(maxY, vertex.y());
        }
        return new Bounds(minX, maxX, minY, maxY);
    }

    private static TrackModelVertex vertexAt(TrackModel model, int index) {
        return index >= 0 && index < model.getVertices().size() ? model.getVertices().get(index) : null;
    }

    private static int projectX(TrackModelVertex vertex, Bounds bounds, double scale) {
        return 20 + (int) Math.round((vertex.x() - bounds.minX()) * scale);
    }

    private static int projectY(TrackModelVertex vertex, Bounds bounds, double scale) {
        return PREVIEW_SIZE - 20 - (int) Math.round((vertex.y() - bounds.minY()) * scale);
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

    private record Bounds(int minX, int maxX, int minY, int maxY) {
    }

    private record ModelItem(int index, TrackModel model) {
        @Override
        public String toString() {
            return "#" + index + " " + Objects.toString(model.getName(), "<unnamed>");
        }
    }
}
