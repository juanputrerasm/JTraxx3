package com.mtm2.jtraxx.ui.viewport;

import com.mtm2.jtraxx.domain.track.TrackBox;
import com.mtm2.jtraxx.domain.track.TrackBoxObjectType;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackGroundBox;
import com.mtm2.jtraxx.domain.track.TrackModel;
import com.mtm2.jtraxx.domain.track.TrackSound;
import com.mtm2.jtraxx.domain.track.TrackTruck;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import javax.swing.AbstractListModel;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import openphotex.cpr.CprTrack.CprTrackSurface;

/** The list of everything placed on the track. It holds the selection the tools share. */
public final class SceneBrowserPanel extends JPanel {
    /** @param position world x and y with the height in steps, or null for what has no place */
    public record Item(String kind, int index, String title, String summary, int[] position, Object target) {
        @Override
        public String toString() {
            return kind + ": " + title;
        }

        private boolean sameSlot(Item other) {
            return other != null && kind.equals(other.kind) && index == other.index;
        }
    }

    private static final class Items extends AbstractListModel<Item> {
        private List<Item> items = List.of();

        void replace(List<Item> next) {
            int before = items.size();
            items = List.of();
            if (before > 0) {
                fireIntervalRemoved(this, 0, before - 1);
            }
            items = next;
            if (!items.isEmpty()) {
                fireIntervalAdded(this, 0, items.size() - 1);
            }
        }

        @Override
        public int getSize() {
            return items.size();
        }

        @Override
        public Item getElementAt(int index) {
            return items.get(index);
        }
    }

    private final Items items = new Items();
    private final JList<Item> list = new JList<>(items);
    private final JTextArea summary = new JTextArea(4, 0);
    private final JButton focus = new JButton("Focus Selected");
    private final Runnable selectionChanged;
    private boolean rebuilding;

    public SceneBrowserPanel(Runnable selectionChanged, Consumer<Item> focused) {
        super(new BorderLayout(6, 6));
        this.selectionChanged = selectionChanged;
        list.setPrototypeCellValue(new Item("Ground box", 0, "#000 0x0", "", null, null));
        list.addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting() && !rebuilding) {
                showSummary();
                selectionChanged.run();
            }
        });
        focus.setEnabled(false);
        focus.addActionListener(event -> focused.accept(list.getSelectedValue()));
        summary.setEditable(false);
        summary.setLineWrap(true);
        summary.setWrapStyleWord(true);
        summary.setOpaque(false);
        summary.setFocusable(false);
        JScrollPane scroll = new JScrollPane(list);
        scroll.setPreferredSize(new Dimension(0, 140));
        JPanel details = new JPanel(new BorderLayout(0, 4));
        details.add(focus, BorderLayout.NORTH);
        JScrollPane summaryScroll = new JScrollPane(summary);
        summaryScroll.setBorder(BorderFactory.createEmptyBorder());
        details.add(summaryScroll, BorderLayout.CENTER);
        add(scroll, BorderLayout.CENTER);
        add(details, BorderLayout.SOUTH);
    }

    public Object selected() {
        Item item = list.getSelectedValue();
        return item == null ? null : item.target();
    }

    /** The place of the selected object among the track's objects, or -1. */
    public int selectedObjectIndex() {
        Item item = list.getSelectedValue();
        return item != null && item.target() instanceof TrackBox ? item.index() : -1;
    }

    public void select(Object target) {
        for (int i = 0; target != null && i < items.getSize(); i++) {
            if (items.getElementAt(i).target() == target) {
                list.setSelectedIndex(i);
                list.ensureIndexIsVisible(i);
                return;
            }
        }
        list.clearSelection();
    }

    /**
     * Lists the track again. The selection stays on the same thing; when an undo has put another in its place, on the
     * one that is there now.
     */
    public void rebuild(TrackDocument document) {
        Item before = list.getSelectedValue();
        rebuilding = true;
        items.replace(document == null ? List.of() : list(document));
        list.clearSelection();
        if (before != null) {
            select(before.target());
            for (int i = 0; list.isSelectionEmpty() && i < items.getSize(); i++) {
                if (items.getElementAt(i).sameSlot(before)) {
                    list.setSelectedIndex(i);
                }
            }
        }
        rebuilding = false;
        showSummary();
        selectionChanged.run();
    }

    private void showSummary() {
        Item item = list.getSelectedValue();
        focus.setEnabled(item != null);
        summary.setText(item == null ? "Nothing selected." : item + "\n" + item.summary());
        summary.setCaretPosition(0);
    }

    private static List<Item> list(TrackDocument document) {
        List<Item> items = new ArrayList<>();
        TrackModel backdrop = document.getBackdrop();
        if (backdrop != null) {
            items.add(new Item("Background", 0, name(backdrop.getName(), 0),
                    backdrop.getPolygons().size() + " polygons", null, backdrop));
        }
        int index = 0;
        for (TrackBox box : document.getBoxes()) {
            items.add(new Item("Object", index, name(box.getModelName(), index),
                    TrackBoxObjectType.label(box.getType()) + " (" + box.getType() + "), " + place(box.getPosition()),
                    box.getPosition(), box));
            index++;
        }
        index = 0;
        for (CprTrackSurface surface : document.getRaceTrackSurfaces()) {
            double[] anchor = surface.anchor();
            items.add(new Item("Road", index, "#" + index,
                    surface.segmentTypes().length + " segments, " + surface.points().length + " points",
                    TrackDocument.legacyWorldTripletFromFloats(
                            (float) anchor[0], (float) anchor[1], (float) anchor[2]),
                    surface));
            index++;
        }
        index = 0;
        for (TrackGroundBox box : document.getGroundBoxes()) {
            int[] middle = {box.getMidX(), box.getMidY(), box.getMidZ()};
            items.add(new Item("Ground box", index, "#" + index,
                    "Cell " + box.getX() + ", " + box.getY() + ", from " + box.getLower() + " to " + box.getUpper(),
                    middle, box));
            index++;
        }
        index = 0;
        for (TrackTruck truck : document.getTrucks()) {
            items.add(new Item("Truck", index, name(truck.getName(), index),
                    "Course " + truck.getCourse() + ", " + place(truck.getPosition()), truck.getPosition(), truck));
            index++;
        }
        index = 0;
        for (TrackSound sound : document.getSounds()) {
            items.add(new Item("Sound", index, name(sound.getName(), index), "", null, sound));
            index++;
        }
        return items;
    }

    private static String name(String name, int index) {
        String known = Objects.toString(name, "").strip();
        return known.isEmpty() ? "#" + index : known;
    }

    private static String place(int[] position) {
        return "X " + position[0] + "  Y " + position[1] + "  Z " + position[2];
    }
}
