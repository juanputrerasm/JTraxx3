package com.mtm2.jtraxx.ui.dialog;

import com.mtm2.jtraxx.io.tex.TextureFiles;
import java.awt.Component;
import java.nio.file.Path;
import java.util.Locale;
import javax.swing.JOptionPane;

/** Names for new texture files. The games take 8 characters and an extension. */
final class TextureNames {
    private static final int LENGTH = 8;

    private TextureNames() {
    }

    /** What is wrong with a name without extension, or null. */
    static String problem(String title, int longest) {
        if (title.isEmpty()) {
            return "Please enter a name.";
        }
        if (title.length() > longest) {
            return "The name can have " + longest + " characters at most.";
        }
        return title.matches("[A-Z0-9_\\-!#$%&'()@^`{}~]+") ? null
                : "The name can have letters, digits and - or _ only.";
    }

    /** A typed name in upper case, without its extension. */
    static String title(String text) {
        String title = text.strip().toUpperCase(Locale.ROOT);
        int dot = title.indexOf('.');
        return dot < 0 ? title : title.substring(0, dot);
    }

    /** Asks until the name is good and new in the folder. @return lower case, or null when cancelled */
    static String ask(Component parent, String heading, String suggestion, Path folder) {
        String text = suggestion;
        while (true) {
            text = (String) JOptionPane.showInputDialog(
                    parent, "Texture name (8 characters)", heading, JOptionPane.PLAIN_MESSAGE, null, null, text);
            if (text == null) {
                return null;
            }
            String title = title(text);
            String problem = problem(title, LENGTH);
            if (problem == null && TextureFiles.exists(folder, title)) {
                problem = "\"" + title + "\" is not unique.\nPlease try a different name.";
            }
            if (problem == null) {
                return title.toLowerCase(Locale.ROOT);
            }
            DialogParts.complain(parent, heading, problem);
        }
    }
}
