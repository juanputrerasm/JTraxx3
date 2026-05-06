package com.mtm2.jtraxx.ui.dialog;

import com.mtm2.jtraxx.ui.panel.UiImageSupport;

import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackDocument.TrackOrigin;
import com.mtm2.jtraxx.domain.track.TrackModel;
import com.mtm2.jtraxx.domain.track.TrackDocument.TrackType;
import com.mtm2.jtraxx.ui.TrackRaceTypeUi;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;
import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JSpinner;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.filechooser.FileNameExtensionFilter;

public final class TrackComponentsDialog extends JDialog {
    private static final String NO_BACKDROP = "<none>";
    private static final int SMALL_WIDTH = 32;
    private static final int SMALL_HEIGHT = 24;
    private static final int LARGE_WIDTH = 257;
    private static final int LARGE_HEIGHT = 210;

    private final TrackDocument document;
    private final JTextField trackNameField = new JTextField();
    private final JTextField commentField = new JTextField();
    private final JTextField paletteField = new JTextField();
    private final JSpinner waterLevelSpinner = new JSpinner(new SpinnerNumberModel(0, 0, 255, 1));
    private final JSpinner soundThemeSpinner = new JSpinner(new SpinnerNumberModel(0, 0, 9999, 1));
    private final JComboBox<String> backdropCombo;
    private final JLabel cprRaceTypeLabel = new JLabel("CPR Racetrack");
    private final JPanel typeRadiosPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
    private final JRadioButton unknownButton = new JRadioButton(TrackRaceTypeUi.label(TrackType.UNKNOWN));
    private final JRadioButton dragButton = new JRadioButton(TrackRaceTypeUi.label(TrackType.DRAG));
    private final JRadioButton circuitButton = new JRadioButton(TrackRaceTypeUi.label(TrackType.CIRCUIT));
    private final JRadioButton rallyButton = new JRadioButton(TrackRaceTypeUi.label(TrackType.RALLY));
    private final JRadioButton rumbleButton = new JRadioButton(TrackRaceTypeUi.label(TrackType.RUMBLE));
    private final ButtonGroup typeButtonGroup = new ButtonGroup();
    private final JLabel smallPreviewLabel = new JLabel("No image", JLabel.CENTER);
    private final JLabel largePreviewLabel = new JLabel("No image", JLabel.CENTER);
    private final JLabel musicStatusLabel = new JLabel();
    private byte[] smallBitmap;
    private byte[] largeBitmap;
    private boolean accepted;

    public TrackComponentsDialog(Frame owner, TrackDocument document, BufferedImage appIcon) {
        super(owner, "Track Components", true);
        this.document = document;
        if (appIcon != null) {
            setIconImage(appIcon);
        }
        this.backdropCombo = new JComboBox<>(collectBackdropNames(document));
        typeButtonGroup.add(unknownButton);
        typeButtonGroup.add(dragButton);
        typeButtonGroup.add(circuitButton);
        typeButtonGroup.add(rallyButton);
        typeButtonGroup.add(rumbleButton);
        typeRadiosPanel.add(unknownButton);
        typeRadiosPanel.add(dragButton);
        typeRadiosPanel.add(circuitButton);
        typeRadiosPanel.add(rallyButton);
        typeRadiosPanel.add(rumbleButton);
        buildUi();
        loadFromDocument();
        pack();
        setResizable(false);
        setLocationRelativeTo(owner);
    }

    public boolean showDialog() {
        setVisible(true);
        return accepted;
    }

    private void buildUi() {
        JPanel content = new JPanel(new BorderLayout(10, 10));
        content.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        content.add(buildFieldsPanel(), BorderLayout.NORTH);
        content.add(buildBitmapPanel(), BorderLayout.CENTER);
        content.add(buildOptionsPanel(), BorderLayout.SOUTH);
        setContentPane(content);
    }

    private JPanel buildFieldsPanel() {
        JPanel panel = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(0, 0, 6, 6);
        gbc.anchor = GridBagConstraints.WEST;
        gbc.fill = GridBagConstraints.HORIZONTAL;

        gbc.gridx = 0;
        gbc.gridy = 0;
        panel.add(new JLabel("Track Name"), gbc);
        gbc.gridx = 1;
        gbc.weightx = 1.0;
        panel.add(trackNameField, gbc);

        gbc.gridx = 0;
        gbc.gridy = 1;
        gbc.weightx = 0.0;
        panel.add(new JLabel("Comment"), gbc);
        gbc.gridx = 1;
        gbc.weightx = 1.0;
        panel.add(commentField, gbc);
        return panel;
    }

    private JPanel buildBitmapPanel() {
        JPanel panel = new JPanel(new BorderLayout(10, 0));
        panel.add(buildPreviewColumn("Icon Bitmap (32x24)", smallPreviewLabel, SMALL_WIDTH, SMALL_HEIGHT, null), BorderLayout.WEST);

        JButton browseButton = new JButton("Browse Bitmap (257x210)");
        browseButton.addActionListener(event -> chooseBitmap());
        JPanel right = new JPanel();
        right.setLayout(new BoxLayout(right, BoxLayout.Y_AXIS));
        browseButton.setAlignmentX(Component.LEFT_ALIGNMENT);
        right.add(browseButton);
        right.add(Box.createVerticalStrut(6));
        JPanel largePanel = buildPreviewColumn(null, largePreviewLabel, LARGE_WIDTH, LARGE_HEIGHT, "No image");
        largePanel.setAlignmentX(Component.LEFT_ALIGNMENT);
        right.add(largePanel);
        panel.add(right, BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildPreviewColumn(String title, JLabel label, int width, int height, String emptyText) {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        if (title != null) {
            JLabel titleLabel = new JLabel(title);
            titleLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
            panel.add(titleLabel);
            panel.add(Box.createVerticalStrut(6));
        }
        label.setHorizontalAlignment(JLabel.CENTER);
        label.setVerticalAlignment(JLabel.CENTER);
        label.setPreferredSize(new Dimension(width, height));
        label.setMinimumSize(new Dimension(width, height));
        label.setMaximumSize(new Dimension(width, height));
        label.setOpaque(true);
        label.setBackground(Color.WHITE);
        label.setBorder(BorderFactory.createLineBorder(Color.GRAY));
        label.setAlignmentX(Component.CENTER_ALIGNMENT);
        label.setText(emptyText != null ? emptyText : "No image");
        panel.add(label);
        return panel;
    }

    private JPanel buildOptionsPanel() {
        JPanel panel = new JPanel(new BorderLayout(0, 10));
        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(0, 0, 6, 6);
        gbc.anchor = GridBagConstraints.WEST;
        gbc.fill = GridBagConstraints.HORIZONTAL;

        gbc.gridx = 0;
        gbc.gridy = 0;
        form.add(new JLabel("Backdrop"), gbc);
        gbc.gridx = 1;
        gbc.weightx = 1.0;
        backdropCombo.setEditable(false);
        form.add(backdropCombo, gbc);

        gbc.gridx = 2;
        gbc.weightx = 0.0;
        form.add(new JLabel("Type"), gbc);
        gbc.gridx = 3;
        form.add(buildTypePanel(), gbc);

        gbc.gridx = 0;
        gbc.gridy = 1;
        form.add(new JLabel("Sound Theme"), gbc);
        gbc.gridx = 1;
        soundThemeSpinner.setToolTipText("Ambient sound slot");
        form.add(soundThemeSpinner, gbc);

        gbc.gridx = 2;
        form.add(new JLabel("Color Palette"), gbc);
        gbc.gridx = 3;
        form.add(paletteField, gbc);

        gbc.gridx = 0;
        gbc.gridy = 2;
        form.add(new JLabel("Water Level"), gbc);
        gbc.gridx = 1;
        form.add(waterLevelSpinner, gbc);

        gbc.gridx = 2;
        form.add(new JLabel("Music"), gbc);
        gbc.gridx = 3;
        form.add(musicStatusLabel, gbc);

        panel.add(form, BorderLayout.CENTER);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        JButton okButton = new JButton("OK");
        okButton.setEnabled(false);
        okButton.setToolTipText("Saving track components is not enabled in this build.");
        okButton.addActionListener(event -> applyAndClose());
        JButton cancelButton = new JButton("Close");
        cancelButton.addActionListener(event -> dispose());
        buttons.add(okButton);
        buttons.add(cancelButton);
        panel.add(buttons, BorderLayout.SOUTH);
        return panel;
    }

    private JPanel buildTypePanel() {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        panel.add(cprRaceTypeLabel);
        panel.add(typeRadiosPanel);
        return panel;
    }

    private void loadFromDocument() {
        trackNameField.setText(Objects.toString(document.getTrackName(), ""));
        commentField.setText(Objects.toString(document.getComment(), ""));
        paletteField.setText(Objects.toString(document.getPalette().getName(), ""));
        waterLevelSpinner.setValue(document.getWaterLevel());
        soundThemeSpinner.setValue(document.getAmbientSound());
        smallBitmap = document.getSmallBitmap();
        largeBitmap = document.getLargeBitmap();
        updatePreview(smallPreviewLabel, smallBitmap, SMALL_WIDTH, SMALL_HEIGHT);
        updatePreview(largePreviewLabel, largeBitmap, LARGE_WIDTH, LARGE_HEIGHT);
        musicStatusLabel.setText(document.getMusicData() != null && document.getMusicData().length > 0 ? "Embedded" : "None");
        String backdropName = document.getBackdrop() != null ? document.getBackdrop().getName() : NO_BACKDROP;
        backdropCombo.setSelectedItem(backdropName != null ? backdropName : NO_BACKDROP);
        TrackOrigin origin = document.getTrackOrigin();
        boolean cpr = origin == TrackOrigin.CPR;
        cprRaceTypeLabel.setVisible(cpr);
        typeRadiosPanel.setVisible(!cpr);
        if (!cpr) {
            boolean mtm1 = origin == TrackOrigin.MTM1;
            rumbleButton.setVisible(!mtm1 || document.getTrackType() == TrackType.RUMBLE);
            switch (document.getTrackType()) {
                case UNKNOWN -> unknownButton.setSelected(true);
                case DRAG -> dragButton.setSelected(true);
                case CIRCUIT -> circuitButton.setSelected(true);
                case RALLY -> rallyButton.setSelected(true);
                case RUMBLE -> rumbleButton.setSelected(true);
            }
        }
    }

    private void chooseBitmap() {
        JFileChooser chooser = new JFileChooser();
        chooser.setFileFilter(new FileNameExtensionFilter("Image files", "bmp", "png", "jpg", "jpeg", "gif", "webp"));
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        File selectedFile = chooser.getSelectedFile();
        try {
            BufferedImage source = ImageIO.read(selectedFile);
            if (source == null) {
                throw new IllegalArgumentException("Unsupported image format");
            }
            BufferedImage largeCanvas = UiImageSupport.fitToCanvas(source, LARGE_WIDTH, LARGE_HEIGHT, Color.BLACK);
            BufferedImage smallCanvas = UiImageSupport.fitToCanvas(source, SMALL_WIDTH, SMALL_HEIGHT, Color.BLACK);
            largeBitmap = UiImageSupport.encodePng(largeCanvas);
            smallBitmap = UiImageSupport.encodePng(smallCanvas);
            updatePreview(largePreviewLabel, largeBitmap, LARGE_WIDTH, LARGE_HEIGHT);
            updatePreview(smallPreviewLabel, smallBitmap, SMALL_WIDTH, SMALL_HEIGHT);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Failed to load image:\n" + ex.getMessage(), "Track Components", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void updatePreview(JLabel label, byte[] imageData, int width, int height) {
        BufferedImage image = UiImageSupport.decodeImage(imageData);
        label.setIcon(UiImageSupport.scaledIcon(image, width, height));
        label.setText(image == null ? "No image" : "");
    }

    private void applyAndClose() {
        String trackName = trackNameField.getText().trim();
        document.setTrackName(trackName.isEmpty() ? "new track" : trackName);
        document.setComment(commentField.getText().trim());
        document.getPalette().setName(blankToNull(paletteField.getText()));
        document.setWaterLevel(((Number) waterLevelSpinner.getValue()).intValue());
        document.setAmbientSound(((Number) soundThemeSpinner.getValue()).intValue());
        document.setSmallBitmap(smallBitmap);
        document.setLargeBitmap(largeBitmap);
        if (document.getTrackOrigin() != TrackOrigin.CPR) {
            document.setTrackType(selectedType());
        }

        TrackModel previousBackdrop = document.getBackdrop();
        if (previousBackdrop != null) {
            previousBackdrop.setBackdrop(false);
        }
        String backdropName = Objects.toString(backdropCombo.getSelectedItem(), NO_BACKDROP);
        if (NO_BACKDROP.equals(backdropName)) {
            document.setBackdrop(null);
        } else {
            TrackModel backdrop = findModelByName(backdropName);
            if (backdrop != null) {
                backdrop.setBackdrop(true);
                document.setBackdrop(backdrop);
            }
        }

        accepted = true;
        dispose();
    }

    private TrackType selectedType() {
        if (unknownButton.isSelected()) {
            return TrackType.UNKNOWN;
        }
        if (dragButton.isSelected()) {
            return TrackType.DRAG;
        }
        if (rallyButton.isSelected()) {
            return TrackType.RALLY;
        }
        if (rumbleButton.isSelected()) {
            return TrackType.RUMBLE;
        }
        return TrackType.CIRCUIT;
    }

    private TrackModel findModelByName(String name) {
        if (document.getBackdrop() != null && name.equalsIgnoreCase(Objects.toString(document.getBackdrop().getName(), ""))) {
            return document.getBackdrop();
        }
        for (TrackModel model : document.getModels()) {
            if (name.equalsIgnoreCase(Objects.toString(model.getName(), ""))) {
                return model;
            }
        }
        return null;
    }

    private static String[] collectBackdropNames(TrackDocument document) {
        Set<String> names = new LinkedHashSet<>();
        names.add(NO_BACKDROP);
        if (document.getBackdrop() != null && document.getBackdrop().getName() != null && !document.getBackdrop().getName().isBlank()) {
            names.add(document.getBackdrop().getName());
        }
        for (TrackModel model : document.getModels()) {
            if (model.getName() != null && !model.getName().isBlank()) {
                names.add(model.getName());
            }
        }
        return names.toArray(String[]::new);
    }

    private static String blankToNull(String value) {
        String trimmed = value != null ? value.trim() : "";
        return trimmed.isEmpty() ? null : trimmed;
    }
}




