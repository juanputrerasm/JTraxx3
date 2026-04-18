package com.guitarbill.jtraxx3.domain.track;

import java.util.ArrayList;
import java.util.List;

/**
 * Portable root domain object derived from the legacy TrackPOD seam.
 *
 * <p>This type intentionally models the track data itself and avoids mixing in
 * any UI or native-platform concerns.
 */
public final class TrackDocument {

    private String sourceName;
    private String comment = "";
    private String prefix = "TRAXX";
    private String trackName = "new track";
    private String localeName = "Traxxville USA";
    private TrackType trackType = TrackType.CIRCUIT;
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
    private final List<TrackGroundBox> groundBoxes = new ArrayList<>();
    private final List<TrackSound> sounds = new ArrayList<>();
    private final List<AnimatedTexture> animatedTextures = new ArrayList<>();
    private final ArenaParameters arena = new ArenaParameters();
    private byte[] ra0 = new byte[65536];
    private byte[] ra1 = new byte[65536];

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

    public TrackTexture getSkyTexture() {
        return skyTexture;
    }

    public void setSkyTexture(TrackTexture skyTexture) {
        this.skyTexture = skyTexture;
    }

    public List<TrackGroundBox> getGroundBoxes() {
        return groundBoxes;
    }

    public List<TrackSound> getSounds() {
        return sounds;
    }

    public List<AnimatedTexture> getAnimatedTextures() {
        return animatedTextures;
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

    public TrackModel getOrCreateModel(String name) {
        for (TrackModel model : models) {
            if (model.getName().equalsIgnoreCase(name)) {
                return model;
            }
        }
        TrackModel model = new TrackModel();
        model.setName(name);
        models.add(model);
        return model;
    }

    public enum TrackType {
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
            for (TrackType type : values()) {
                if (type.legacyValue == value) {
                    return type;
                }
            }
            return CIRCUIT;
        }
    }

    public static final class TrackPalette {
        private String name;
        private byte[] actData;

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public byte[] getActData() {
            return actData;
        }

        public void setActData(byte[] actData) {
            this.actData = actData;
        }
    }

    public static final class TrackTerrain {
        private String rawName;
        private String clrName;
        private String lteName;
        private byte[] rawData;
        private byte[] clrData;
        private byte[] lteData;

        public String getRawName() {
            return rawName;
        }

        public void setRawName(String rawName) {
            this.rawName = rawName;
        }

        public String getClrName() {
            return clrName;
        }

        public void setClrName(String clrName) {
            this.clrName = clrName;
        }

        public String getLteName() {
            return lteName;
        }

        public void setLteName(String lteName) {
            this.lteName = lteName;
        }

        public byte[] getRawData() {
            return rawData;
        }

        public void setRawData(byte[] rawData) {
            this.rawData = rawData;
        }

        public byte[] getClrData() {
            return clrData;
        }

        public void setClrData(byte[] clrData) {
            this.clrData = clrData;
        }

        public byte[] getLteData() {
            return lteData;
        }

        public void setLteData(byte[] lteData) {
            this.lteData = lteData;
        }
    }

    public static final class TrackTexture {
        private String name;
        private int width;
        private int height;
        private byte[] data;
        private int type;
        private int depth;
        private boolean bad;
        private boolean modelTexture;

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public int getWidth() {
            return width;
        }

        public void setWidth(int width) {
            this.width = width;
        }

        public int getHeight() {
            return height;
        }

        public void setHeight(int height) {
            this.height = height;
        }

        public byte[] getData() {
            return data;
        }

        public void setData(byte[] data) {
            this.data = data;
        }

        public int getType() {
            return type;
        }

        public void setType(int type) {
            this.type = type;
        }

        public int getDepth() {
            return depth;
        }

        public void setDepth(int depth) {
            this.depth = depth;
        }

        public boolean isBad() {
            return bad;
        }

        public void setBad(boolean bad) {
            this.bad = bad;
        }

        public boolean isModelTexture() {
            return modelTexture;
        }

        public void setModelTexture(boolean modelTexture) {
            this.modelTexture = modelTexture;
        }
    }

    public static final class TrackModel {
        private String name;
        private byte[] data;
        private int baseZ;
        private String format = "UNKNOWN";
        private boolean geometryDecoded;
        private String animatedTexturesSpec;
        private final List<String> animatedTextureNames = new ArrayList<>();
        private final List<TrackModelVertex> vertices = new ArrayList<>();
        private final List<TrackModelPolygon> polygons = new ArrayList<>();
        private boolean backdrop;

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public byte[] getData() {
            return data;
        }

        public void setData(byte[] data) {
            this.data = data;
        }

        public int getBaseZ() {
            return baseZ;
        }

        public void setBaseZ(int baseZ) {
            this.baseZ = baseZ;
        }

        public String getFormat() {
            return format;
        }

        public void setFormat(String format) {
            this.format = format;
        }

        public boolean isGeometryDecoded() {
            return geometryDecoded;
        }

        public void setGeometryDecoded(boolean geometryDecoded) {
            this.geometryDecoded = geometryDecoded;
        }

        public String getAnimatedTexturesSpec() {
            return animatedTexturesSpec;
        }

        public void setAnimatedTexturesSpec(String animatedTexturesSpec) {
            this.animatedTexturesSpec = animatedTexturesSpec;
        }

        public List<String> getAnimatedTextureNames() {
            return animatedTextureNames;
        }

        public List<TrackModelVertex> getVertices() {
            return vertices;
        }

        public List<TrackModelPolygon> getPolygons() {
            return polygons;
        }

        public boolean isBackdrop() {
            return backdrop;
        }

        public void setBackdrop(boolean backdrop) {
            this.backdrop = backdrop;
        }
    }

    public static final class TrackBox {
        private int[] position = new int[3];
        private float theta;
        private float phi;
        private float psi;
        private int length = 64;
        private int width = 64;
        private int height = 20;
        private float mass;
        private float[] bvel = new float[3];
        private float p;
        private float q;
        private float r;
        private int type;
        private int flags;
        private int priority;
        private String soundContinuous = "NULL.WAV";
        private String soundImpact = "NULL.WAV";
        private int checkpointSequence = -1;
        private int heightAboveGround;
        private short zFraction;
        private float crushX;
        private float crushY;
        private float crushZ;
        private String modelName;
        private String crushName;

        public int[] getPosition() {
            return position;
        }

        public void setPosition(int[] position) {
            this.position = position;
        }

        public float getTheta() {
            return theta;
        }

        public void setTheta(float theta) {
            this.theta = theta;
        }

        public float getPhi() {
            return phi;
        }

        public void setPhi(float phi) {
            this.phi = phi;
        }

        public float getPsi() {
            return psi;
        }

        public void setPsi(float psi) {
            this.psi = psi;
        }

        public int getLength() {
            return length;
        }

        public void setLength(int length) {
            this.length = length;
        }

        public int getWidth() {
            return width;
        }

        public void setWidth(int width) {
            this.width = width;
        }

        public int getHeight() {
            return height;
        }

        public void setHeight(int height) {
            this.height = height;
        }

        public float getMass() {
            return mass;
        }

        public void setMass(float mass) {
            this.mass = mass;
        }

        public float[] getBvel() {
            return bvel;
        }

        public void setBvel(float[] bvel) {
            this.bvel = bvel;
        }

        public float getP() {
            return p;
        }

        public void setP(float p) {
            this.p = p;
        }

        public float getQ() {
            return q;
        }

        public void setQ(float q) {
            this.q = q;
        }

        public float getR() {
            return r;
        }

        public void setR(float r) {
            this.r = r;
        }

        public int getType() {
            return type;
        }

        public void setType(int type) {
            this.type = type;
        }

        public int getFlags() {
            return flags;
        }

        public void setFlags(int flags) {
            this.flags = flags;
        }

        public int getPriority() {
            return priority;
        }

        public void setPriority(int priority) {
            this.priority = priority;
        }

        public String getSoundContinuous() {
            return soundContinuous;
        }

        public void setSoundContinuous(String soundContinuous) {
            this.soundContinuous = soundContinuous;
        }

        public String getSoundImpact() {
            return soundImpact;
        }

        public void setSoundImpact(String soundImpact) {
            this.soundImpact = soundImpact;
        }

        public int getCheckpointSequence() {
            return checkpointSequence;
        }

        public void setCheckpointSequence(int checkpointSequence) {
            this.checkpointSequence = checkpointSequence;
        }

        public int getHeightAboveGround() {
            return heightAboveGround;
        }

        public void setHeightAboveGround(int heightAboveGround) {
            this.heightAboveGround = heightAboveGround;
        }

        public short getzFraction() {
            return zFraction;
        }

        public void setzFraction(short zFraction) {
            this.zFraction = zFraction;
        }

        public float getCrushX() {
            return crushX;
        }

        public void setCrushX(float crushX) {
            this.crushX = crushX;
        }

        public float getCrushY() {
            return crushY;
        }

        public void setCrushY(float crushY) {
            this.crushY = crushY;
        }

        public float getCrushZ() {
            return crushZ;
        }

        public void setCrushZ(float crushZ) {
            this.crushZ = crushZ;
        }

        public String getModelName() {
            return modelName;
        }

        public void setModelName(String modelName) {
            this.modelName = modelName;
        }

        public String getCrushName() {
            return crushName;
        }

        public void setCrushName(String crushName) {
            this.crushName = crushName;
        }
    }

    public static final class TrackCourse {
        private final List<TrackCourseSegment> segments = new ArrayList<>();

        public List<TrackCourseSegment> getSegments() {
            return segments;
        }
    }

    public static final class TrackCourseSegment {
        private int[] start = new int[3];
        private int[] end = new int[3];
        private int speedLimit;
        private int trackWidth;

        public int[] getStart() {
            return start;
        }

        public void setStart(int[] start) {
            this.start = start;
        }

        public int[] getEnd() {
            return end;
        }

        public void setEnd(int[] end) {
            this.end = end;
        }

        public int getSpeedLimit() {
            return speedLimit;
        }

        public void setSpeedLimit(int speedLimit) {
            this.speedLimit = speedLimit;
        }

        public int getTrackWidth() {
            return trackWidth;
        }

        public void setTrackWidth(int trackWidth) {
            this.trackWidth = trackWidth;
        }
    }

    public static final class TrackTruck {
        private String name;
        private int[] position = new int[3];
        private float theta;
        private float phi;
        private float psi;
        private int course;

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public int[] getPosition() {
            return position;
        }

        public void setPosition(int[] position) {
            this.position = position;
        }

        public float getTheta() {
            return theta;
        }

        public void setTheta(float theta) {
            this.theta = theta;
        }

        public float getPhi() {
            return phi;
        }

        public void setPhi(float phi) {
            this.phi = phi;
        }

        public float getPsi() {
            return psi;
        }

        public void setPsi(float psi) {
            this.psi = psi;
        }

        public int getCourse() {
            return course;
        }

        public void setCourse(int course) {
            this.course = course;
        }
    }

    public static final class TrackGroundBox {
        private int x;
        private int y;
        private int width;
        private int height;
        private int midX;
        private int midY;
        private int midZ;
        private int lower;
        private int upper;
        private int[] faceTexture = new int[6];

        public int getX() {
            return x;
        }

        public void setX(int x) {
            this.x = x;
        }

        public int getY() {
            return y;
        }

        public void setY(int y) {
            this.y = y;
        }

        public int getWidth() {
            return width;
        }

        public void setWidth(int width) {
            this.width = width;
        }

        public int getHeight() {
            return height;
        }

        public void setHeight(int height) {
            this.height = height;
        }

        public int getMidX() {
            return midX;
        }

        public void setMidX(int midX) {
            this.midX = midX;
        }

        public int getMidY() {
            return midY;
        }

        public void setMidY(int midY) {
            this.midY = midY;
        }

        public int getMidZ() {
            return midZ;
        }

        public void setMidZ(int midZ) {
            this.midZ = midZ;
        }

        public int getLower() {
            return lower;
        }

        public void setLower(int lower) {
            this.lower = lower;
        }

        public int getUpper() {
            return upper;
        }

        public void setUpper(int upper) {
            this.upper = upper;
        }

        public int[] getFaceTexture() {
            return faceTexture;
        }

        public void setFaceTexture(int[] faceTexture) {
            this.faceTexture = faceTexture;
        }
    }

    public static final class TrackSound {
        private String name;
        private byte[] data;
        private int flags;

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public byte[] getData() {
            return data;
        }

        public void setData(byte[] data) {
            this.data = data;
        }

        public int getFlags() {
            return flags;
        }

        public void setFlags(int flags) {
            this.flags = flags;
        }
    }

    public static final class AnimatedTexture {
        private int period;
        private final List<String> frameTextureNames = new ArrayList<>();

        public int getPeriod() {
            return period;
        }

        public void setPeriod(int period) {
            this.period = period;
        }

        public List<String> getFrameTextureNames() {
            return frameTextureNames;
        }
    }

    public static final class ArenaParameters {
        private boolean arena;
        private int x = 127;
        private int y = 127;
        private int sx = 18;
        private int sy = 18;
        private int anchorX;
        private int anchorY;

        public boolean isArena() {
            return arena;
        }

        public void setArena(boolean arena) {
            this.arena = arena;
        }

        public int getX() {
            return x;
        }

        public void setX(int x) {
            this.x = x;
        }

        public int getY() {
            return y;
        }

        public void setY(int y) {
            this.y = y;
        }

        public int getSx() {
            return sx;
        }

        public void setSx(int sx) {
            this.sx = sx;
        }

        public int getSy() {
            return sy;
        }

        public void setSy(int sy) {
            this.sy = sy;
        }

        public int getAnchorX() {
            return anchorX;
        }

        public void setAnchorX(int anchorX) {
            this.anchorX = anchorX;
        }

        public int getAnchorY() {
            return anchorY;
        }

        public void setAnchorY(int anchorY) {
            this.anchorY = anchorY;
        }
    }
}
