package com.mtm2.jtraxx.ui.dialog;

import com.mtm2.jtraxx.io.stock.StockAssets;
import com.mtm2.jtraxx.io.txp.TexturePattern;
import com.mtm2.jtraxx.io.txp.TexturePatternFile;
import com.mtm2.jtraxx.io.txp.TexturePatternFileCodec;
import com.mtm2.jtraxx.ui.panel.TexturePictures;
import com.mtm2.jtraxx.ui.viewport.EditorHost;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Frame;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.ListSelectionModel;

/**
 * Texture patterns of a {@code .txp} file, which belongs to the user and not to the track. As in Traxx, each change is
 * written to the file at once.
 */
public final class PatternsWindow extends TrackWindow {
    private static final int MAX_PATTERNS = 256;
    private static final int NAME_LENGTH = 39;
    private static final int PREVIEW = 200;

    private final EditorHost host;
    private final Function<String, TexturePattern> build;
    private final Consumer<Path> opened;
    private final TexturePatternFileCodec codec = new TexturePatternFileCodec();
    private final DefaultListModel<TexturePattern> names = new DefaultListModel<>();
    private final JList<TexturePattern> list = new JList<>(names);
    private final Preview preview = new Preview();
    private final JLabel size = new JLabel(" ");
    private final JCheckBox autoload = new JCheckBox("Always load textures");
    private final JButton use;
    private final JButton rename = DialogParts.button("Rename...", null, this::rename);
    private final JButton delete = DialogParts.button("Delete", null, this::delete);
    private final JButton create;
    private Path path;
    /** False when the file could not be read: it must not be written over. */
    private boolean readable;

    /**
     * @param path the file to start with; it is made from Traxx's own patterns when it does not exist
     * @param opened told when another file is opened
     * @param select makes Paste Area paste a pattern; its flag says whether missing textures are loaded without asking
     * @param build makes a pattern with a name from the cells chosen on the ground, or returns null
     */
    public PatternsWindow(Frame owner, EditorHost host, Path path, Consumer<Path> opened,
            java.util.function.BiConsumer<TexturePattern, Boolean> select, Function<String, TexturePattern> build) {
        super(owner, "Patterns");
        this.host = host;
        this.path = path;
        this.opened = opened;
        this.build = build;
        Runnable choose = () -> {
            if (list.getSelectedValue() != null) {
                select.accept(list.getSelectedValue(), autoload.isSelected());
            }
        };
        use = DialogParts.button("Select", "Paste Area pastes this pattern", choose);
        create = DialogParts.button("New...", "Make a pattern of the chosen cells", this::create);
        autoload.setToolTipText("Load the textures a pattern needs without asking");
        autoload.addActionListener(event -> choose.run());
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.setCellRenderer(new DefaultListCellRenderer() {
            @Override
            public java.awt.Component getListCellRendererComponent(
                    JList<?> of, Object value, int index, boolean chosen, boolean focus) {
                return super.getListCellRendererComponent(of, ((TexturePattern) value).getName(), index, chosen, focus);
            }
        });
        list.addListSelectionListener(event -> refresh());
        list.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent event) {
                if (event.getClickCount() == 2) {
                    use.doClick();
                }
            }
        });
        JScrollPane scroll = new JScrollPane(list);
        scroll.setPreferredSize(new Dimension(190, PREVIEW));
        JPanel right = new JPanel(new BorderLayout(4, 4));
        right.add(preview, BorderLayout.CENTER);
        right.add(size, BorderLayout.SOUTH);
        JPanel bottom = new JPanel(new BorderLayout());
        bottom.add(autoload, BorderLayout.WEST);
        bottom.add(use, BorderLayout.EAST);
        JPanel content = new JPanel(new BorderLayout(8, 6));
        content.add(DialogParts.line(DialogParts.button("File...", "Open or make a pattern file", this::chooseFile),
                create, rename, delete), BorderLayout.NORTH);
        content.add(scroll, BorderLayout.WEST);
        content.add(right, BorderLayout.CENTER);
        content.add(bottom, BorderLayout.SOUTH);
        setContent(content);
        getRootPane().setDefaultButton(use);
        read();
    }

    /** Fills the window from the file. */
    private void read() {
        names.clear();
        readable = false;
        setTitle(path.getFileName() + " - Patterns");
        try {
            if (!Files.exists(path)) {
                if (path.getParent() != null) {
                    Files.createDirectories(path.getParent());
                }
                Files.write(path, StockAssets.patterns());
            }
            names.addAll(codec.read(path).getPatterns());
            readable = true;
        } catch (IOException e) {
            DialogParts.complain(getOwner(), "Patterns", "Cannot read " + path + ":\n" + e.getMessage());
        }
        if (!names.isEmpty()) {
            list.setSelectedIndex(0);
        }
        refresh();
    }

    private void write() {
        TexturePatternFile file = new TexturePatternFile();
        names.elements().asIterator().forEachRemaining(file.getPatterns()::add);
        try {
            codec.write(file, path);
        } catch (IOException e) {
            DialogParts.complain(this, "Patterns", "Cannot write " + path + ":\n" + e.getMessage());
        }
    }

    @Override
    public void refresh() {
        TexturePattern pattern = list.getSelectedValue();
        size.setText(pattern == null ? " " : pattern.getWidth() + " x " + pattern.getHeight() + " cells, "
                + pattern.getTextureNames().size() + " textures");
        enable(pattern != null, rename, delete);
        enable(pattern != null && host.isEditable(), use);
        enable(host.document() != null && readable, create);
        preview.repaint();
    }

    private void chooseFile() {
        JFileChooser chooser = DialogParts.chooser(
                path.toAbsolutePath().getParent(), "Select Patterns file", "Traxx Pattern files (*.txp)", "txp");
        chooser.setSelectedFile(path.toFile());
        if (chooser.showDialog(this, "Select") == JFileChooser.APPROVE_OPTION) {
            Path chosen = chooser.getSelectedFile().toPath();
            String name = chosen.getFileName().toString();
            path = name.contains(".") ? chosen : chosen.resolveSibling(name + ".txp");
            if (!Files.exists(path)) {
                // A new file starts empty.
                names.clear();
                write();
            }
            opened.accept(path);
            read();
        }
    }

    /** Asks for a name no other pattern has; null when cancelled. */
    private String askName(String heading, String suggestion, TexturePattern own) {
        String text = suggestion;
        while (true) {
            text = (String) JOptionPane.showInputDialog(
                    this, "Pattern label", heading, JOptionPane.PLAIN_MESSAGE, null, null, text);
            if (text == null) {
                return null;
            }
            String name = text.strip().substring(0, Math.min(NAME_LENGTH, text.strip().length()));
            List<TexturePattern> all = java.util.Collections.list(names.elements());
            if (name.isEmpty()) {
                DialogParts.complain(this, heading, "You must provide a name!");
            } else if (all.stream().anyMatch(pattern -> pattern != own && name.equals(pattern.getName()))) {
                DialogParts.complain(this, heading, "A pattern of that name already exists!");
            } else {
                return name;
            }
        }
    }

    private void create() {
        if (names.size() >= MAX_PATTERNS) {
            DialogParts.complain(this, "Patterns", "Limit of " + MAX_PATTERNS + " patterns per file.");
            return;
        }
        // Without good cells there is no point in asking for a name.
        TexturePattern pattern = build.apply("");
        String name = pattern == null ? null : askName("Add Pattern", "New pattern", null);
        if (name != null) {
            pattern.setName(name);
            names.addElement(pattern);
            list.setSelectedValue(pattern, true);
            write();
        }
    }

    private void rename() {
        TexturePattern pattern = list.getSelectedValue();
        String name = askName("Rename Pattern", pattern.getName(), pattern);
        if (name != null) {
            pattern.setName(name);
            list.repaint();
            write();
        }
    }

    private void delete() {
        int index = list.getSelectedIndex();
        if (JOptionPane.showConfirmDialog(this, "Are you sure you want to delete this pattern?", "Delete Pattern",
                JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) {
            names.remove(index);
            list.setSelectedIndex(Math.min(index, names.size() - 1));
            write();
        }
    }

    private final class Preview extends JComponent {
        Preview() {
            setPreferredSize(new Dimension(PREVIEW, PREVIEW));
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics;
            g.setColor(new Color(0xC0C0C0));
            g.fillRect(0, 0, getWidth(), getHeight());
            TexturePattern pattern = list.getSelectedValue();
            if (pattern == null) {
                return;
            }
            int width = pattern.getThumbnailWidth();
            int height = pattern.getThumbnailHeight();
            if (width < 1 || height < 1 || pattern.getThumbnailData().length < width * height) {
                return;
            }
            byte[] palette = new byte[768];
            for (int i = 0; i < 256; i++) {
                palette[3 * i] = (byte) (pattern.getThumbnailPalette()[i] >> 16);
                palette[3 * i + 1] = (byte) (pattern.getThumbnailPalette()[i] >> 8);
                palette[3 * i + 2] = (byte) pattern.getThumbnailPalette()[i];
            }
            double scale = Math.min(getWidth() / (double) width, getHeight() / (double) height);
            int shownWidth = (int) (width * scale);
            int shownHeight = (int) (height * scale);
            g.drawImage(TexturePictures.picture(pattern.getThumbnailData(), width, height, palette),
                    (getWidth() - shownWidth) / 2, (getHeight() - shownHeight) / 2, shownWidth, shownHeight, null);
        }
    }
}
