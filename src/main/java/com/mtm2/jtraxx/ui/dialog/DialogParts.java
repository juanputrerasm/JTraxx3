package com.mtm2.jtraxx.ui.dialog;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.border.TitledBorder;
import javax.swing.filechooser.FileNameExtensionFilter;

/** What the dialogs share: rows of a form, OK and Cancel, and choosing a file. */
final class DialogParts {
    private DialogParts() {
    }

    /** A form of label and field pairs. */
    static final class Form extends JPanel {
        private int row;

        Form(String title) {
            super(new GridBagLayout());
            if (title != null) {
                setBorder(BorderFactory.createTitledBorder(title));
            }
        }

        /** Adds a line; a string becomes a label, and the last item takes the room that is left. */
        Form row(Object... items) {
            GridBagConstraints at = new GridBagConstraints();
            at.gridy = row++;
            at.insets = new Insets(2, 3, 2, 3);
            at.fill = GridBagConstraints.HORIZONTAL;
            for (int i = 0; i < items.length; i++) {
                at.gridx = i;
                boolean last = i == items.length - 1;
                at.gridwidth = last ? GridBagConstraints.REMAINDER : 1;
                at.weightx = last ? 1 : 0;
                add(items[i] instanceof Component part ? part : new JLabel(items[i].toString()), at);
            }
            return this;
        }
    }

    static JPanel line(Component... parts) {
        JPanel line = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        for (Component part : parts) {
            line.add(part);
        }
        return line;
    }

    /** Frames a filled panel, which gets at least as wide as its title. */
    static void titled(JPanel panel, String title) {
        TitledBorder border = BorderFactory.createTitledBorder(title);
        panel.setBorder(border);
        Dimension size = panel.getPreferredSize();
        size.width = Math.max(size.width, border.getMinimumSize(panel).width + 12);
        panel.setPreferredSize(size);
    }

    static JButton button(String text, String hint, Runnable action) {
        JButton button = new JButton(text);
        button.setToolTipText(hint);
        button.setMargin(new Insets(1, 6, 1, 6));
        button.addActionListener(event -> action.run());
        return button;
    }

    /** Puts a dialog together: its content, more buttons at the left, OK and Cancel. Escape cancels. */
    static void finish(JDialog dialog, Component content, Runnable accept, boolean canAccept, JButton... others) {
        JButton ok = button("OK", null, accept);
        ok.setEnabled(canAccept);
        JButton cancel = button("Cancel", null, dialog::dispose);
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        right.add(ok);
        right.add(cancel);
        show(dialog, content, ok, right, others);
    }

    /** Puts together a dialog that only tells something. */
    static void finish(JDialog dialog, Component content) {
        JButton ok = button("OK", null, dialog::dispose);
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        right.add(ok);
        show(dialog, content, ok, right);
    }

    private static void show(JDialog dialog, Component content, JButton ok, JPanel right, JButton... others) {
        JPanel buttons = new JPanel(new BorderLayout());
        buttons.add(line(others), BorderLayout.WEST);
        buttons.add(right, BorderLayout.EAST);

        JPanel all = new JPanel(new BorderLayout(8, 8));
        all.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        all.add(content, BorderLayout.CENTER);
        all.add(buttons, BorderLayout.SOUTH);
        dialog.setContentPane(all);
        dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        dialog.getRootPane().setDefaultButton(ok);
        closeOnEscape(dialog);
        dialog.pack();
        dialog.setResizable(false);
        dialog.setLocationRelativeTo(dialog.getOwner());
    }

    static void closeOnEscape(JDialog dialog) {
        dialog.getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("ESCAPE"), "close");
        dialog.getRootPane().getActionMap().put("close", new AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent event) {
                dialog.dispose();
            }
        });
    }

    static JFileChooser chooser(Path folder, String title, String description, String... extensions) {
        JFileChooser chooser =
                new JFileChooser(folder != null && Files.isDirectory(folder) ? folder.toFile() : null);
        chooser.setDialogTitle(title);
        chooser.setFileFilter(new FileNameExtensionFilter(description, extensions));
        return chooser;
    }

    /** @return the chosen file, or null */
    static Path open(Component parent, Path folder, String title, String description, String... extensions) {
        JFileChooser chooser = chooser(folder, title, description, extensions);
        return chooser.showOpenDialog(parent) == JFileChooser.APPROVE_OPTION
                ? chooser.getSelectedFile().toPath() : null;
    }

    /** Asks where to save, adds the extension when there is none and asks before replacing a file. */
    static Path save(Component parent, Path folder, String title, String description, String extension) {
        JFileChooser chooser = chooser(folder, title, description, extension);
        if (chooser.showSaveDialog(parent) != JFileChooser.APPROVE_OPTION) {
            return null;
        }
        Path file = chooser.getSelectedFile().toPath();
        String name = file.getFileName().toString();
        if (!name.toLowerCase(Locale.ROOT).endsWith("." + extension)) {
            file = file.resolveSibling(name + "." + extension);
        }
        return !Files.exists(file) || JOptionPane.showConfirmDialog(parent, file.getFileName() + " exists. Replace it?",
                title, JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION ? file : null;
    }

    static void complain(Component parent, String title, String message) {
        JOptionPane.showMessageDialog(parent, message, title, JOptionPane.WARNING_MESSAGE);
    }
}
