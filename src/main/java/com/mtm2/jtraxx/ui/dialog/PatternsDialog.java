package com.mtm2.jtraxx.ui.dialog;

import com.mtm2.jtraxx.io.txp.TexturePattern;
import com.mtm2.jtraxx.io.txp.TexturePatternFile;
import com.mtm2.jtraxx.io.txp.TexturePatternFileCodec;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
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

public final class PatternsDialog extends JDialog {
    private static final int PREVIEW_SIZE = 256;

    private final TexturePatternFileCodec codec = new TexturePatternFileCodec();
    private final DefaultListModel<TexturePattern> patternListModel = new DefaultListModel<>();
    private final JList<TexturePattern> patternList = new JList<>(patternListModel);
    private final JLabel previewLabel = new JLabel("No pattern", JLabel.CENTER);
    private final JTextField labelField = new JTextField();
    private final JLabel sizeLabel = new JLabel(" ");
    private final JCheckBox autoloadCheckBox = new JCheckBox("Autoload missing textures");
    private TexturePatternFile patternFile = new TexturePatternFile();
    private TexturePattern clipboard;
    private Path currentPath;
    private boolean changed;
    private final Consumer<TexturePattern> onSelectForPaint;

    public PatternsDialog(java.awt.Frame owner, Path initialPath, Consumer<TexturePattern> onSelectForPaint) {
        super(owner, "Patterns", true);
        this.onSelectForPaint = onSelectForPaint;
        buildUi();
        if (initialPath != null && Files.isRegularFile(initialPath)) {
            loadPatternFile(initialPath);
        } else {
            rebuildPatternList(null);
        }
        setMinimumSize(new Dimension(760, 500));
        pack();
        setLocationRelativeTo(owner);
    }

    public boolean showDialog() {
        setVisible(true);
        return changed;
    }

    public Path currentPath() {
        return currentPath;
    }

    private void buildUi() {
        JPanel content = new JPanel(new BorderLayout(10, 10));
        content.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        patternList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        patternList.setCellRenderer((list, value, index, selected, focus) -> {
            JLabel label = new JLabel(Objects.toString(value.getName(), "<unnamed>"));
            label.setOpaque(true);
            label.setBackground(selected ? list.getSelectionBackground() : list.getBackground());
            label.setForeground(selected ? list.getSelectionForeground() : list.getForeground());
            label.setBorder(BorderFactory.createEmptyBorder(3, 5, 3, 5));
            return label;
        });
        patternList.addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting()) {
                updateSelectionDetails();
            }
        });
        JScrollPane scroll = new JScrollPane(patternList);
        scroll.setPreferredSize(new Dimension(240, 380));
        content.add(scroll, BorderLayout.WEST);

        JPanel center = new JPanel(new BorderLayout(8, 8));
        previewLabel.setOpaque(true);
        previewLabel.setBackground(Color.GRAY);
        previewLabel.setPreferredSize(new Dimension(PREVIEW_SIZE, PREVIEW_SIZE));
        previewLabel.setBorder(BorderFactory.createLineBorder(Color.DARK_GRAY));
        center.add(previewLabel, BorderLayout.CENTER);
        center.add(sizeLabel, BorderLayout.SOUTH);
        content.add(center, BorderLayout.CENTER);

        JPanel right = new JPanel(new BorderLayout(0, 8));
        right.add(buildPropertiesPanel(), BorderLayout.NORTH);
        right.add(buildButtonsPanel(), BorderLayout.SOUTH);
        content.add(right, BorderLayout.EAST);

        setContentPane(content);
    }

    private JPanel buildPropertiesPanel() {
        JPanel panel = new JPanel(new BorderLayout(0, 8));
        JPanel form = new JPanel(new GridLayout(0, 1, 0, 6));
        form.setBorder(BorderFactory.createTitledBorder("Pattern"));
        form.add(new JLabel("Label"));
        form.add(labelField);
        form.add(autoloadCheckBox);
        JButton apply = new JButton("Apply Label");
        apply.addActionListener(event -> applyLabel());
        panel.add(form, BorderLayout.CENTER);
        panel.add(apply, BorderLayout.SOUTH);
        return panel;
    }

    private JPanel buildButtonsPanel() {
        JPanel panel = new JPanel(new GridLayout(0, 1, 0, 6));
        panel.setBorder(BorderFactory.createTitledBorder("Commands"));
        panel.add(button("Open File...", this::chooseAndOpen));
        panel.add(button("Save", this::save));
        panel.add(button("Save As...", this::saveAs));
        panel.add(button("Cut", this::cutPattern));
        panel.add(button("Copy", this::copyPattern));
        panel.add(button("Paste", this::pastePattern));
        panel.add(button("Select For Paint", this::selectForPaint));
        panel.add(button("Close", this::dispose));
        return panel;
    }

    private JButton button(String label, Runnable action) {
        JButton button = new JButton(label);
        button.addActionListener(event -> action.run());
        return button;
    }

    private void chooseAndOpen() {
        JFileChooser chooser = new JFileChooser(currentPath != null ? currentPath.getParent().toFile() : null);
        chooser.setFileFilter(new FileNameExtensionFilter("Traxx pattern files (*.txp)", "txp"));
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            loadPatternFile(chooser.getSelectedFile().toPath());
        }
    }

    private void loadPatternFile(Path path) {
        try {
            patternFile = codec.read(path);
            currentPath = path;
            setTitle(path.getFileName() + " - Patterns");
            rebuildPatternList(null);
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Patterns", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void rebuildPatternList(String selectionName) {
        patternListModel.clear();
        for (TexturePattern pattern : patternFile.getPatterns()) {
            patternListModel.addElement(pattern);
        }
        if (selectionName != null) {
            for (int i = 0; i < patternListModel.size(); i++) {
                if (Objects.equals(patternListModel.get(i).getName(), selectionName)) {
                    patternList.setSelectedIndex(i);
                    return;
                }
            }
        }
        if (!patternListModel.isEmpty()) {
            patternList.setSelectedIndex(0);
        } else {
            updateSelectionDetails();
        }
    }

    private TexturePattern selectedPattern() {
        return patternList.getSelectedValue();
    }

    private void updateSelectionDetails() {
        TexturePattern pattern = selectedPattern();
        if (pattern == null) {
            labelField.setText("");
            autoloadCheckBox.setSelected(false);
            sizeLabel.setText("No pattern selected");
            previewLabel.setIcon(null);
            previewLabel.setText("No pattern");
            return;
        }
        labelField.setText(Objects.toString(pattern.getName(), ""));
        autoloadCheckBox.setSelected(pattern.isAutoload());
        sizeLabel.setText(pattern.getWidth() + "x" + pattern.getHeight()
                + ", " + pattern.getTextureNames().size() + " texture reference(s)");
        previewLabel.setText("");
        previewLabel.setIcon(new ImageIcon(previewImage(pattern)));
    }

    private BufferedImage previewImage(TexturePattern pattern) {
        int width = Math.max(1, pattern.getThumbnailWidth());
        int height = Math.max(1, pattern.getThumbnailHeight());
        BufferedImage source = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        byte[] data = pattern.getThumbnailData();
        int[] palette = pattern.getThumbnailPalette();
        int limit = Math.min(data.length, width * height);
        for (int i = 0; i < limit; i++) {
            int color = palette[Byte.toUnsignedInt(data[i])];
            source.setRGB(i % width, i / width, color);
        }

        BufferedImage scaled = new BufferedImage(PREVIEW_SIZE, PREVIEW_SIZE, BufferedImage.TYPE_INT_ARGB);
        java.awt.Graphics2D g = scaled.createGraphics();
        g.setColor(Color.GRAY);
        g.fillRect(0, 0, PREVIEW_SIZE, PREVIEW_SIZE);
        g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        double scale = Math.min(PREVIEW_SIZE / (double) width, PREVIEW_SIZE / (double) height);
        int drawW = Math.max(1, (int) Math.round(width * scale));
        int drawH = Math.max(1, (int) Math.round(height * scale));
        g.drawImage(source, 0, 0, drawW, drawH, null);
        g.dispose();
        return scaled;
    }

    private void applyLabel() {
        TexturePattern pattern = selectedPattern();
        if (pattern == null) {
            return;
        }
        pattern.setName(labelField.getText().isBlank() ? "Pattern" : labelField.getText().strip());
        pattern.setAutoload(autoloadCheckBox.isSelected());
        changed = true;
        rebuildPatternList(pattern.getName());
    }

    private void save() {
        if (currentPath == null) {
            saveAs();
            return;
        }
        try {
            codec.write(patternFile, currentPath);
            changed = false;
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Save Patterns", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void saveAs() {
        JFileChooser chooser = new JFileChooser(currentPath != null ? currentPath.getParent().toFile() : null);
        chooser.setFileFilter(new FileNameExtensionFilter("Traxx pattern files (*.txp)", "txp"));
        if (currentPath != null) {
            chooser.setSelectedFile(currentPath.toFile());
        }
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        currentPath = chooser.getSelectedFile().toPath();
        save();
        setTitle(currentPath.getFileName() + " - Patterns");
    }

    private void cutPattern() {
        TexturePattern pattern = selectedPattern();
        if (pattern == null) {
            return;
        }
        clipboard = pattern.copy();
        patternFile.getPatterns().remove(pattern);
        changed = true;
        rebuildPatternList(null);
    }

    private void copyPattern() {
        TexturePattern pattern = selectedPattern();
        if (pattern != null) {
            clipboard = pattern.copy();
        }
    }

    private void pastePattern() {
        if (clipboard == null) {
            return;
        }
        TexturePattern pasted = clipboard.copy();
        pasted.setName(uniqueName(pasted.getName()));
        patternFile.getPatterns().add(pasted);
        changed = true;
        rebuildPatternList(pasted.getName());
    }

    private void selectForPaint() {
        TexturePattern pattern = selectedPattern();
        if (pattern == null) {
            return;
        }
        if (onSelectForPaint != null) {
            onSelectForPaint.accept(pattern);
            dispose();
        }
    }

    private String uniqueName(String baseName) {
        String base = baseName == null || baseName.isBlank() ? "Pattern" : baseName;
        String candidate = base;
        int suffix = 2;
        while (containsName(candidate)) {
            candidate = base + " " + suffix;
            suffix++;
        }
        return candidate;
    }

    private boolean containsName(String name) {
        for (TexturePattern pattern : patternFile.getPatterns()) {
            if (Objects.equals(pattern.getName(), name)) {
                return true;
            }
        }
        return false;
    }
}



