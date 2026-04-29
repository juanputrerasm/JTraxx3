package com.mtm2.jtraxx.io.pod;

import com.mtm2.jtraxx.domain.track.TrackDocument;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Parses {@code .TNL} tunnel spine files from Terminal Reality flight games.
 */
public final class TunnelNetworkParser {

    /** Observed segment block size in shipped TNL files (e.g. TV {@code DATA\\LAVA-T1.TNL}). */
    private static final int LINES_PER_SEGMENT = 19;

    private TunnelNetworkParser() {}

    public static TrackDocument.FlightTunnelLink parse(String lvlEntryName, String tnlTitle, byte[] data) {
        if (data == null || data.length == 0) {
            return new TrackDocument.FlightTunnelLink(lvlEntryName, tnlTitle, 0, List.of());
        }
        List<String> lines = toLines(data);
        int i = 0;
        while (i < lines.size() && lines.get(i).isBlank()) {
            i++;
        }
        if (i >= lines.size()) {
            return new TrackDocument.FlightTunnelLink(lvlEntryName, tnlTitle, 0, List.of());
        }
        int declared = parseInt(lines.get(i), 0);
        i++;
        List<int[]> corners = new ArrayList<>();
        for (int seg = 0; seg < declared && i + LINES_PER_SEGMENT <= lines.size(); seg++) {
            corners.add(parseLeadingInts(lines.get(i), 5));
            i += LINES_PER_SEGMENT;
        }
        return new TrackDocument.FlightTunnelLink(lvlEntryName, tnlTitle, declared, corners);
    }

    private static List<String> toLines(byte[] data) {
        String text = new String(data, StandardCharsets.ISO_8859_1);
        return Arrays.stream(text.split("\n", -1))
                .map(line -> line.endsWith("\r") ? line.substring(0, line.length() - 1) : line)
                .toList();
    }

    private static int[] parseLeadingInts(String line, int maxValues) {
        String[] parts = line.split(",", -1);
        int n = Math.min(maxValues, parts.length);
        int[] out = new int[n];
        for (int k = 0; k < n; k++) {
            out[k] = parseInt(parts[k], 0);
        }
        return out;
    }

    private static int parseInt(String value, int fallback) {
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }
}
