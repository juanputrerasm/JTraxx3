package com.mtm2.jtraxx.domain.track;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import openphotex.cpr.CprTrack;
import openphotex.terrain.HbCavern;
import openphotex.tv.TvTnl;

/**
 * Portable root domain object derived from the legacy TrackPOD seam.
 *
 * <p>This type intentionally models the track data itself and avoids mixing in
 * any UI or native-platform concerns.
 */
public final class TrackDocument {
    public enum TrackOrigin {
        UNKNOWN,
        MTM1,
        MTM2,
        CPR,
        /**
         * Terminal Velocity, Fury³, and other TV-family titles whose retail POD archives are structurally the same as
         * TV (TRI container + LVL stack); TV and Fury³ cannot be told apart from the archive alone.
         */
        TERMINAL_VELOCITY,
        /** Hellbender: TV-family LVL plus extended trailer lines (cutscenes, ground extensions). */
        HELLBENDER
    }

    private static final int VERSION_MTM2_ONLY = 0x00000001;

    private String sourceName;
    private String comment = "";
    private String prefix = "TRAXX";
    private String trackName = "new track";
    private String localeName = "Traxxville USA";
    private TrackType trackType = TrackType.CIRCUIT;
    private TrackOrigin trackOrigin = TrackOrigin.UNKNOWN;

    private int waterLevel;
    private int versionFlags;
    private int ambientSound = 14;
    private int weatherMask = 0xFFFF;
    private int[] sunVector = new int[] { -46333, -46333, 0 };
    private int shadowIntensity = 32768;
    private int[] sunPosition = new int[] { 32000, -46333, 0 };
    private int sunIntensity = 64000;
    private int levelValue = 255;
    private byte[] fogMap;
    private byte[] fogMix;
    private byte[] fogFog;
    private byte[] fogLte;
    private byte[] smallBitmap;
    private byte[] largeBitmap;
    private byte[] musicData;
    private byte[] textData;
    private final TrackPalette palette = new TrackPalette();
    private final TrackTerrain terrain = new TrackTerrain();
    private final List<TrackTexture> textures = new ArrayList<>();
    private final List<TrackTexture> modelTextures = new ArrayList<>();
    private final List<TrackModel> models = new ArrayList<>();
    private final List<TrackBox> boxes = new ArrayList<>();
    private final TrackCourse primaryCourse = new TrackCourse();
    private final List<TrackCourse> extendedCourses = new ArrayList<>();
    private final List<TrackTruck> trucks = new ArrayList<>();
    private TrackModel backdrop;
    private TrackTexture skyTexture;
    private Integer skyHorizon;
    private final List<TrackGroundBox> groundBoxes = new ArrayList<>();
    private final List<TrackTexture> raceTrackTextures = new ArrayList<>();
    private final List<CprTrack.CprTrackSurface> raceTrackSurfaces = new ArrayList<>();
    private final List<TrackSound> sounds = new ArrayList<>();
    private final List<AnimatedTexture> animatedTextures = new ArrayList<>();
    private final List<TrackTextureTransition> textureTransitions = new ArrayList<>();
    private final ArenaParameters arena = new ArenaParameters();
    private byte[] ra0 = new byte[65536];
    private byte[] ra1 = new byte[65536];
    private TvTnl.TvTunnel tunnel;
    private HbCavern.HbUnderground cavern;
    private final List<String> flightVideoPaths = new ArrayList<>();
    private final List<String> flightAuxiliaryResources = new ArrayList<>();

    public String getSourceName() {
        return sourceName;
    }

    public void setSourceName(String sourceName) {
        this.sourceName = sourceName;
    }

    public String getComment() {
        return comment;
    }

    public void setComment(String comment) {
        this.comment = comment;
    }

    public String getPrefix() {
        return prefix;
    }

    public void setPrefix(String prefix) {
        this.prefix = prefix;
    }

    public String getTrackName() {
        return trackName;
    }

    public void setTrackName(String trackName) {
        this.trackName = trackName;
    }

    public String getLocaleName() {
        return localeName;
    }

    public void setLocaleName(String localeName) {
        this.localeName = localeName;
    }

    public TrackType getTrackType() {
        return trackType;
    }

    public void setTrackType(TrackType trackType) {
        this.trackType = trackType;
    }

    public TrackOrigin getTrackOrigin() {
        return trackOrigin;
    }

    public void setTrackOrigin(TrackOrigin trackOrigin) {
        this.trackOrigin = trackOrigin != null ? trackOrigin : TrackOrigin.UNKNOWN;
    }

    public int getWaterLevel() {
        return waterLevel;
    }

    public void setWaterLevel(int waterLevel) {
        this.waterLevel = waterLevel;
    }

    public int getVersionFlags() {
        return versionFlags;
    }

    public void setVersionFlags(int versionFlags) {
        this.versionFlags = versionFlags;
    }

    /** True for a track meant for MTM2, false for one meant for MTM1. Traxx keeps this in the first version flag. */
    public boolean isMtm2() {
        return switch (trackOrigin) {
            case MTM1 -> false;
            case MTM2 -> true;
            default -> (versionFlags & VERSION_MTM2_ONLY) != 0;
        };
    }

    public void setMtm2(boolean mtm2) {
        trackOrigin = mtm2 ? TrackOrigin.MTM2 : TrackOrigin.MTM1;
        versionFlags = mtm2 ? versionFlags | VERSION_MTM2_ONLY : versionFlags & ~VERSION_MTM2_ONLY;
    }

    public int getAmbientSound() {
        return ambientSound;
    }

    public void setAmbientSound(int ambientSound) {
        this.ambientSound = ambientSound;
    }

    public int getWeatherMask() {
        return weatherMask;
    }

    public void setWeatherMask(int weatherMask) {
        this.weatherMask = weatherMask;
    }

    public int[] getSunVector() {
        return sunVector;
    }

    public void setSunVector(int[] sunVector) {
        this.sunVector = sunVector;
    }

    public int getShadowIntensity() {
        return shadowIntensity;
    }

    public void setShadowIntensity(int shadowIntensity) {
        this.shadowIntensity = shadowIntensity;
    }

    public int[] getSunPosition() {
        return sunPosition;
    }

    public void setSunPosition(int[] sunPosition) {
        this.sunPosition = sunPosition;
    }

    public int getSunIntensity() {
        return sunIntensity;
    }

    public void setSunIntensity(int sunIntensity) {
        this.sunIntensity = sunIntensity;
    }

    public int getLevelValue() {
        return levelValue;
    }

    public void setLevelValue(int levelValue) {
        this.levelValue = levelValue;
    }

    public byte[] getFogMap() {
        return fogMap;
    }

    public void setFogMap(byte[] fogMap) {
        this.fogMap = fogMap;
    }

    public byte[] getFogMix() {
        return fogMix;
    }

    public void setFogMix(byte[] fogMix) {
        this.fogMix = fogMix;
    }

    public byte[] getFogFog() {
        return fogFog;
    }

    public void setFogFog(byte[] fogFog) {
        this.fogFog = fogFog;
    }

    public byte[] getFogLte() {
        return fogLte;
    }

    public void setFogLte(byte[] fogLte) {
        this.fogLte = fogLte;
    }

    public byte[] getSmallBitmap() {
        return smallBitmap;
    }

    public void setSmallBitmap(byte[] smallBitmap) {
        this.smallBitmap = smallBitmap;
    }

    public byte[] getLargeBitmap() {
        return largeBitmap;
    }

    public void setLargeBitmap(byte[] largeBitmap) {
        this.largeBitmap = largeBitmap;
    }

    public byte[] getMusicData() {
        return musicData;
    }

    public void setMusicData(byte[] musicData) {
        this.musicData = musicData;
    }

    public byte[] getTextData() {
        return textData;
    }

    public void setTextData(byte[] textData) {
        this.textData = textData;
    }

    public TrackPalette getPalette() {
        return palette;
    }

    public TrackTerrain getTerrain() {
        return terrain;
    }

    /**
     * Validated terrain width/height in heightfield cells (defaults to 256 if unset/out of range).
     */
    public int terrainGridCells() {
        int g = terrain.getGridSize();
        return g >= 8 && g <= 2048 ? g : 256;
    }

    /** Track extent in world units along X/Y (cells × 64, matching legacy GRID_CELL_SIZE). */
    public int trackWorldExtent() {
        return terrainGridCells() * 64;
    }

    /**
     * Converts a legacy float world line (same component order as SIT {@code ipos}) to integer
     * world coordinates used elsewhere in this document.
     */
    public static int[] legacyWorldTripletFromFloats(float x, float y, float z) {
        int wx = 2 * (int) x;
        int wz = (int) (y / 2.0f);
        int wy = 2 * (int) z;
        if (wx < 0) {
            wx += 16384;
        }
        if (wy < 0) {
            wy += 16384;
        }
        return new int[] { wx, wy, wz };
    }

    public List<TrackTexture> getTextures() {
        return textures;
    }

    public List<TrackTexture> getModelTextures() {
        return modelTextures;
    }

    public List<TrackModel> getModels() {
        return models;
    }

    public List<TrackBox> getBoxes() {
        return boxes;
    }

    public TrackCourse getPrimaryCourse() {
        return primaryCourse;
    }

    public List<TrackCourse> getExtendedCourses() {
        return extendedCourses;
    }

    public List<TrackTruck> getTrucks() {
        return trucks;
    }

    public TrackModel getBackdrop() {
        return backdrop;
    }

    public void setBackdrop(TrackModel backdrop) {
        this.backdrop = backdrop;
    }

    /** The sky's colour at the horizon as RGB, or null where the track does not set it. */
    public Integer getSkyHorizon() {
        return skyHorizon;
    }

    public void setSkyHorizon(Integer skyHorizon) {
        this.skyHorizon = skyHorizon;
    }

    /** The picture overhead in a flight level; null with a horizon colour is a night of stars. */
    public TrackTexture getSkyTexture() {
        return skyTexture;
    }

    public void setSkyTexture(TrackTexture skyTexture) {
        this.skyTexture = skyTexture;
    }

    public List<TrackGroundBox> getGroundBoxes() {
        return groundBoxes;
    }

    /** Where a tunnel's origin is in the view, as an object position; it runs north. The files give no place for it. */
    public static final int[] TUNNEL_START = {8192, 1024, 700};

    /** The tube of a Terminal Velocity, Fury3 or Hellbender tunnel level, which has no terrain; else null. */
    public TvTnl.TvTunnel getTunnel() {
        return tunnel;
    }

    public void setTunnel(TvTnl.TvTunnel tunnel) {
        this.tunnel = tunnel;
    }

    /** The caverns under a Hellbender level, or null. */
    public HbCavern.HbUnderground getCavern() {
        return cavern;
    }

    public void setCavern(HbCavern.HbUnderground cavern) {
        this.cavern = cavern;
    }

    /**
     * Video/cutscene paths discovered in LVL trailers ({@code .smk}, {@code .tvi}, etc.).
     */
    public List<String> getFlightVideoPaths() {
        return flightVideoPaths;
    }

    /**
     * Extra resource titles from Hellbender LVL extensions (e.g. {@code .crs}, {@code .glt}).
     */
    public List<String> getFlightAuxiliaryResources() {
        return flightAuxiliaryResources;
    }

    public List<TrackTexture> getRaceTrackTextures() {
        return raceTrackTextures;
    }

    public List<CprTrack.CprTrackSurface> getRaceTrackSurfaces() {
        return raceTrackSurfaces;
    }

    public List<TrackSound> getSounds() {
        return sounds;
    }

    public List<AnimatedTexture> getAnimatedTextures() {
        return animatedTextures;
    }

    public List<TrackTextureTransition> getTextureTransitions() {
        return textureTransitions;
    }

    public ArenaParameters getArena() {
        return arena;
    }

    public byte[] getRa0() {
        return ra0;
    }

    public void setRa0(byte[] ra0) {
        this.ra0 = ra0;
    }

    public byte[] getRa1() {
        return ra1;
    }

    public void setRa1(byte[] ra1) {
        this.ra1 = ra1;
    }

    /**
     * Normalized resource key for BIN models: uppercase basename only (no POD path), so {@code DATA\\X.BIN} and
     * {@code X.BIN} are the same mesh slot.
     */
    public static String modelBasenameKey(String name) {
        if (name == null) {
            return "";
        }
        String upper = name.trim().toUpperCase(Locale.ROOT);
        int slash = Math.max(upper.lastIndexOf('/'), upper.lastIndexOf('\\'));
        return slash >= 0 ? upper.substring(slash + 1) : upper;
    }

    public TrackModel getOrCreateModel(String name) {
        String key = modelBasenameKey(name);
        if (key.isEmpty()) {
            key = name != null ? name : "";
        }
        for (TrackModel model : models) {
            if (modelBasenameKey(model.getName()).equals(key)) {
                return model;
            }
        }
        TrackModel model = new TrackModel();
        model.setName(key);
        models.add(model);
        return model;
    }

    public enum TrackType {
        UNKNOWN(0),
        DRAG(1),
        CIRCUIT(2),
        RALLY(3),
        RUMBLE(4);

        private final int legacyValue;

        TrackType(int legacyValue) {
            this.legacyValue = legacyValue;
        }

        public int legacyValue() {
            return legacyValue;
        }

        public static TrackType fromLegacyValue(int value) {
            return switch (value) {
                case 0 -> UNKNOWN;
                case 1 -> DRAG;
                case 2 -> CIRCUIT;
                case 3 -> RALLY;
                case 4 -> RUMBLE;
                default -> UNKNOWN;
            };
        }
    }

}

