package com.mtm2.jtraxx.ui.dialog;

import com.mtm2.jtraxx.domain.track.AnimatedTexture;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackTexture;
import com.mtm2.jtraxx.ui.panel.TexturePictures;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;
import javax.swing.Timer;

/** Texture Animation: the pictures of one animated texture and how long each is shown. */
final class TextureAnimationDialog extends JDialog {
    private static final int SHORTEST = 50;
    private static final int LONGEST = 1000;

    private final TrackDocument document;
    private final DefaultListModel<String> frames = new DefaultListModel<>();
    private final JList<String> list = new JList<>(frames);
    private final JSpinner period;
    private final TexturePictures pictures = new TexturePictures();
    private final Timer timer;
    private int shown;
    private boolean accepted;

    TextureAnimationDialog(Window owner, TrackDocument document, AnimatedTexture animation) {
        super(owner, "Texture Animation", ModalityType.APPLICATION_MODAL);
        this.document = document;
        animation.getFrameTextureNames().forEach(name -> frames.addElement(TrackDocument.modelBasenameKey(name)));
        int now = Math.max(1, animation.getPeriod());
        // A period from a file may lie outside Traxx's range.
        period = new JSpinner(new SpinnerNumberModel(now, Math.min(SHORTEST, now), Math.max(LONGEST, now), 10));
        list.setVisibleRowCount(8);
        JComponent preview = new JComponent() {
            @Override
            protected void paintComponent(Graphics graphics) {
                graphics.setColor(Color.BLACK);
                graphics.fillRect(0, 0, getWidth(), getHeight());
                BufferedImage picture = frames.isEmpty() ? null : picture(frames.get(shown % frames.size()));
                if (picture != null) {
                    graphics.drawImage(picture, 0, 0, getWidth(), getHeight(), null);
                }
            }
        };
        preview.setPreferredSize(new Dimension(128, 128));
        timer = new Timer(now, event -> {
            shown++;
            preview.repaint();
        });
        period.addChangeListener(event -> timer.setDelay((Integer) period.getValue()));

        JButton remove = DialogParts.button("Remove Frame", "Take the chosen picture out", () -> {
            int index = list.getSelectedIndex();
            // The first one is the texture that is painted.
            if (index > 0) {
                frames.remove(index);
            }
        });
        JButton none = DialogParts.button("Un-Animate", "Show the first picture only", frames::clear);
        JPanel side = new JPanel(new BorderLayout(6, 6));
        side.add(preview, BorderLayout.CENTER);
        side.add(new DialogParts.Form(null).row("Period (ms)", period).row(remove).row(none), BorderLayout.SOUTH);
        JPanel content = new JPanel(new BorderLayout(8, 0));
        content.add(new JScrollPane(list), BorderLayout.CENTER);
        content.add(side, BorderLayout.EAST);
        DialogParts.finish(this, content, () -> {
            accepted = true;
            dispose();
        }, true);
    }

    private BufferedImage picture(String name) {
        for (TrackTexture texture : document.getTextures()) {
            if (TrackDocument.modelBasenameKey(texture.getName()).equals(name)) {
                return pictures.of(document, texture);
            }
        }
        return null;
    }

    /** @return the pictures to keep in order, none to end the animation; null when cancelled */
    List<String> choose() {
        timer.start();
        setVisible(true);
        timer.stop();
        List<String> kept = new ArrayList<>();
        frames.elements().asIterator().forEachRemaining(kept::add);
        return accepted ? kept : null;
    }

    int period() {
        return (Integer) period.getValue();
    }
}
