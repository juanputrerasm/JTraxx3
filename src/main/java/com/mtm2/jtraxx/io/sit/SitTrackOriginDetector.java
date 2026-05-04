package com.mtm2.jtraxx.io.sit;

import com.mtm2.jtraxx.domain.track.TrackDocument.TrackOrigin;
import java.util.List;

/**
 * Distinguishes MTM1 vs MTM2 (and CPR) from the text preamble of a legacy {@code .SIT} file.
 *
 * <p>MTM2/Traxx SIT files include the {@code !ambient sound,track length,weather mask} block; typical
 * MTM1 SIT files do not. AI vehicle blocks may mention {@code ap.courseToFollow} in both eras, so
 * that string is not a reliable MTM2 signal.
 */
public final class SitTrackOriginDetector {

    private static final String AMBIENT_WEATHER_LABEL = "!ambient sound,track length,weather mask";

    private SitTrackOriginDetector() {
    }

    public static TrackOrigin fromSitLines(List<String> lines) {
        if (lines == null || lines.isEmpty()) {
            return TrackOrigin.UNKNOWN;
        }
        if (isCprSit(lines)) {
            return TrackOrigin.CPR;
        }
        if (indexOfExactLine(lines, AMBIENT_WEATHER_LABEL) >= 0) {
            return TrackOrigin.MTM2;
        }
        return TrackOrigin.MTM1;
    }

    public static TrackOrigin fromEmbeddedTraxxMagic(byte[] sitBytes, int traxxMagicOffset) {
        if (sitBytes == null || traxxMagicOffset < 0 || traxxMagicOffset + 7 > sitBytes.length) {
            return TrackOrigin.UNKNOWN;
        }
        if (sitBytes[traxxMagicOffset] == 'T'
                && sitBytes[traxxMagicOffset + 1] == 'R'
                && sitBytes[traxxMagicOffset + 2] == 'A'
                && sitBytes[traxxMagicOffset + 3] == 'X'
                && sitBytes[traxxMagicOffset + 4] == 'X'
                && sitBytes[traxxMagicOffset + 5] == 'V') {
            if (sitBytes[traxxMagicOffset + 6] == '1') {
                return TrackOrigin.MTM1;
            }
            if (sitBytes[traxxMagicOffset + 6] == '2') {
                return TrackOrigin.MTM2;
            }
        }
        return TrackOrigin.UNKNOWN;
    }

    private static boolean isCprSit(List<String> lines) {
        return anyLineContains(lines, "vehicleFile")
                || anyLineContains(lines, "yourVehicleNumber")
                || anyLineContains(lines, "paceLaps")
                || anyLineContains(lines, "performanceScalar")
                || anyLineContains(lines, "*** More stuff ***");
    }

    private static boolean anyLineContains(List<String> lines, String needle) {
        if (needle == null || needle.isEmpty()) {
            return false;
        }
        for (String line : lines) {
            if (line != null && line.contains(needle)) {
                return true;
            }
        }
        return false;
    }

    private static int indexOfExactLine(List<String> lines, String value) {
        for (int i = 0; i < lines.size(); i++) {
            if (value.equals(lines.get(i))) {
                return i;
            }
        }
        return -1;
    }
}
