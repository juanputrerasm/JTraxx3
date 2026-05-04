package com.mtm2.jtraxx.editor;

/**
 * Selection key helpers shared by UI controllers and future editor commands.
 */
public final class SelectionService {

    public int parseSceneIndex(String key) {
        int colon = key != null ? key.indexOf(':') : -1;
        if (colon < 0 || colon == key.length() - 1) {
            return -1;
        }
        try {
            return Integer.parseInt(key.substring(colon + 1));
        } catch (NumberFormatException ex) {
            return -1;
        }
    }
}
