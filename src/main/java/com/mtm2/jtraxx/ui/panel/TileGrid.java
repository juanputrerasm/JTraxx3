package com.mtm2.jtraxx.ui.panel;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.function.IntFunction;
import javax.swing.JComponent;
import javax.swing.Scrollable;

/** Textures side by side, one of them chosen. */
public final class TileGrid extends JComponent implements Scrollable {
    public static final int TILE = 64;
    private static final int GAP = 3;
    private static final int NAME_HEIGHT = 13;

    /** @param picture null draws an empty tile */
    public record Tile(String name, BufferedImage picture) {
    }

    /** Told where the mouse was pressed; the index is -1 beside the tiles. */
    public interface Listener {
        void pressed(int index, MouseEvent event);
    }

    private final int columns;
    private final int rows;
    private final boolean names;
    private List<Tile> tiles = List.of();
    private int selected = -1;
    private IntFunction<String> mark = index -> null;

    /** @param rows how many are seen without scrolling */
    public TileGrid(int columns, int rows, boolean names) {
        this.columns = columns;
        this.rows = rows;
        this.names = names;
        setBackground(new Color(0xC0C0C0));
        setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 9));
        setToolTipText("");
    }

    public void onPress(Listener listener) {
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent event) {
                listener.pressed(indexAt(event.getX(), event.getY()), event);
            }
        });
    }

    /** Text written over a tile, or null for none. */
    public void setMark(IntFunction<String> mark) {
        this.mark = mark;
    }

    public void show(List<Tile> newTiles, int newSelected) {
        boolean resized = newTiles.size() != tiles.size();
        boolean moved = newSelected != selected;
        tiles = newTiles;
        selected = newSelected;
        if (resized) {
            revalidate();
        }
        if (moved && selected >= 0) {
            scrollRectToVisible(bounds(selected));
        }
        repaint();
    }

    private int rowHeight() {
        return TILE + GAP + (names ? NAME_HEIGHT : 0);
    }

    private Rectangle bounds(int index) {
        return new Rectangle(index % columns * (TILE + GAP), index / columns * rowHeight(), TILE + 2 * GAP,
                rowHeight() + GAP);
    }

    private int indexAt(int x, int y) {
        int column = x / (TILE + GAP);
        int index = column + y / rowHeight() * columns;
        return column < columns && index < tiles.size() ? index : -1;
    }

    @Override
    public String getToolTipText(MouseEvent event) {
        int index = indexAt(event.getX(), event.getY());
        return index < 0 ? null : tiles.get(index).name();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        Rectangle clip = g.getClipBounds();
        g.setColor(getBackground());
        g.fillRect(clip.x, clip.y, clip.width, clip.height);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        int first = Math.max(0, clip.y / rowHeight() * columns);
        for (int i = first; i < tiles.size() && i / columns * rowHeight() < clip.y + clip.height; i++) {
            int x = i % columns * (TILE + GAP) + GAP;
            int y = i / columns * rowHeight() + GAP;
            Tile tile = tiles.get(i);
            if (tile.picture() == null) {
                g.setColor(Color.BLACK);
                g.fillRect(x, y, TILE, TILE);
            } else {
                g.drawImage(tile.picture(), x, y, TILE, TILE, null);
            }
            if (i == selected) {
                g.setColor(Color.RED);
                g.drawRect(x - 1, y - 1, TILE + 1, TILE + 1);
                g.drawRect(x - 2, y - 2, TILE + 3, TILE + 3);
            }
            String text = mark.apply(i);
            if (text != null) {
                g.setFont(getFont().deriveFont(Font.BOLD, 13f));
                g.setColor(Color.BLACK);
                g.drawString(text, x + 4, y + 15);
                g.setColor(Color.WHITE);
                g.drawString(text, x + 3, y + 14);
            }
            if (names) {
                g.setFont(getFont());
                g.setColor(Color.BLACK);
                Graphics2D line = (Graphics2D) g.create(x, y + TILE, TILE, NAME_HEIGHT);
                line.drawString(tile.name(), 0, 10);
                line.dispose();
            }
        }
        g.dispose();
    }

    @Override
    public Dimension getPreferredSize() {
        int lines = Math.max(rows, (tiles.size() + columns - 1) / columns);
        return new Dimension(columns * (TILE + GAP) + GAP, lines * rowHeight() + GAP);
    }

    @Override
    public Dimension getPreferredScrollableViewportSize() {
        return new Dimension(columns * (TILE + GAP) + GAP, rows * rowHeight() + GAP);
    }

    @Override
    public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) {
        return rowHeight() / 2;
    }

    @Override
    public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
        return Math.max(rowHeight(), visible.height - rowHeight());
    }

    @Override
    public boolean getScrollableTracksViewportWidth() {
        return true;
    }

    @Override
    public boolean getScrollableTracksViewportHeight() {
        return false;
    }
}
