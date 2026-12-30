package com.mtm2.jtraxx.ui.dialog;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Frame;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.List;
import javax.swing.JDialog;
import javax.swing.JEditorPane;
import javax.swing.JList;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.ListSelectionModel;
import javax.swing.event.HyperlinkEvent;

/** The help: a list of pages and the chosen one. */
public final class HelpWindow extends JDialog {
    public static final String FIRST_PAGE = "jtraxx";
    private static final String FOLDER = "/com/mtm2/jtraxx/help/";

    record Page(String name, String title) {
        @Override
        public String toString() {
            return title;
        }
    }

    private final JList<Page> pages = new JList<>(pages().toArray(new Page[0]));
    private final JEditorPane text = new JEditorPane();

    public HelpWindow(Frame owner) {
        super(owner, "Help", false);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        text.setEditable(false);
        text.setContentType("text/html");
        text.addHyperlinkListener(event -> {
            if (event.getEventType() == HyperlinkEvent.EventType.ACTIVATED) {
                String file = event.getURL().getPath();
                choose(file.substring(file.lastIndexOf('/') + 1).replace(".html", ""));
            }
        });
        pages.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        pages.addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting() && pages.getSelectedValue() != null) {
                show(pages.getSelectedValue());
            }
        });
        JSplitPane both = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, new JScrollPane(pages), new JScrollPane(text));
        both.setPreferredSize(new Dimension(1100, 700));
        both.setDividerLocation(180);
        add(both, BorderLayout.CENTER);
        DialogParts.closeOnEscape(this);
        choose(FIRST_PAGE);
        pack();
        setLocationRelativeTo(owner);
    }

    public void open(String page) {
        choose(page);
        setVisible(true);
        toFront();
    }

    void choose(String name) {
        for (int i = 0; i < pages.getModel().getSize(); i++) {
            if (pages.getModel().getElementAt(i).name().equals(name)) {
                pages.setSelectedIndex(i);
                pages.ensureIndexIsVisible(i);
            }
        }
    }

    private void show(Page page) {
        try {
            text.setPage(resource(page.name() + ".html"));
        } catch (IOException e) {
            text.setText("This page cannot be read: " + e.getMessage());
        }
    }

    static List<Page> pages() {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                resource("pages.txt").openStream(), StandardCharsets.UTF_8))) {
            return reader.lines().map(line -> line.split(" ", 2)).map(line -> new Page(line[0], line[1])).toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static URL resource(String file) {
        return HelpWindow.class.getResource(FOLDER + file);
    }
}
