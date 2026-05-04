package com.mtm2.jtraxx.domain.track;

public final class TrackGroundBox {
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


