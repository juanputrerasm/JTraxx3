package com.mtm2.jtraxx.domain.track;

public final class TrackBox {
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

    /**
     * Hellbender / TV DEF: 0-based index in the source {@code .DEF} placement list for this box, or {@code -1} if
     * unknown (e.g. MTM tracks).
     */
    private int flightDefPlacementIndex = -1;

    /** Raw DEF horizontal coordinates from the placement line (for map debug overlays). */
    private int flightDefRawX;
    private int flightDefRawZ;
    /** Hellbender / TV DEF: first integer before the BIN fields on the source definition line, or 0 if unknown. */
    private int flightDefFirstPreBinField;
    /** Hellbender-only: authored underground DEF placement hidden in normal editor view unless explicitly enabled. */
    private boolean hellbenderUndergroundHidden;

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

    public int getFlightDefPlacementIndex() {
        return flightDefPlacementIndex;
    }

    public void setFlightDefPlacementIndex(int flightDefPlacementIndex) {
        this.flightDefPlacementIndex = flightDefPlacementIndex;
    }

    public int getFlightDefRawX() {
        return flightDefRawX;
    }

    public void setFlightDefRawX(int flightDefRawX) {
        this.flightDefRawX = flightDefRawX;
    }

    public int getFlightDefRawZ() {
        return flightDefRawZ;
    }

    public void setFlightDefRawZ(int flightDefRawZ) {
        this.flightDefRawZ = flightDefRawZ;
    }

    public int getFlightDefFirstPreBinField() {
        return flightDefFirstPreBinField;
    }

    public void setFlightDefFirstPreBinField(int flightDefFirstPreBinField) {
        this.flightDefFirstPreBinField = flightDefFirstPreBinField;
    }

    public boolean isHellbenderUndergroundHidden() {
        return hellbenderUndergroundHidden;
    }

    public void setHellbenderUndergroundHidden(boolean hellbenderUndergroundHidden) {
        this.hellbenderUndergroundHidden = hellbenderUndergroundHidden;
    }
}


