package com.mtm2.jtraxx.ui.dialog;

import java.awt.Dimension;
import java.awt.Window;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;
import javax.swing.JDialog;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;

/** Chooses one of the game's sounds or pieces of music from a list of names with what they are. */
final class StockListDialog extends JDialog {
    private final JTable table;
    private String chosen;

    /** @param rows name and description */
    StockListDialog(Window owner, String title, List<String[]> rows, String selected) {
        super(owner, title, ModalityType.APPLICATION_MODAL);
        table = new JTable(rows.toArray(String[][]::new), new String[] {"Name", "Description"}) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getColumnModel().getColumn(0).setMaxWidth(110);
        table.getColumnModel().getColumn(0).setPreferredWidth(110);
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent event) {
                if (event.getClickCount() == 2) {
                    accept();
                }
            }
        });
        int start = 0;
        for (int i = 0; i < rows.size(); i++) {
            if (rows.get(i)[0].equalsIgnoreCase(selected)) {
                start = i;
            }
        }
        table.setRowSelectionInterval(start, start);
        JScrollPane scroll = new JScrollPane(table);
        scroll.setPreferredSize(new Dimension(400, 320));
        DialogParts.finish(this, scroll, this::accept, true);
        table.scrollRectToVisible(table.getCellRect(start, 0, true));
    }

    private void accept() {
        if (table.getSelectedRow() >= 0) {
            chosen = table.getValueAt(table.getSelectedRow(), 0).toString();
        }
        dispose();
    }

    /** @return the chosen name, or null */
    String choose() {
        setVisible(true);
        return chosen;
    }
}
