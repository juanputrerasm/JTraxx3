package com.mtm2.jtraxx.ui.dialog;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.nio.file.Path;
import java.nio.file.Paths;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.WindowConstants;
import javax.swing.filechooser.FileNameExtensionFilter;

/**
 * Chooses a SIT track file and optionally converts its origin to MTM2 on load.
 * Equivalent to C++ CCloneTrackDlg.
 */
public final class CloneTrackDialog extends JDialog {
    private final JTextField sitPathField = new JTextField(30);
    private final JCheckBox convertCheckBox = new JCheckBox("Convert to MTM2");
    private Path selectedPath;

    public CloneTrackDialog(Frame owner, Path initialFolder) {
        super(owner, "Clone SIT Track", true);
        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        buildUi(initialFolder);
        pack();
        setResizable(false);
        setLocationRelativeTo(owner);
    }

    /** Returns the SIT path chosen, or {@code null} if cancelled. */
    public Path selectedPath() {
        return selectedPath;
    }

    public boolean convertToMtm2() {
        return convertCheckBox.isSelected();
    }

    private void buildUi(Path initialFolder) {
        JPanel content = new JPanel(new BorderLayout(8, 8));
        content.setBorder(BorderFactory.createEmptyBorder(12, 12, 8, 12));

        JPanel center = new JPanel();
        center.setLayout(new BoxLayout(center, BoxLayout.Y_AXIS));

        JPanel pathRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        sitPathField.setEditable(false);
        pathRow.add(new JLabel("SIT file:"));
        pathRow.add(sitPathField);
        JButton browseButton = new JButton("Browse...");
        browseButton.addActionListener(e -> browseSitFile(initialFolder));
        pathRow.add(browseButton);
        center.add(pathRow);
        center.add(convertCheckBox);

        content.add(center, BorderLayout.CENTER);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        JButton ok = new JButton("OK");
        ok.addActionListener(e -> {
            String text = sitPathField.getText().trim();
            if (text.isEmpty()) {
                return;
            }
            selectedPath = Paths.get(text);
            dispose();
        });
        JButton cancel = new JButton("Cancel");
        cancel.addActionListener(e -> dispose());
        buttons.add(ok);
        buttons.add(cancel);
        content.add(buttons, BorderLayout.SOUTH);

        getRootPane().setDefaultButton(ok);
        setContentPane(content);
    }

    private void browseSitFile(Path initialFolder) {
        JFileChooser chooser = new JFileChooser(
                initialFolder != null ? initialFolder.toFile() : null);
        chooser.setFileFilter(new FileNameExtensionFilter("SIT track files (*.sit)", "sit"));
        chooser.setDialogTitle("Select SIT track file");
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            sitPathField.setText(chooser.getSelectedFile().getAbsolutePath());
        }
    }
}
