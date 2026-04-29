package com.mtm2.jtraxx.io.pod;

import com.mtm2.jtraxx.app.LoadProgressListener;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackDocument.RaceTrackSurface;
import com.mtm2.jtraxx.domain.track.TrackDocument.RaceTrackTexture;
import com.mtm2.jtraxx.domain.track.TrackDocument.TrackBox;
import com.mtm2.jtraxx.domain.track.TrackDocument.TrackCourse;
import com.mtm2.jtraxx.domain.track.TrackDocument.TrackCourseSegment;
import com.mtm2.jtraxx.domain.track.TrackDocument.TrackGroundBox;
import com.mtm2.jtraxx.domain.track.TrackDocument.TrackModel;
import com.mtm2.jtraxx.domain.track.TrackDocument.TrackTexture;
import com.mtm2.jtraxx.domain.track.TrackDocument.TrackTruck;
import com.mtm2.jtraxx.domain.track.TrackDocument.TrackType;
import com.mtm2.jtraxx.io.SitTrackOriginDetector;
import com.mtm2.jtraxx.io.txx.TxxTrackReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * First-pass loader for the legacy POD plus SIT/LVL/TEX/TTY metadata flow.
 *
 * <p>This intentionally focuses on portable track semantics before model,
 * texture-remapping, and software rendering parity are implemented.
 */
public final class PodTrackLoader {

    /**
     * One selectable track inside a POD (embedded {@code .SIT} or Terminal-Reality {@code .LVL}).
     *
     * @param trackIndex index passed to {@link #load(Path, int)}
     * @param entryName full POD entry path (e.g. {@code LEVELS\\FOO.SIT} or {@code LEVELS\\FOO.LVL})
     * @param displayName human-facing label (race / level name when present, else derived from entry)
     */
    public record PodTrackChoice(int trackIndex, String entryName, String displayName, boolean tunnelWorld) {
        public PodTrackChoice(int trackIndex, String entryName, String displayName) {
            this(trackIndex, entryName, displayName, false);
        }

        /** Text for multi-track pickers: title, tunnel hint, and full POD entry path. */
        public String listLabel() {
            String tunnelMark = tunnelWorld ? "tunnel · " : "";
            return displayName + " — " + tunnelMark + entryName;
        }
    }

    private static final int LEGACY_PALETTE_SIZE = 256 * 3;
    private static final int LEGACY_RENDERABLE_PALETTE_COLORS = 246;
    private static final byte[] DEFAULT_TEXTURE_PALETTE = Base64.getDecoder().decode(
            "AAAACAgIEBAQGRkZISEhKSkpMTExOjo6QkJCSkpKUlJSWlpaY2Nja2trc3Nze3t7hISEjIyMlJSUnJycpaWlra2ttbW1vb29xcXFzs7O1tbW3t7e5ubm7+/v9/f3////BQUFCgkJDg0NExISGBgXHRwaIyEeKCgjLS0mMjMqNzkuOj4xPUQ1QEs4QVA7Q1g/SWBFUGpLVXJRWntWYINcZo1ibJZncZ1ueaN2gqp/ibCHkbaPmLyXocKhqciprcytBgYGCwoKEA8PFBMTGRgYHxwcJSEgKiUlLykoNS0sOzIwQTY0Rzs4TT46U0M+WkhBYU1Ga1VMdFtRf2NWimtblHJfn3lkp4NsrYt0tJV9u52GwaWOyK6Xzrih1L+p2sezDgAAKQUBRAkDXw4EehMFlRgGsBwIyyEJ0j0M2FkQ33QT5ZAW7KwZ8sgd+eMg//8jABQUBh4UDCgUEjIUGDwUHkYVI1AVKVoVL2QVNW4VUIYnap45hbdLn89cuudu1P+APz8IT08KXl4Mbm4OfX0Qjo4Snp4Ur68Wv78Yz88a398c7+8e//8g//9N//95//+mPwgITwoKXgwMbg4OfRAQjhISnhQUrxYWvxgYzxoa3xwc7x4e/yEh/01N/3p6/6amQgsLUREOYRkQcCERgS0WkTUYoDwZsUIbv0we1lMZ71wS+WgY/3cj/5hP/7l6/9qmCAg/CgpPDAxeDg5uEBB9EhKOFBSeFhavGBi/GhrPHBzfHh7vICD/TU3/eXn/pqb/Mwg/QwpPUgxeYg5ucRB9ghKOkhSeoxavsxi/wRrPzhzf3B7v6SD/8E3/+Hn+/6b+CD8ICk8KDF4MDm4OEH0QEo4SFJ4UFq8WGL8YGs8aHN8cHu8eI/8jT/9Pev96pv+mGFpzIXOEKYyMMZycOaWlQq2tSr21Usa9Ws7GY9bGY9bOc97Oe+fehO/ehPfnnP/3AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA");

    private final PodArchiveReader archiveReader = new PodArchiveReader();
    private final TrackModelBinDecoder modelDecoder = new TrackModelBinDecoder();
    private final LoadProgressListener progressListener;

    public PodTrackLoader() {
        this(LoadProgressListener.NONE);
    }

    public PodTrackLoader(LoadProgressListener progressListener) {
        this.progressListener = progressListener != null ? progressListener : LoadProgressListener.NONE;
    }

    /**
     * Lists {@code .SIT} tracks when present; otherwise {@code .LVL} entries (Terminal Velocity family PODs).
     */
    public static List<PodTrackChoice> listPodTrackChoices(Path podPath) throws IOException {
        PodArchive archive = new PodArchiveReader().read(podPath);
        List<PodArchive.Entry> sitEntries = archive.getEntriesByExtension(".SIT");
        if (!sitEntries.isEmpty()) {
            List<PodTrackChoice> out = new ArrayList<>(sitEntries.size());
            for (int i = 0; i < sitEntries.size(); i++) {
                PodArchive.Entry entry = sitEntries.get(i);
                byte[] sitBytes = archive.getEntryBytes(entry);
                String label = displayNameForSitEntry(sitBytes, entry);
                out.add(new PodTrackChoice(i, entry.name(), label, false));
            }
            return List.copyOf(out);
        }
        List<PodArchive.Entry> lvlEntries = flightSurfaceLvlEntries(archive);
        if (lvlEntries.isEmpty()) {
            if (!archive.getEntriesByExtension(".LVL").isEmpty()) {
                throw new IOException(
                        "No surface LVL tracks in POD (only tunnel/interior levels). Tunnel levels are not supported.");
            }
            throw new IOException("No SIT or LVL tracks found in POD archive: " + podPath);
        }
        List<PodTrackChoice> out = new ArrayList<>(lvlEntries.size());
        for (int i = 0; i < lvlEntries.size(); i++) {
            PodArchive.Entry entry = lvlEntries.get(i);
            byte[] lvlBytes = archive.getEntryBytes(entry);
            String label = displayNameForLvlEntry(lvlBytes, entry);
            out.add(new PodTrackChoice(i, entry.name(), label, false));
        }
        return List.copyOf(out);
    }

    public TrackDocument load(Path podPath, int trackIndex) throws IOException {
        progress("Opening POD archive", 5);
        PodArchive archive = archiveReader.read(podPath);
        List<PodArchive.Entry> sitEntries = archive.getEntriesByExtension(".SIT");
        if (!sitEntries.isEmpty()) {
            if (trackIndex < 0 || trackIndex >= sitEntries.size()) {
                throw new IOException("Track index out of range: " + trackIndex);
            }

            TrackDocument document = new TrackDocument();
            document.setSourceName(podPath.getFileName().toString());
            document.setComment(archive.getComment());
            progress("Reading SIT metadata", 12);
            PodArchive.Entry sitEntry = sitEntries.get(trackIndex);
            byte[] sitBytes = archive.getEntryBytes(sitEntry);
            int embeddedTxxOffset = indexOfTraxxBinary(sitBytes);
            if (embeddedTxxOffset >= 0) {
                List<String> preambleLines = toLines(Arrays.copyOfRange(sitBytes, 0, embeddedTxxOffset));
                TrackDocument.TrackOrigin preambleOrigin = SitTrackOriginDetector.fromSitLines(preambleLines);
                TrackDocument.TrackOrigin magicOrigin =
                        SitTrackOriginDetector.fromEmbeddedTraxxMagic(sitBytes, embeddedTxxOffset);
                TrackDocument.TrackOrigin resolvedOrigin = resolveEmbeddedTrackOrigin(preambleOrigin, magicOrigin);
                TrackDocument embedded = new TxxTrackReader(progressListener)
                        .readWithReport(
                                Arrays.copyOfRange(sitBytes, embeddedTxxOffset, sitBytes.length),
                                sitEntry.name(),
                                podPath.getParent())
                        .document();
                embedded.setTrackOrigin(resolvedOrigin);
                embedded.setComment(archive.getComment());
                progress("POD track loaded", 95);
                return embedded;
            }
            parseSit(document, archive, sitEntry);
            progress("POD track loaded", 95);
            return document;
        }

        List<PodArchive.Entry> lvlEntries = flightSurfaceLvlEntries(archive);
        if (!lvlEntries.isEmpty()) {
            return loadTerminalRealityPod(podPath, archive, lvlEntries, trackIndex);
        }
        if (!archive.getEntriesByExtension(".LVL").isEmpty()) {
            throw new IOException(
                    "This POD only contains tunnel/interior .LVL files (terrain slot uses .TNL). "
                            + "Tunnel levels are not supported in JTraxx.");
        }

        throw new IOException("No SIT or LVL tracks found in POD archive: " + podPath);
    }

    /** Levels whose terrain slot references {@code .TNL} instead of {@code .RAW} (interior tunnel runs). */
    private static List<PodArchive.Entry> flightSurfaceLvlEntries(PodArchive archive) {
        List<PodArchive.Entry> all = archive.getEntriesByExtension(".LVL");
        List<PodArchive.Entry> out = new ArrayList<>();
        for (PodArchive.Entry e : all) {
            if (!isTunnelFlightLvl(archive.getEntryBytes(e))) {
                out.add(e);
            }
        }
        return out;
    }

    private TrackDocument loadTerminalRealityPod(
            Path podPath, PodArchive archive, List<PodArchive.Entry> lvlEntries, int trackIndex) throws IOException {
        if (trackIndex < 0 || trackIndex >= lvlEntries.size()) {
            throw new IOException("Track index out of range: " + trackIndex);
        }
        TrackDocument document = new TrackDocument();
        document.setSourceName(podPath.getFileName().toString());
        document.setComment(archive.getComment());
        document.setTrackOrigin(FlightPodOriginDetector.fromPodCommentAndPath(archive.getComment(), podPath));
        PodArchive.Entry lvlEntry = lvlEntries.get(trackIndex);
        if (isTunnelFlightLvl(archive.getEntryBytes(lvlEntry))) {
            throw new IOException(
                    "Tunnel/interior level is not supported (terrain references .TNL). Open a surface level instead.");
        }
        progress("Reading flight level " + lvlEntry.name(), 12);
        parseTerminalRealityLvl(document, archive, lvlEntry);
        progress("POD track loaded", 95);
        return document;
    }

    private void parseTerminalRealityLvl(TrackDocument document, PodArchive archive, PodArchive.Entry lvlEntry) {
        byte[] lvlBytes = archive.getEntryBytes(lvlEntry);
        List<String> lines = toLines(lvlBytes);
        if (lines.size() < 22) {
            document.setPrefix(prefixFromName(lvlEntry.name()));
            document.setTrackName(prettyLvlEntryTitle(lvlEntry));
            return;
        }

        document.getTerrain().setGridSize(256);
        document.getTerrain().setRawBytesPerCell(1);
        document.setPrefix(prefixFromName(lvlEntry.name()));
        document.setTrackName(displayNameForLvlLines(lines, lvlEntry));

        String txtTitle = upper(lines.get(1));
        if (!txtTitle.isBlank() && !txtTitle.startsWith("NULL.")) {
            resolveByTitle(archive, txtTitle).map(archive::getEntryBytes).ifPresent(document::setTextData);
        }

        String rawOrTnl = upper(lines.get(2));
        document.getFlightTunnelLinks().clear();
        if (rawOrTnl.endsWith(".TNL")) {
            // Surface levels only; tunnel LVLs are excluded from load — kept for safety if a POD is edited.
            resolveByTitle(archive, rawOrTnl)
                    .ifPresent(entry -> document.getFlightTunnelLinks()
                            .add(TunnelNetworkParser.parse(lvlEntry.name(), entry.title(), archive.getEntryBytes(entry))));
        } else if (!rawOrTnl.isBlank() && !rawOrTnl.startsWith("NULL.")) {
            resolveDataEntry(archive, rawOrTnl).ifPresent(entry -> {
                document.getTerrain().setRawName(upper(lines.get(2)));
                document.getTerrain().setRawData(archive.getEntryBytes(entry));
            });
        }

        String clrTitle = upper(lines.get(3));
        if (!clrTitle.isBlank() && !clrTitle.startsWith("NULL.")) {
            resolveByTitle(archive, clrTitle).ifPresent(entry -> {
                document.getTerrain().setClrName(upper(lines.get(3)));
                document.getTerrain().setClrData(archive.getEntryBytes(entry));
            });
        }

        String actTitle = upper(lines.get(4));
        if (!actTitle.isBlank() && !actTitle.startsWith("NULL.")) {
            resolveByTitle(archive, actTitle).ifPresent(entry -> {
                document.getPalette().setName(entry.name());
                document.getPalette().setActData(archive.getEntryBytes(entry));
                String fogMapName = upper(entry.name().replace(".ACT", ".MAP"));
                archive.findEntry("FOG\\" + fogMapName.substring(fogMapName.lastIndexOf('\\') + 1))
                        .or(() -> archive.findEntryByTitle(fogMapName))
                        .map(archive::getEntryBytes)
                        .ifPresent(document::setFogMap);
            });
        }

        progress("Reading terrain and palette", 28);
        resolveByTitle(archive, upper(lines.get(5))).ifPresent(entry -> parseTex(document, archive, entry));
        String ttyName = upper(lines.get(5)).replace(".TEX", ".TTY");
        resolveByTitle(archive, ttyName).ifPresent(entry -> parseTty(document, archive, entry));

        String skyTitle = upper(lines.get(10));
        if (skyTitle.endsWith(".RAW") && !skyTitle.startsWith("NULL.")) {
            resolveByTitle(archive, skyTitle).ifPresent(entry -> installSkyRaw(document, archive, entry));
        }

        String modTitle = upper(lines.get(14));
        if (!modTitle.isBlank() && !modTitle.startsWith("NULL.")) {
            resolveByTitle(archive, modTitle).map(archive::getEntryBytes).ifPresent(document::setMusicData);
        }
        String fogTitle = upper(lines.get(15));
        if (!fogTitle.isBlank() && !fogTitle.startsWith("NULL.")) {
            resolveByTitle(archive, fogTitle).map(archive::getEntryBytes).ifPresent(document::setFogFog);
        }
        String lteTitle = upper(lines.get(16));
        if (!lteTitle.isBlank() && !lteTitle.startsWith("NULL.")) {
            resolveByTitle(archive, lteTitle).ifPresent(entry -> {
                document.getTerrain().setLteName(upper(lines.get(16)));
                document.getTerrain().setLteData(archive.getEntryBytes(entry));
            });
        }

        document.setSunVector(parseIntegerTriplet(lines.get(17), document.getSunVector()));
        document.setShadowIntensity(parseInt(lines.get(18), document.getShadowIntensity()));
        document.setSunPosition(parseIntegerTriplet(lines.get(19), document.getSunPosition()));
        document.setSunIntensity(parseInt(lines.get(20), document.getSunIntensity()));
        document.setLevelValue(parseInt(lines.get(21), document.getLevelValue()));

        TrackDocument.TrackTerrain.applyBlobInference(
                document.getTerrain(), document.getTerrain().getClrData(), document.getTerrain().getLteData());

        if (document.getTerrain().getRawData() != null && upper(lines.get(2)).endsWith(".RAW")) {
            loadGroundBoxes(document, archive, lines.get(2));
        }

        parseFlightLvlTrailers(document, lines);

        String defTitle = upper(lines.get(12));
        if (!defTitle.isBlank() && !defTitle.startsWith("NULL.")) {
            progress("Reading DEF objects", 72);
            TerminalRealityDefLoader.loadObjects(document, archive, defTitle, modelDecoder, progressListener);
            for (TrackModel model : document.getModels()) {
                registerModelTextureReferences(document, archive, model);
            }
        }
    }

    private void installSkyRaw(TrackDocument document, PodArchive archive, PodArchive.Entry rawEntry) {
        byte[] data = archive.getEntryBytes(rawEntry);
        TrackTexture sky = new TrackTexture();
        sky.setName(rawEntry.name());
        sky.setData(data);
        if (data.length == 65536) {
            sky.setWidth(256);
            sky.setHeight(256);
        } else if (data.length == 4096) {
            sky.setWidth(64);
            sky.setHeight(64);
        }
        remapTextureToTrackPalette(document, archive, sky);
        document.setSkyTexture(sky);
    }

    private void parseFlightLvlTrailers(TrackDocument document, List<String> lines) {
        document.getFlightVideoPaths().clear();
        document.getFlightAuxiliaryResources().clear();
        for (int i = 22; i < lines.size(); i++) {
            String t = lines.get(i).trim();
            if (t.isEmpty() || t.startsWith(";")) {
                continue;
            }
            String lower = t.toLowerCase(Locale.ROOT);
            if (lower.equals("null")) {
                continue;
            }
            if (lower.endsWith(".smk") || lower.endsWith(".tvi")) {
                document.getFlightVideoPaths().add(upper(t));
            }
        }
        if (document.getTrackOrigin() == TrackDocument.TrackOrigin.HELLBENDER) {
            int g = indexOfLine(lines, "!New ground additions");
            if (g >= 0 && g + 3 < lines.size()) {
                String crs = lines.get(g + 2).trim();
                String glt = lines.get(g + 3).trim();
                if (!crs.isEmpty() && !crs.equalsIgnoreCase("null")) {
                    document.getFlightAuxiliaryResources().add(upper(crs));
                }
                if (!glt.isEmpty() && !glt.equalsIgnoreCase("null")) {
                    document.getFlightAuxiliaryResources().add(upper(glt));
                }
            }
        }
    }

    private static String displayNameForLvlEntry(byte[] lvlBytes, PodArchive.Entry entry) {
        return displayNameForLvlLines(linesFromSitBytes(lvlBytes), entry);
    }

    /** Tunnel interior levels reference a {@code .TNL} in the slot that normally holds terrain {@code .RAW}. */
    private static boolean isTunnelFlightLvl(byte[] lvlBytes) {
        List<String> lines = linesFromSitBytes(lvlBytes);
        if (lines.size() < 3) {
            return false;
        }
        String slot2 = lines.get(2).trim().toUpperCase(Locale.ROOT);
        return slot2.endsWith(".TNL");
    }

    private static String displayNameForLvlLines(List<String> lines, PodArchive.Entry entry) {
        if (lines.size() > 1) {
            String hint = lines.get(1).trim();
            if (!hint.isEmpty() && !hint.equalsIgnoreCase("null")) {
                int dot = hint.lastIndexOf('.');
                String base = dot > 0 ? hint.substring(0, dot) : hint;
                if (!base.isBlank() && !base.equalsIgnoreCase("null")) {
                    return base;
                }
            }
        }
        return prettyLvlEntryTitle(entry);
    }

    private static String prettyLvlEntryTitle(PodArchive.Entry entry) {
        String name = entry.title();
        String upper = name.toUpperCase(Locale.ROOT);
        if (upper.endsWith(".LVL")) {
            name = name.substring(0, name.length() - 4);
        }
        return name;
    }

    private static TrackDocument.TrackOrigin resolveEmbeddedTrackOrigin(
            TrackDocument.TrackOrigin preambleOrigin, TrackDocument.TrackOrigin magicOrigin) {
        if (preambleOrigin == TrackDocument.TrackOrigin.CPR) {
            return TrackDocument.TrackOrigin.CPR;
        }
        if (preambleOrigin == TrackDocument.TrackOrigin.MTM2) {
            return TrackDocument.TrackOrigin.MTM2;
        }
        if (preambleOrigin == TrackDocument.TrackOrigin.MTM1) {
            return magicOrigin == TrackDocument.TrackOrigin.MTM2
                    ? TrackDocument.TrackOrigin.MTM2
                    : TrackDocument.TrackOrigin.MTM1;
        }
        if (magicOrigin != TrackDocument.TrackOrigin.UNKNOWN) {
            return magicOrigin;
        }
        return TrackDocument.TrackOrigin.MTM2;
    }

    private void parseSit(TrackDocument document, PodArchive archive, PodArchive.Entry sitEntry) throws IOException {
        List<String> lines = toLines(archive.getEntryBytes(sitEntry));
        if (lines.isEmpty()) {
            throw new IOException("SIT entry is empty: " + sitEntry.name());
        }

        document.setTrackOrigin(SitTrackOriginDetector.fromSitLines(lines));

        String lvlName = upper(lines.get(0));
        document.setPrefix(prefixFromName(lvlName));

        archive.findEntry(lvlName)
                .or(() -> archive.findEntryByTitle(lvlName))
                .ifPresent(entry -> parseLvl(document, archive, entry));

        readValueAfterLabel(lines, "!Race Track Name").ifPresent(document::setTrackName);
        readValueAfterLabel(lines, "Race Track Locale").ifPresent(document::setLocaleName);
        readValueAfterLabel(lines, "Track Race Type")
                .map(Integer::parseInt)
                .map(TrackType::fromLegacyValue)
                .ifPresent(document::setTrackType);

        readValueAfterLabel(lines, "Track Logo .BMP file")
                .map(this::upper)
                .flatMap(archive::findEntryByTitle)
                .map(archive::getEntryBytes)
                .ifPresent(document::setSmallBitmap);
        readValueAfterLabel(lines, "Track Map .BMP file")
                .map(this::upper)
                .flatMap(archive::findEntryByTitle)
                .map(archive::getEntryBytes)
                .ifPresent(document::setLargeBitmap);

        int ambientIndex = indexOfLine(lines, "!ambient sound,track length,weather mask");
        if (ambientIndex >= 0 && ambientIndex + 1 < lines.size()) {
            String[] parts = lines.get(ambientIndex + 1).split(",", -1);
            if (parts.length >= 3) {
                document.setVersionFlags(document.getVersionFlags() | 0x00000001);
                document.setAmbientSound(parseInt(parts[0], document.getAmbientSound()));
                document.setWeatherMask(parseInt(parts[2], document.getWeatherMask()));
            }
        }

        progress("Reading truck definitions", 55);
        parsePrimaryTruck(document, lines);
        parseVehicles(document, lines);
        progress("Reading ramp boxes", 65);
        parseRamps(document, archive, lines);
        progress("Reading box objects", 72);
        parseBoxes(document, archive, lines);
        progress("Reading courses", 82);
        parseCourses(document, lines);
        progress("Reading stadium data", 88);
        parseStadium(document, archive, lines);
        progress("Reading backdrop", 92);
        parseBackdrop(document, archive, lines);
    }

    private void parseLvl(TrackDocument document, PodArchive archive, PodArchive.Entry lvlEntry) {
        progress("Reading level data", 18);
        List<String> lines = toLines(archive.getEntryBytes(lvlEntry));
        if (lines.size() < 22) {
            return;
        }

        resolveByTitle(archive, lines.get(1)).map(archive::getEntryBytes).ifPresent(document::setTextData);

        resolveDataEntry(archive, lines.get(2)).ifPresent(entry -> {
            document.getTerrain().setRawName(upper(lines.get(2)));
            document.getTerrain().setRawData(archive.getEntryBytes(entry));
        });
        resolveByTitle(archive, lines.get(3)).ifPresent(entry -> {
            document.getTerrain().setClrName(upper(lines.get(3)));
            document.getTerrain().setClrData(archive.getEntryBytes(entry));
        });
        resolveByTitle(archive, lines.get(4)).ifPresent(entry -> {
            document.getPalette().setName(entry.name());
            document.getPalette().setActData(archive.getEntryBytes(entry));
            String fogMapName = upper(entry.name().replace(".ACT", ".MAP"));
            archive.findEntry("FOG\\" + fogMapName.substring(fogMapName.lastIndexOf('\\') + 1))
                    .or(() -> archive.findEntryByTitle(fogMapName))
                    .map(archive::getEntryBytes)
                    .ifPresent(document::setFogMap);
        });

        progress("Reading terrain and palette", 28);
        resolveByTitle(archive, lines.get(5)).ifPresent(entry -> parseTex(document, archive, entry));
        String ttyName = upper(lines.get(5)).replace(".TEX", ".TTY");
        resolveByTitle(archive, ttyName).ifPresent(entry -> parseTty(document, archive, entry));

        resolveByTitle(archive, lines.get(14)).map(archive::getEntryBytes).ifPresent(document::setMusicData);
        resolveByTitle(archive, lines.get(15)).map(archive::getEntryBytes).ifPresent(document::setFogFog);
        resolveByTitle(archive, lines.get(16)).ifPresent(entry -> {
            document.getTerrain().setLteName(upper(lines.get(16)));
            document.getTerrain().setLteData(archive.getEntryBytes(entry));
        });

        document.setSunVector(parseIntegerTriplet(lines.get(17), document.getSunVector()));
        document.setShadowIntensity(parseInt(lines.get(18), document.getShadowIntensity()));
        document.setSunPosition(parseIntegerTriplet(lines.get(19), document.getSunPosition()));
        document.setSunIntensity(parseInt(lines.get(20), document.getSunIntensity()));
        document.setLevelValue(parseInt(lines.get(21), document.getLevelValue()));

        int waterIndex = indexOfLine(lines, "!waterHeight");
        if (waterIndex >= 0 && waterIndex + 1 < lines.size()) {
            document.setWaterLevel(parseInt(lines.get(waterIndex + 1), document.getWaterLevel()) / 4);
        }

        TrackDocument.TrackTerrain.applyBlobInference(
                document.getTerrain(),
                document.getTerrain().getClrData(),
                document.getTerrain().getLteData());

        loadGroundBoxes(document, archive, lines.get(2));
        loadRaceTrackLayer(document, archive, lines.get(2));
    }

    private void parseTex(TrackDocument document, PodArchive archive, PodArchive.Entry texEntry) {
        List<String> lines = toLines(archive.getEntryBytes(texEntry));
        int textureCount = parseInt(lines.isEmpty() ? "0" : lines.get(0), 0);
        for (int i = 0; i < textureCount && i + 1 < lines.size(); i++) {
            String textureName = upper(lines.get(i + 1));
            progress("Loading texture " + textureName, scaleProgress(i, textureCount, 30, 52));
            TrackTexture texture = findOrCreateTexture(document.getTextures(), textureName, false);
            resolveByTitle(archive, textureName).ifPresent(entry -> {
                texture.setName(entry.name());
                texture.setData(archive.getEntryBytes(entry));
                if (entry.length() == 4096) {
                    texture.setWidth(64);
                    texture.setHeight(64);
                } else if (entry.length() == 65536) {
                    texture.setWidth(256);
                    texture.setHeight(256);
                }
                remapTextureToTrackPalette(document, archive, texture);
            });
        }
    }

    private void parseTty(TrackDocument document, PodArchive archive, PodArchive.Entry ttyEntry) {
        List<String> lines = toLines(archive.getEntryBytes(ttyEntry));
        int count = parseInt(lines.isEmpty() ? "0" : lines.get(0), 0);
        for (int i = 0; i < count && i + 1 < lines.size(); i++) {
            String line = upper(lines.get(i + 1));
            int comma = line.indexOf(',');
            if (comma < 0) {
                continue;
            }
            String textureName = line.substring(0, comma);
            int value = parseInt(line.substring(comma + 1), 0);
            TrackTexture texture = findOrCreateTexture(document.getTextures(), textureName, false);
            texture.setType(value / 100);
            texture.setDepth(value % 100);
        }
    }

    private void loadRaceTrackLayer(TrackDocument document, PodArchive archive, String rawName) {
        String trkName = replaceExtension(rawName, ".TRK");
        resolveDataEntry(archive, trkName).ifPresent(entry -> parseRaceTrackLayer(document, archive, entry));
    }

    private void parseRaceTrackLayer(TrackDocument document, PodArchive archive, PodArchive.Entry trkEntry) {
        List<String> lines = toLines(archive.getEntryBytes(trkEntry));
        int countLabel = indexOfLine(lines, "CRaceTrack.trackCount");
        if (countLabel < 0 || countLabel + 1 >= lines.size()) {
            return;
        }

        String textureTableName = replaceExtension(trkEntry.title(), ".TTX");
        resolveDataEntry(archive, textureTableName).ifPresent(entry -> parseRaceTrackTextures(document, archive, entry));

        int surfaceCount = parseInt(lines.get(countLabel + 1), 0);
        int cursor = indexOfLine(lines, "pointCount", countLabel + 2);
        for (int i = 0; i < surfaceCount && cursor >= 0 && cursor < lines.size(); i++) {
            ParseSurfaceResult parsed = parseRaceTrackSurface(lines, cursor);
            if (parsed == null) {
                return;
            }
            document.getRaceTrackSurfaces().add(parsed.surface());
            cursor = parsed.nextIndex();
        }
    }

    private void parseRaceTrackTextures(TrackDocument document, PodArchive archive, PodArchive.Entry ttxEntry) {
        List<String> lines = toLines(archive.getEntryBytes(ttxEntry));
        int textureCount = parseInt(lines.isEmpty() ? "0" : lines.get(0), 0);
        for (int i = 0; i < textureCount && i + 1 < lines.size(); i++) {
            String[] parts = lines.get(i + 1).split(",", -1);
            if (parts.length < 1 || parts[0].isBlank()) {
                continue;
            }
            RaceTrackTexture texture = new RaceTrackTexture();
            texture.setName(upper(parts[0]));
            texture.setFlags(parts.length > 1 ? parseInt(parts[1], 0) : 0);
            document.getRaceTrackTextures().add(texture);

            TrackTexture trackTexture = findOrCreateTexture(document.getTextures(), texture.getName(), false);
            resolveByTitle(archive, texture.getName()).ifPresent(entry -> {
                trackTexture.setName(entry.name());
                trackTexture.setData(archive.getEntryBytes(entry));
                if (entry.length() == 4096) {
                    trackTexture.setWidth(64);
                    trackTexture.setHeight(64);
                } else if (entry.length() == 65536) {
                    trackTexture.setWidth(256);
                    trackTexture.setHeight(256);
                }
                remapTextureToTrackPalette(document, archive, trackTexture);
            });
        }
    }

    private ParseSurfaceResult parseRaceTrackSurface(List<String> lines, int cursor) {
        if (cursor + 8 >= lines.size() || !"pointCount".equals(lines.get(cursor))) {
            return null;
        }
        int pointCount = parseInt(lines.get(cursor + 1), -1);
        int segmentCount = readIntAfterLabel(lines, cursor + 2, "segmentCount", -1);
        int curveFlag = readIntAfterLabel(lines, cursor + 4, "curveFlag", 0);
        if (pointCount <= 0 || segmentCount <= 0 || cursor + 8 >= lines.size()) {
            return null;
        }

        RaceTrackSurface surface = new RaceTrackSurface();
        surface.setCurveFlag(curveFlag);
        surface.setAnchor(parseFloatTriplet(lines.get(cursor + 7)));

        int index = cursor + 8;
        if (index >= lines.size() || !"type".equals(lines.get(index))) {
            return null;
        }
        index++;
        surface.setSegmentTypes(readIntList(lines, index, segmentCount));
        index += segmentCount;

        if (index >= lines.size() || !"plist".equals(lines.get(index))) {
            return null;
        }
        index++;
        surface.setPoints(readFloatTriplets(lines, index, pointCount));
        index += pointCount;

        if (index >= lines.size() || !"!texture".equals(lines.get(index))) {
            return null;
        }
        index++;
        int[] textureIndexes = new int[segmentCount];
        int[][] textureCoordinates = new int[segmentCount][];
        for (int i = 0; i < segmentCount && index + i < lines.size(); i++) {
            int[] values = parseIntegerList(lines.get(index + i));
            textureIndexes[i] = values.length > 0 ? values[0] : 0;
            textureCoordinates[i] = values;
        }
        surface.setTextureIndexes(textureIndexes);
        surface.setTextureCoordinates(textureCoordinates);
        index += segmentCount;

        if (index >= lines.size() || !"wallType".equals(lines.get(index))) {
            return null;
        }
        index++;
        surface.setWallTypes(readIntList(lines, index, pointCount));
        index += pointCount;

        if (index >= lines.size() || !"wallTexture".equals(lines.get(index))) {
            return null;
        }
        index++;
        int[][] wallTextures = new int[pointCount][];
        for (int i = 0; i < pointCount && index + i < lines.size(); i++) {
            wallTextures[i] = parseIntegerList(lines.get(index + i));
        }
        surface.setWallTextures(wallTextures);
        index += pointCount;

        if (index + 1 >= lines.size() || !"h".equals(lines.get(index))) {
            return null;
        }
        surface.setNormal(parseFloatTriplet(lines.get(index + 1)));
        index += 2;

        if (index >= lines.size() || !"pointOffset".equals(lines.get(index))) {
            return null;
        }
        index++;
        surface.setPointOffsets(readFloatList(lines, index, pointCount));
        index += pointCount;

        if (index + 9 >= lines.size() || !lines.get(index).equals("!altitude")) {
            return null;
        }
        surface.setAltitude(parseFloat(lines.get(index + 1), 0f));
        surface.setGrade(readFloatAfterLabel(lines, index + 2, "grade", 0f));
        surface.setInterpolatedGrade(readFloatAfterLabel(lines, index + 4, "%interpGrade", 0f));
        float[] widths = parseFloatList(lines.get(index + 7), 2);
        surface.setWidth(widths.length > 0 ? widths[0] : 0f);
        surface.setInterpolatedWidth(widths.length > 1 ? widths[1] : surface.getWidth());
        index += 8;

        if (index >= lines.size() || !"^heightOffset".equals(lines.get(index))) {
            return null;
        }
        index++;
        surface.setHeightOffsets(readFloatList(lines, index, pointCount));
        return new ParseSurfaceResult(surface, index + pointCount);
    }

    private void parsePrimaryTruck(TrackDocument document, List<String> lines) {
        int start = indexOfLine(lines, "*** Your Truck (Not used anymore) ***");
        if (start < 0) {
            return;
        }
        TrackTruck truck = new TrackTruck();
        parseTruckBlock(document, lines, start + 1, truck, false);
        document.getTrucks().add(truck);
    }

    private void parseVehicles(TrackDocument document, List<String> lines) {
        int section = indexOfLine(lines, "*** Vehicles ***");
        if (section < 0 || section + 1 >= lines.size()) {
            return;
        }
        int nVehicles = parseInt(lines.get(section + 1), 0);
        int cursor = section + 2;
        for (int i = 0; i < nVehicles; i++) {
            cursor = nextBlockStart(lines, cursor);
            if (cursor < 0) {
                return;
            }
            TrackTruck truck = new TrackTruck();
            parseTruckBlock(document, lines, cursor, truck, true);
            document.getTrucks().add(truck);
            cursor++;
        }
    }

    private void parseTruckBlock(TrackDocument document, List<String> lines, int blockStart, TrackTruck truck, boolean includeCourse) {
        int truckFileLabel = indexOfLine(lines, "truckFile", blockStart);
        if (truckFileLabel >= 0 && truckFileLabel + 1 < lines.size()) {
            truck.setName(lines.get(truckFileLabel + 1));
        }
        int iposLabel = indexOfLine(lines, "ipos", blockStart);
        if (iposLabel >= 0 && iposLabel + 1 < lines.size()) {
            truck.setPosition(parseLegacyWorldTriplet(document, lines.get(iposLabel + 1)));
        }
        int angleLabel = indexOfLine(lines, "theta,phi,psi", blockStart);
        if (angleLabel >= 0 && angleLabel + 1 < lines.size()) {
            float[] angles = parseFloatTriplet(lines.get(angleLabel + 1));
            truck.setTheta(angles[0]);
            truck.setPhi(angles[1]);
            truck.setPsi(angles[2]);
        }
        if (includeCourse) {
            int courseLabel = indexOfLinePrefix(lines, "!ap.courseToFollow", blockStart);
            if (courseLabel >= 0 && courseLabel + 1 < lines.size()) {
                truck.setCourse(parseInt(lines.get(courseLabel + 1), 0));
            }
        }
    }

    private void parseRamps(TrackDocument document, PodArchive archive, List<String> lines) {
        int section = indexOfLine(lines, "*** Ramps ***");
        if (section < 0 || section + 1 >= lines.size()) {
            return;
        }
        int count = parseInt(lines.get(section + 1), 0);
        parseBoxSection(document, archive, lines, section + 2, count, true);
    }

    private void parseBoxes(TrackDocument document, PodArchive archive, List<String> lines) {
        int section = indexOfLine(lines, "*** Boxes ***");
        if (section < 0 || section + 1 >= lines.size()) {
            return;
        }
        int count = parseInt(lines.get(section + 1), 0);
        parseBoxSection(document, archive, lines, section + 2, count, false);
    }

    private void parseBoxSection(
            TrackDocument document,
            PodArchive archive,
            List<String> lines,
            int startCursor,
            int count,
            boolean ramps) {
        int checkpointSequence = 0;
        int cursor = startCursor;
        for (int i = 0; i < count; i++) {
            cursor = nextBlockStart(lines, cursor);
            if (cursor < 0) {
                return;
            }
            TrackBox box = new TrackBox();
            int iposLabel = indexOfLine(lines, "ipos", cursor);
            if (iposLabel >= 0 && iposLabel + 1 < lines.size()) {
                int[] position = parseLegacyWorldTriplet(document, lines.get(iposLabel + 1));
                box.setPosition(position);
                box.setzFraction(parseLegacyZFraction(document, lines.get(iposLabel + 1), position[2]));
            }
            int anglesLabel = indexOfLine(lines, "theta,phi,psi", cursor);
            if (anglesLabel >= 0 && anglesLabel + 1 < lines.size()) {
                float[] angles = parseFloatTriplet(lines.get(anglesLabel + 1));
                box.setTheta(angles[0]);
                box.setPhi(angles[1]);
                box.setPsi(angles[2]);
            }

            int modelLabel = indexOfLine(lines, "model", cursor);
            int dimensionsLabel = indexOfLine(lines, "length,width,height", cursor);
            if (modelLabel >= 0 && modelLabel + 1 < lines.size() && (dimensionsLabel < 0 || modelLabel < dimensionsLabel)) {
                String modelName = upper(lines.get(modelLabel + 1));
                box.setModelName(modelName);
                hydrateModelStub(document, archive, modelName, false);
            } else if (dimensionsLabel >= 0 && dimensionsLabel + 1 < lines.size()) {
                float[] size = parseFloatTriplet(lines.get(dimensionsLabel + 1));
                box.setLength((int) size[0]);
                box.setWidth((int) size[1]);
                box.setHeight((int) size[2]);
            }

            int massLabel = indexOfLine(lines, "mass", cursor);
            if (massLabel >= 0 && massLabel + 1 < lines.size()) {
                box.setMass(parseFloat(lines.get(massLabel + 1), 0f));
            }
            int bvelLabel = indexOfLine(lines, "bvel", cursor);
            if (bvelLabel >= 0 && bvelLabel + 1 < lines.size()) {
                float[] raw = parseFloatTriplet(lines.get(bvelLabel + 1));
                box.setBvel(new float[] { raw[0], raw[2], raw[1] });
            }
            int pqrLabel = indexOfLine(lines, "p,q,r", cursor);
            if (pqrLabel >= 0 && pqrLabel + 1 < lines.size()) {
                float[] pqr = parseFloatTriplet(lines.get(pqrLabel + 1));
                box.setP(pqr[0]);
                box.setQ(pqr[1]);
                box.setR(pqr[2]);
            }

            if (ramps) {
                box.setType(99);
            } else {
                int typeFlagsLabel = indexOfLine(lines, "!type,flags", cursor);
                if (typeFlagsLabel >= 0 && typeFlagsLabel + 1 < lines.size()) {
                    String[] parts = lines.get(typeFlagsLabel + 1).split(",", -1);
                    box.setType(parts.length > 0 ? parseInt(parts[0], 0) : 0);
                    box.setFlags(parts.length > 1 ? parseInt(parts[1], 0) : 0);
                    if (box.getType() == 6) {
                        box.setCheckpointSequence(checkpointSequence++);
                    }
                }
                int priorityLabel = indexOfLine(lines, "priority", cursor);
                if (priorityLabel >= 0 && priorityLabel + 1 < lines.size()) {
                    box.setPriority(parseInt(lines.get(priorityLabel + 1), 0));
                }
            }
            document.getBoxes().add(box);
            cursor++;
        }
    }

    private void parseCourses(TrackDocument document, List<String> lines) {
        int courseSection = indexOfLine(lines, "*** Course ***");
        if (courseSection >= 0 && courseSection + 2 < lines.size()) {
            int primaryCount = parseLeadingInt(lines.get(courseSection + 2), 0);
            parseCourseBlocks(document, lines, courseSection + 3, primaryCount, document.getPrimaryCourse());
        }

        int extSection = indexOfLine(lines, "@*********** Extended Course Definitions *************");
        if (extSection < 0 || extSection + 1 >= lines.size()) {
            return;
        }

        int cursor = extSection + 2;
        int nextCourses = parseInt(lines.get(extSection + 1), 0);
        for (int i = 0; i < nextCourses && cursor < lines.size(); i++) {
            TrackCourse course = new TrackCourse();
            if (cursor + 1 >= lines.size()) {
                break;
            }
            int count = parseLeadingInt(lines.get(cursor + 1), 0);
            cursor = parseCourseBlocks(document, lines, cursor + 2, count, course);
            if (!course.getSegments().isEmpty()) {
                document.getExtendedCourses().add(course);
            }
        }
    }

    private int parseCourseBlocks(TrackDocument document, List<String> lines, int startCursor, int count, TrackCourse course) {
        int cursor = startCursor;
        for (int i = 0; i < count; i++) {
            cursor = nextBlockStart(lines, cursor);
            if (cursor < 0) {
                return lines.size();
            }
            TrackCourseSegment segment = new TrackCourseSegment();
            int cstartLabel = indexOfLine(lines, "cstart", cursor);
            if (cstartLabel >= 0 && cstartLabel + 1 < lines.size()) {
                segment.setStart(parseLegacyWorldTriplet(document, lines.get(cstartLabel + 1)));
            }
            int cendLabel = indexOfLine(lines, "cend", cursor);
            if (cendLabel >= 0 && cendLabel + 1 < lines.size()) {
                segment.setEnd(parseLegacyWorldTriplet(document, lines.get(cendLabel + 1)));
            }
            int speedWidthLabel = indexOfLine(lines, "&cSpeedLimit,cTrackWidth", cursor);
            if (speedWidthLabel >= 0 && speedWidthLabel + 1 < lines.size()) {
                String[] parts = lines.get(speedWidthLabel + 1).split(",", -1);
                segment.setSpeedLimit(parts.length > 0 ? (int) parseFloat(parts[0], 0f) : 0);
                segment.setTrackWidth(parts.length > 1 ? (int) parseFloat(parts[1], 0f) : 0);
            }
            course.getSegments().add(segment);
            cursor++;
        }
        return cursor;
    }

    private void parseStadium(TrackDocument document, PodArchive archive, List<String> lines) {
        int section = indexOfLine(lines, "*** Stadium ***");
        if (section < 0 || section + 2 >= lines.size()) {
            return;
        }
        String header = lines.get(section + 1);
        String value = lines.get(section + 2);
        if (header.startsWith("!stadiumFlag") || header.startsWith("stadiumFlag")) {
            String[] parts = value.split(",", -1);
            if (parts.length > 0 && parseInt(parts[0], 0) != 0) {
                document.getArena().setArena(true);
                if (parts.length >= 5) {
                    document.getArena().setX(parseInt(parts[1], document.getArena().getX()));
                    document.getArena().setY(parseInt(parts[2], document.getArena().getY()));
                    document.getArena().setSx(parseInt(parts[3], document.getArena().getSx()));
                    document.getArena().setSy(parseInt(parts[4], document.getArena().getSy()));
                }
                if (parts.length >= 6) {
                    document.setBackdrop(hydrateModelStub(document, archive, upper(parts[5]), true));
                } else if (parts.length >= 2) {
                    document.setBackdrop(hydrateModelStub(document, archive, upper(parts[1]), true));
                }
            }
        }
    }

    private void parseBackdrop(TrackDocument document, PodArchive archive, List<String> lines) {
        if (document.getArena().isArena()) {
            return;
        }
        int section = indexOfLine(lines, "*** Backdrop ***");
        if (section < 0 || section + 4 >= lines.size()) {
            return;
        }
        String countLine = lines.get(section + 2);
        int comma = countLine.indexOf(',');
        int backdropCount = comma >= 0 ? parseInt(countLine.substring(comma + 1), 0) : 0;
        if (backdropCount < 1) {
            return;
        }
        String modelName = upper(lines.get(section + 4));
        if (!modelName.isBlank()) {
            document.setBackdrop(hydrateModelStub(document, archive, modelName, true));
        }
    }

    private TrackModel hydrateModelStub(TrackDocument document, PodArchive archive, String requestedName, boolean backdrop) {
        progress((backdrop ? "Loading backdrop model " : "Loading model ") + requestedName, backdrop ? 93 : 76);
        TrackModel model = findOrCreateModel(document, requestedName);
        resolveByTitle(archive, requestedName).ifPresent(entry -> {
            String canonical = TrackDocument.modelBasenameKey(entry.name());
            model.setName(canonical.isBlank() ? entry.name() : canonical);
            model.setData(archive.getEntryBytes(entry));
            try {
                modelDecoder.decodeInto(model);
                registerModelTextureReferences(document, archive, model);
            } catch (IOException ex) {
                throw new IllegalStateException("Failed to decode model " + entry.name(), ex);
            }
        });
        model.setBackdrop(backdrop);
        return model;
    }

    private void registerModelTextureReferences(TrackDocument document, PodArchive archive, TrackModel model) {
        for (var polygon : model.getPolygons()) {
            if (polygon.textureName() != null && !polygon.textureName().isBlank()) {
                hydrateModelTexture(document, archive, polygon.textureName());
            }
        }
        for (String animatedTextureName : model.getAnimatedTextureNames()) {
            if (!animatedTextureName.isBlank()) {
                hydrateModelTexture(document, archive, animatedTextureName);
            }
        }
    }

    private void hydrateModelTexture(TrackDocument document, PodArchive archive, String requestedName) {
        TrackTexture texture = findOrCreateTexture(document.getModelTextures(), upper(requestedName), true);
        resolveByTitle(archive, requestedName).ifPresent(entry -> {
            texture.setName(entry.name());
            texture.setData(archive.getEntryBytes(entry));
            if (entry.length() == 4096) {
                texture.setWidth(64);
                texture.setHeight(64);
            } else if (entry.length() == 65536) {
                texture.setWidth(256);
                texture.setHeight(256);
            }
            remapTextureToTrackPalette(document, archive, texture);
        });
    }

    private void loadGroundBoxes(TrackDocument document, PodArchive archive, String rawName) {
        progress("Reading ground box layers", 42);
        String ra0Name = replaceExtension(rawName, ".RA0");
        String ra1Name = replaceExtension(rawName, ".RA1");
        String cl0Name = replaceExtension(rawName, ".CL0");

        Optional<PodArchive.Entry> ra0Entry = resolveDataEntry(archive, ra0Name);
        Optional<PodArchive.Entry> ra1Entry = resolveDataEntry(archive, ra1Name);
        Optional<PodArchive.Entry> cl0Entry = resolveDataEntry(archive, cl0Name);
        if (ra0Entry.isEmpty() || ra1Entry.isEmpty() || cl0Entry.isEmpty()) {
            return;
        }

        byte[] ra0 = archive.getEntryBytes(ra0Entry.get());
        byte[] ra1 = archive.getEntryBytes(ra1Entry.get());
        byte[] cl0 = archive.getEntryBytes(cl0Entry.get());
        int grid = document.getTerrain().getGridSize();
        int cells = grid * grid;
        if (ra0.length < cells || ra1.length < cells || cl0.length < cells * 12L) {
            return;
        }

        document.setRa0(ra0);
        document.setRa1(ra1);
        document.getGroundBoxes().clear();

        for (int y = 0; y < grid; y++) {
            if ((y & 31) == 0) {
                progress("Building ground boxes", 43 + Math.round((y / (float) Math.max(1, grid - 1)) * 7.0f));
            }
            for (int x = 0; x < grid; x++) {
                int index = x + y * grid;
                int upper = Byte.toUnsignedInt(ra1[index]);
                if (upper < 1) {
                    continue;
                }

                TrackGroundBox groundBox = new TrackGroundBox();
                groundBox.setX(x);
                groundBox.setY(y);
                groundBox.setWidth(1);
                groundBox.setHeight(1);
                groundBox.setLower(Byte.toUnsignedInt(ra0[index]));
                groundBox.setUpper(upper);
                groundBox.setMidX((x << 6) + 32);
                groundBox.setMidY((y << 6) + 32);
                groundBox.setMidZ((groundBox.getLower() + groundBox.getUpper()) >> 1);

                int[] faceTexture = new int[6];
                int cl0Offset = index * 12;
                for (int face = 0; face < faceTexture.length; face++) {
                    int offset = cl0Offset + face * 2;
                    faceTexture[face] = Byte.toUnsignedInt(cl0[offset]) | (Byte.toUnsignedInt(cl0[offset + 1]) << 8);
                }
                groundBox.setFaceTexture(faceTexture);
                document.getGroundBoxes().add(groundBox);
            }
        }
    }

    private void remapTextureToTrackPalette(TrackDocument document, PodArchive archive, TrackTexture texture) {
        byte[] targetPalette = document.getPalette().getActData();
        byte[] data = texture.getData();
        if (targetPalette == null
                || targetPalette.length < LEGACY_PALETTE_SIZE
                || data == null
                || texture.getWidth() < 1
                || texture.getHeight() < 1) {
            return;
        }

        byte[] sourcePalette = resolveTexturePalette(archive, texture.getName());
        byte[] pixelMap = new byte[256];
        for (int i = 0; i < 256; i++) {
            int sourceR = Byte.toUnsignedInt(sourcePalette[i * 3]);
            int sourceG = Byte.toUnsignedInt(sourcePalette[i * 3 + 1]);
            int sourceB = Byte.toUnsignedInt(sourcePalette[i * 3 + 2]);
            int bestMatch = 0;
            int bestDistance = Integer.MAX_VALUE;
            for (int j = 0; j < LEGACY_RENDERABLE_PALETTE_COLORS; j++) {
                int dr = Byte.toUnsignedInt(targetPalette[j * 3]) - sourceR;
                int dg = Byte.toUnsignedInt(targetPalette[j * 3 + 1]) - sourceG;
                int db = Byte.toUnsignedInt(targetPalette[j * 3 + 2]) - sourceB;
                int distance = dr * dr + dg * dg + db * db;
                if (distance < bestDistance) {
                    bestDistance = distance;
                    bestMatch = j;
                }
            }
            pixelMap[i] = (byte) bestMatch;
        }

        for (int i = 0; i < data.length; i++) {
            data[i] = pixelMap[Byte.toUnsignedInt(data[i])];
        }
    }

    private byte[] resolveTexturePalette(PodArchive archive, String textureName) {
        String actName = replaceExtension(textureName, ".ACT");
        return resolveByTitle(archive, actName)
                .map(archive::getEntryBytes)
                .filter(bytes -> bytes.length >= LEGACY_PALETTE_SIZE)
                .orElse(DEFAULT_TEXTURE_PALETTE);
    }

    private Optional<PodArchive.Entry> resolveDataEntry(PodArchive archive, String title) {
        String upper = upper(title);
        return archive.findEntry("DATA\\" + upper).or(() -> archive.findEntryByTitle(upper));
    }

    private Optional<PodArchive.Entry> resolveByTitle(PodArchive archive, String title) {
        String upper = upper(title);
        return archive.findEntry(upper).or(() -> archive.findEntryByTitle(upper));
    }

    private TrackTexture findOrCreateTexture(List<TrackTexture> textures, String textureName, boolean modelTexture) {
        String normalizedName = normalizeResourceKey(textureName);
        for (TrackTexture texture : textures) {
            if (normalizeResourceKey(texture.getName()).equals(normalizedName)) {
                return texture;
            }
        }
        TrackTexture texture = new TrackTexture();
        texture.setName(textureName);
        texture.setModelTexture(modelTexture);
        textures.add(texture);
        return texture;
    }

    private TrackModel findOrCreateModel(TrackDocument document, String modelName) {
        String normalizedName = normalizeResourceKey(modelName);
        for (TrackModel model : document.getModels()) {
            if (normalizeResourceKey(model.getName()).equals(normalizedName)) {
                return model;
            }
        }
        TrackModel model = new TrackModel();
        model.setName(modelName);
        document.getModels().add(model);
        return model;
    }

    private List<String> toLines(byte[] data) {
        String text = new String(data, StandardCharsets.ISO_8859_1);
        return Arrays.stream(text.split("\n", -1))
                .map(line -> line.endsWith("\r") ? line.substring(0, line.length() - 1) : line)
                .toList();
    }

    private Optional<String> readValueAfterLabel(List<String> lines, String label) {
        int index = indexOfLine(lines, label);
        if (index >= 0 && index + 1 < lines.size()) {
            return Optional.of(lines.get(index + 1));
        }
        return Optional.empty();
    }

    private int indexOfLine(List<String> lines, String value) {
        return indexOfLine(lines, value, 0);
    }

    private int indexOfLine(List<String> lines, String value, int startIndex) {
        for (int i = Math.max(0, startIndex); i < lines.size(); i++) {
            if (lines.get(i).equals(value)) {
                return i;
            }
        }
        return -1;
    }

    private int indexOfLinePrefix(List<String> lines, String prefix, int startIndex) {
        for (int i = Math.max(0, startIndex); i < lines.size(); i++) {
            if (lines.get(i).startsWith(prefix)) {
                return i;
            }
        }
        return -1;
    }

    private int nextBlockStart(List<String> lines, int startIndex) {
        for (int i = Math.max(0, startIndex); i < lines.size(); i++) {
            if (lines.get(i).startsWith("********")) {
                return i;
            }
        }
        return -1;
    }

    private int[] parseLegacyWorldTriplet(TrackDocument document, String value) {
        String[] parts = value.split(",", -1);
        int[] result = new int[3];
        float verticalDivisor = legacyVerticalDivisor(document);
        if (parts.length >= 3) {
            int x = 2 * (int) parseFloat(parts[0], 0f);
            int z = (int) (parseFloat(parts[1], 0f) / verticalDivisor);
            int y = 2 * (int) parseFloat(parts[2], 0f);
            if (x < 0) {
                x += 16384;
            }
            if (y < 0) {
                y += 16384;
            }
            result[0] = x;
            result[1] = y;
            result[2] = z;
        }
        return result;
    }

    private short parseLegacyZFraction(TrackDocument document, String value, int wholeZ) {
        String[] parts = value.split(",", -1);
        if (parts.length < 2) {
            return 0;
        }
        float scaledZ = parseFloat(parts[1], 0f) / legacyVerticalDivisor(document);
        return (short) (256.0f * (scaledZ - wholeZ));
    }

    private float legacyVerticalDivisor(TrackDocument document) {
        // CPR PODs with 16-bit RAW use a taller source height scale in SIT/LVL world triplets.
        // Dividing the middle component by 4 (instead of 2) keeps boxes/courses aligned to terrain.
        return document.getTerrain().getRawBytesPerCell() == 2 ? 4.0f : 2.0f;
    }

    private float[] parseFloatTriplet(String value) {
        String[] parts = value.split(",", -1);
        float[] result = new float[3];
        for (int i = 0; i < Math.min(3, parts.length); i++) {
            result[i] = parseFloat(parts[i], 0f);
        }
        return result;
    }

    private float[][] readFloatTriplets(List<String> lines, int start, int count) {
        float[][] result = new float[count][];
        for (int i = 0; i < count; i++) {
            result[i] = start + i < lines.size() ? parseFloatTriplet(lines.get(start + i)) : new float[3];
        }
        return result;
    }

    private int[] readIntList(List<String> lines, int start, int count) {
        int[] result = new int[count];
        for (int i = 0; i < count && start + i < lines.size(); i++) {
            result[i] = parseInt(lines.get(start + i), 0);
        }
        return result;
    }

    private float[] readFloatList(List<String> lines, int start, int count) {
        float[] result = new float[count];
        for (int i = 0; i < count && start + i < lines.size(); i++) {
            result[i] = parseFloat(lines.get(start + i), 0f);
        }
        return result;
    }

    private int[] parseIntegerList(String value) {
        String[] parts = value.split(",", -1);
        int[] result = new int[parts.length];
        for (int i = 0; i < parts.length; i++) {
            result[i] = parseInt(parts[i], 0);
        }
        return result;
    }

    private float[] parseFloatList(String value, int maxCount) {
        String[] parts = value.split(",", -1);
        int count = Math.min(maxCount, parts.length);
        float[] result = new float[count];
        for (int i = 0; i < count; i++) {
            result[i] = parseFloat(parts[i], 0f);
        }
        return result;
    }

    private int readIntAfterLabel(List<String> lines, int labelIndex, String label, int fallback) {
        if (labelIndex >= 0 && labelIndex + 1 < lines.size() && label.equals(lines.get(labelIndex))) {
            return parseInt(lines.get(labelIndex + 1), fallback);
        }
        return fallback;
    }

    private float readFloatAfterLabel(List<String> lines, int labelIndex, String label, float fallback) {
        if (labelIndex >= 0 && labelIndex + 1 < lines.size() && label.equals(lines.get(labelIndex))) {
            return parseFloat(lines.get(labelIndex + 1), fallback);
        }
        return fallback;
    }

    private int[] parseIntegerTriplet(String value, int[] fallback) {
        String[] parts = value.split(",", -1);
        if (parts.length < 3) {
            return fallback;
        }
        return new int[] {
            parseInt(parts[0], fallback[0]),
            parseInt(parts[1], fallback[1]),
            parseInt(parts[2], fallback[2])
        };
    }

    private int parseLeadingInt(String value, int fallback) {
        int comma = value.indexOf(',');
        return parseInt(comma >= 0 ? value.substring(0, comma) : value, fallback);
    }

    private int parseInt(String value, int fallback) {
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    private float parseFloat(String value, float fallback) {
        try {
            return Float.parseFloat(value.trim());
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    private String prefixFromName(String name) {
        String upper = upper(name);
        int dot = upper.indexOf('.');
        String base = dot >= 0 ? upper.substring(0, dot) : upper;
        return base.length() > 8 ? base.substring(0, 8) : base;
    }

    private String replaceExtension(String value, String newExtension) {
        String upper = upper(value);
        int dot = upper.lastIndexOf('.');
        return dot >= 0 ? upper.substring(0, dot) + newExtension : upper + newExtension;
    }

    private String upper(String value) {
        return value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
    }

    private String normalizeResourceKey(String value) {
        String upper = upper(value);
        int slash = Math.max(upper.lastIndexOf('/'), upper.lastIndexOf('\\'));
        return slash >= 0 ? upper.substring(slash + 1) : upper;
    }

    private void progress(String message, int percent) {
        progressListener.onProgress(message, percent);
    }

    private static int scaleProgress(int index, int total, int start, int end) {
        if (total <= 1) {
            return end;
        }
        return start + Math.round((index / (float) (total - 1)) * (end - start));
    }

    private static int indexOfTraxxBinary(byte[] bytes) {
        if (bytes == null || bytes.length < 7) {
            return -1;
        }
        for (int i = 0; i <= bytes.length - 7; i++) {
            if (bytes[i] == 'T'
                    && bytes[i + 1] == 'R'
                    && bytes[i + 2] == 'A'
                    && bytes[i + 3] == 'X'
                    && bytes[i + 4] == 'X'
                    && bytes[i + 5] == 'V'
                    && (bytes[i + 6] == '1' || bytes[i + 6] == '2')) {
                return i;
            }
        }
        return -1;
    }

    private static String displayNameForSitEntry(byte[] sitBytes, PodArchive.Entry entry) {
        int txxStart = indexOfTraxxBinary(sitBytes);
        byte[] textPart = txxStart >= 0 ? Arrays.copyOfRange(sitBytes, 0, txxStart) : sitBytes;
        List<String> lines = linesFromSitBytes(textPart);
        Optional<String> raceName = readLineAfterLabel(lines, "!Race Track Name");
        if (raceName.isPresent()) {
            String trimmed = raceName.get().trim();
            if (!trimmed.isEmpty()) {
                return trimmed;
            }
        }
        return prettySitEntryTitle(entry);
    }

    private static List<String> linesFromSitBytes(byte[] data) {
        String text = new String(data, StandardCharsets.ISO_8859_1);
        return Arrays.stream(text.split("\n", -1))
                .map(line -> line.endsWith("\r") ? line.substring(0, line.length() - 1) : line)
                .toList();
    }

    private static Optional<String> readLineAfterLabel(List<String> lines, String label) {
        int index = indexOfLabelLine(lines, label);
        if (index >= 0 && index + 1 < lines.size()) {
            return Optional.of(lines.get(index + 1));
        }
        return Optional.empty();
    }

    private static int indexOfLabelLine(List<String> lines, String value) {
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).equals(value)) {
                return i;
            }
        }
        return -1;
    }

    private static String prettySitEntryTitle(PodArchive.Entry entry) {
        String name = entry.title();
        String upper = name.toUpperCase(Locale.ROOT);
        if (upper.endsWith(".SIT")) {
            name = name.substring(0, name.length() - 4);
        }
        return name;
    }

    private record ParseSurfaceResult(RaceTrackSurface surface, int nextIndex) {
    }
}
