package com.mtm2.jtraxx.ui.dialog;

import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackTexture;
import com.mtm2.jtraxx.domain.track.TrackTextureTransition;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.Graphics;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultComboBoxModel;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSlider;
import javax.swing.JSpinner;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SpinnerNumberModel;
import javax.swing.WindowConstants;

public final class TextureTransitionDialog extends JDialog {

    private final TrackDocument document;
    private final boolean editable;

    private final DefaultListModel<String> transitionListModel = new DefaultListModel<>();
    private final JList<String> transitionList = new JList<>(transitionListModel);
    private final JTextField nameField = new JTextField(12);
    private final JComboBox<String>[] gridCombos;
    private final JComboBox<String> baseCombo;
    private final JSlider thresholdSlider = new JSlider(0, 255, 127);
    private final JLabel thresholdLabel = new JLabel("127");
    private final JCheckBox invertCheck = new JCheckBox("Invert");
    private final JCheckBox fillToMaxCheck = new JCheckBox("Fill to Max", true);
    private final JCheckBox fillToMinCheck = new JCheckBox("Fill to Min", true);
    private final JSpinner minAltSpinner = new JSpinner(new SpinnerNumberModel(0, 0, 255, 1));
    private final JSpinner maxAltSpinner = new JSpinner(new SpinnerNumberModel(255, 0, 255, 1));
    private final JPanel gridPreview;

    private boolean loading;

    @SuppressWarnings("unchecked")
    public TextureTransitionDialog(Frame owner, TrackDocument document) {
        this(owner, document, true);
    }

    public TextureTransitionDialog(Frame owner, TrackDocument document, boolean editable) {
        super(owner, "Texture Transitions", false);
        this.document = document;
        this.editable = editable;

        gridCombos = new JComboBox[9];
        for (int i = 0; i < 9; i++) {
            gridCombos[i] = new JComboBox<>();
        }
        baseCombo = new JComboBox<>();
        gridPreview = buildGridPreview();

        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        buildUi();
        populateTextureNames();
        refreshTransitionList();
        if (!document.getTextureTransitions().isEmpty()) {
            transitionList.setSelectedIndex(0);
            loadTransition(document.getTextureTransitions().get(0));
        }
        pack();
        setResizable(false);
        setLocationRelativeTo(owner);
    }

    private void buildUi() {
        JPanel left = buildListPanel();
        JPanel right = buildEditorPanel();

        JPanel content = new JPanel(new BorderLayout(8, 8));
        content.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        content.add(left, BorderLayout.WEST);
        content.add(right, BorderLayout.CENTER);
        setContentPane(content);
    }

    private JPanel buildListPanel() {
        transitionList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        transitionList.setPreferredSize(new Dimension(130, 200));
        transitionList.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) onTransitionSelected();
        });

        JButton newBtn = new JButton("New");
        JButton deleteBtn = new JButton("Delete");
        newBtn.addActionListener(e -> newTransition());
        deleteBtn.addActionListener(e -> deleteTransition());
        newBtn.setEnabled(editable);
        deleteBtn.setEnabled(editable);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        buttons.add(newBtn);
        buttons.add(deleteBtn);

        JPanel panel = new JPanel(new BorderLayout(4, 4));
        panel.setBorder(BorderFactory.createTitledBorder("Transitions"));
        panel.add(new JScrollPane(transitionList), BorderLayout.CENTER);
        panel.add(buttons, BorderLayout.SOUTH);
        return panel;
    }

    private JPanel buildEditorPanel() {
        JPanel nameRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        nameRow.add(new JLabel("Name:"));
        nameRow.add(nameField);

        JPanel gridSection = buildGridSection();
        JPanel baseSection = buildBaseSection();
        JPanel thresholdSection = buildThresholdSection();
        JPanel flagsSection = buildFlagsSection();
        JPanel applyRow = buildApplyRow();

        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.add(nameRow);
        panel.add(Box.createVerticalStrut(6));
        panel.add(gridSection);
        panel.add(Box.createVerticalStrut(4));
        panel.add(baseSection);
        panel.add(Box.createVerticalStrut(4));
        panel.add(thresholdSection);
        panel.add(Box.createVerticalStrut(4));
        panel.add(flagsSection);
        panel.add(Box.createVerticalStrut(8));
        panel.add(applyRow);
        return panel;
    }

    private JPanel buildGridSection() {
        JPanel grid = new JPanel(new GridLayout(3, 3, 2, 2));
        for (JComboBox<String> combo : gridCombos) {
            combo.setPreferredSize(new Dimension(120, combo.getPreferredSize().height));
            combo.addActionListener(e -> repaintGridPreview());
            grid.add(combo);
        }

        JPanel preview = new JPanel(new BorderLayout(4, 0));
        preview.add(new JLabel("Grid:"), BorderLayout.NORTH);
        preview.add(grid, BorderLayout.CENTER);
        preview.add(gridPreview, BorderLayout.EAST);
        return preview;
    }

    private JPanel buildGridPreview() {
        return new JPanel() {
            {
                setPreferredSize(new Dimension(60, 60));
                setBorder(BorderFactory.createLineBorder(Color.GRAY));
            }

            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                int w = getWidth() / 3;
                int h = getHeight() / 3;
                for (int row = 0; row < 3; row++) {
                    for (int col = 0; col < 3; col++) {
                        int idx = row * 3 + col;
                        String name = (String) gridCombos[idx].getSelectedItem();
                        Color c = texturePreviewColor(name);
                        g.setColor(c);
                        g.fillRect(col * w, row * h, w, h);
                    }
                }
                g.setColor(Color.GRAY);
                g.drawLine(w, 0, w, getHeight());
                g.drawLine(2 * w, 0, 2 * w, getHeight());
                g.drawLine(0, h, getWidth(), h);
                g.drawLine(0, 2 * h, getWidth(), 2 * h);
            }
        };
    }

    private Color texturePreviewColor(String textureName) {
        if (textureName == null || textureName.isEmpty()) return Color.DARK_GRAY;
        byte[] actData = document.getPalette().getActData();
        if (actData == null || actData.length < 3) return Color.GRAY;
        for (TrackTexture tex : document.getTextures()) {
            if (textureName.equals(tex.getName()) && tex.getData() != null && tex.getData().length > 0) {
                int idx = Byte.toUnsignedInt(tex.getData()[0]);
                int off = idx * 3;
                if (off + 2 < actData.length) {
                    return new Color(
                            Byte.toUnsignedInt(actData[off]),
                            Byte.toUnsignedInt(actData[off + 1]),
                            Byte.toUnsignedInt(actData[off + 2]));
                }
            }
        }
        return Color.GRAY;
    }

    private JPanel buildBaseSection() {
        baseCombo.addActionListener(e -> { /* no extra action needed */ });
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        panel.add(new JLabel("Base texture:"));
        panel.add(baseCombo);
        return panel;
    }

    private JPanel buildThresholdSection() {
        thresholdSlider.addChangeListener(e -> thresholdLabel.setText(String.valueOf(thresholdSlider.getValue())));
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        panel.add(new JLabel("Threshold:"));
        panel.add(thresholdSlider);
        panel.add(thresholdLabel);
        return panel;
    }

    private JPanel buildFlagsSection() {
        JPanel flags = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        flags.add(invertCheck);
        flags.add(fillToMaxCheck);
        flags.add(fillToMinCheck);

        JPanel alts = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        alts.add(new JLabel("Min Alt:"));
        alts.add(minAltSpinner);
        alts.add(new JLabel("Max Alt:"));
        alts.add(maxAltSpinner);

        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.add(flags);
        panel.add(Box.createVerticalStrut(2));
        panel.add(alts);
        return panel;
    }

    private JPanel buildApplyRow() {
        JButton save = new JButton("Save");
        JButton apply = new JButton("Apply to Terrain");
        JButton close = new JButton("Close");

        save.addActionListener(e -> saveCurrentTransition());
        apply.addActionListener(e -> JOptionPane.showMessageDialog(this,
                "Apply to Terrain will be implemented in a future update.",
                "Texture Transitions", JOptionPane.INFORMATION_MESSAGE));
        close.addActionListener(e -> dispose());
        save.setEnabled(editable);
        apply.setEnabled(editable);

        JPanel panel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        panel.add(save);
        panel.add(apply);
        panel.add(close);
        return panel;
    }

    private void populateTextureNames() {
        List<String> names = textureNames();
        for (JComboBox<String> combo : gridCombos) {
            populateCombo(combo, names, true);
        }
        populateCombo(baseCombo, names, true);
    }

    private List<String> textureNames() {
        List<String> names = new ArrayList<>();
        for (TrackTexture tex : document.getTextures()) {
            if (!tex.isModelTexture()) names.add(tex.getName());
        }
        return names;
    }

    private static void populateCombo(JComboBox<String> combo, List<String> names, boolean withBlank) {
        DefaultComboBoxModel<String> model = new DefaultComboBoxModel<>();
        if (withBlank) model.addElement("");
        for (String name : names) model.addElement(name);
        combo.setModel(model);
    }

    private void refreshTransitionList() {
        transitionListModel.clear();
        for (TrackTextureTransition t : document.getTextureTransitions()) {
            transitionListModel.addElement(t.getName());
        }
    }

    private void onTransitionSelected() {
        int idx = transitionList.getSelectedIndex();
        if (idx >= 0 && idx < document.getTextureTransitions().size()) {
            loadTransition(document.getTextureTransitions().get(idx));
        }
    }

    private void loadTransition(TrackTextureTransition t) {
        loading = true;
        nameField.setText(t.getName());
        List<String> names = textureNames();
        for (int i = 0; i < 9; i++) {
            int texIdx = t.getGrid()[i];
            String name = (texIdx >= 0 && texIdx < names.size()) ? names.get(texIdx) : "";
            gridCombos[i].setSelectedItem(name);
        }
        int baseIdx = t.getBase();
        String baseName = (baseIdx >= 0 && baseIdx < names.size()) ? names.get(baseIdx) : "";
        baseCombo.setSelectedItem(baseName);
        thresholdSlider.setValue(t.getThreshold());
        thresholdLabel.setText(String.valueOf(t.getThreshold()));
        invertCheck.setSelected(t.isInvert());
        fillToMaxCheck.setSelected(t.isFillToMax());
        fillToMinCheck.setSelected(t.isFillToMin());
        minAltSpinner.setValue(t.getMinAlt());
        maxAltSpinner.setValue(t.getMaxAlt());
        loading = false;
        repaintGridPreview();
    }

    private void saveCurrentTransition() {
        int idx = transitionList.getSelectedIndex();
        TrackTextureTransition t;
        if (idx >= 0 && idx < document.getTextureTransitions().size()) {
            t = document.getTextureTransitions().get(idx);
        } else {
            t = new TrackTextureTransition();
            document.getTextureTransitions().add(t);
        }
        String name = nameField.getText().trim();
        if (name.isEmpty()) name = "Transition";
        t.setName(name);
        List<String> names = textureNames();
        for (int i = 0; i < 9; i++) {
            String sel = (String) gridCombos[i].getSelectedItem();
            t.getGrid()[i] = sel == null || sel.isEmpty() ? -1 : names.indexOf(sel);
        }
        String baseSel = (String) baseCombo.getSelectedItem();
        t.setBase(baseSel == null || baseSel.isEmpty() ? -1 : names.indexOf(baseSel));
        t.setThreshold(thresholdSlider.getValue());
        t.setInvert(invertCheck.isSelected());
        t.setFillToMax(fillToMaxCheck.isSelected());
        t.setFillToMin(fillToMinCheck.isSelected());
        t.setMinAlt(((Number) minAltSpinner.getValue()).intValue());
        t.setMaxAlt(((Number) maxAltSpinner.getValue()).intValue());
        refreshTransitionList();
        int newIdx = document.getTextureTransitions().indexOf(t);
        transitionList.setSelectedIndex(newIdx);
    }

    private void newTransition() {
        TrackTextureTransition t = new TrackTextureTransition();
        String base = "Transition";
        int n = 2;
        String candidate = base;
        outer:
        while (true) {
            for (TrackTextureTransition existing : document.getTextureTransitions()) {
                if (existing.getName().equalsIgnoreCase(candidate)) {
                    candidate = base + " " + n++;
                    continue outer;
                }
            }
            break;
        }
        t.setName(candidate);
        document.getTextureTransitions().add(t);
        refreshTransitionList();
        transitionList.setSelectedIndex(document.getTextureTransitions().size() - 1);
        loadTransition(t);
    }

    private void deleteTransition() {
        int idx = transitionList.getSelectedIndex();
        if (idx < 0 || idx >= document.getTextureTransitions().size()) return;
        document.getTextureTransitions().remove(idx);
        refreshTransitionList();
        if (!document.getTextureTransitions().isEmpty()) {
            transitionList.setSelectedIndex(Math.min(idx, document.getTextureTransitions().size() - 1));
        }
    }

    private void repaintGridPreview() {
        if (!loading) gridPreview.repaint();
    }

    @SuppressWarnings("unused")
    private static String normalize(String s) {
        return s == null ? "" : s.trim().toUpperCase(Locale.ROOT);
    }
}
