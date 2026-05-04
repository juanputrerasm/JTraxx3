package com.mtm2.jtraxx.io.tty;

import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackTexture;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Loads TTY texture metadata into terrain texture records.
 */
public final class TtyMetadataLoader {

    public void load(TrackDocument document, byte[] data) {
        List<String> lines = toLines(data);
        int count = parseInt(lines.isEmpty() ? "0" : lines.get(0), 0);
        for (int i = 0; i < count && i + 1 < lines.size(); i++) {
            String line = upper(lines.get(i + 1));
            int comma = line.indexOf(',');
            if (comma < 0) {
                continue;
            }
            String textureName = line.substring(0, comma);
            int value = parseInt(line.substring(comma + 1), 0);
            TrackTexture texture = findOrCreateTexture(document.getTextures(), textureName);
            texture.setType(value / 100);
            texture.setDepth(value % 100);
        }
    }

    private TrackTexture findOrCreateTexture(List<TrackTexture> textures, String textureName) {
        String normalized = upper(textureName);
        for (TrackTexture texture : textures) {
            if (upper(texture.getName()).equals(normalized)) {
                return texture;
            }
        }
        TrackTexture texture = new TrackTexture();
        texture.setName(normalized);
        textures.add(texture);
        return texture;
    }

    private List<String> toLines(byte[] data) {
        String text = new String(data, StandardCharsets.ISO_8859_1);
        String[] rawLines = text.replace("\r\n", "\n").replace('\r', '\n').split("\n");
        List<String> lines = new ArrayList<>(rawLines.length);
        for (String line : rawLines) {
            String trimmed = line.trim();
            if (!trimmed.isEmpty()) {
                lines.add(trimmed);
            }
        }
        return lines;
    }

    private int parseInt(String value, int fallback) {
        try {
            return Integer.parseInt(value.trim());
        } catch (RuntimeException ex) {
            return fallback;
        }
    }

    private String upper(String value) {
        return value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
    }
}

