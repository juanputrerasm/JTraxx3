package com.mtm2.jtraxx.domain.track;

public final class RaceTrackSurface {
    private int curveFlag;
    private float[] anchor = new float[3];
    private int[] segmentTypes = new int[0];
    private float[][] points = new float[0][];
    private int[] textureIndexes = new int[0];
    private int[][] textureCoordinates = new int[0][];
    private int[] wallTypes = new int[0];
    private int[][] wallTextures = new int[0][];
    private float[] normal = new float[3];
    private float[] pointOffsets = new float[0];
    private float altitude;
    private float grade;
    private float interpolatedGrade;
    private float width;
    private float interpolatedWidth;
    private float[] heightOffsets = new float[0];

    public int getCurveFlag() {
        return curveFlag;
    }

    public void setCurveFlag(int curveFlag) {
        this.curveFlag = curveFlag;
    }

    public float[] getAnchor() {
        return anchor;
    }

    public void setAnchor(float[] anchor) {
        this.anchor = anchor;
    }

    public int[] getSegmentTypes() {
        return segmentTypes;
    }

    public void setSegmentTypes(int[] segmentTypes) {
        this.segmentTypes = segmentTypes;
    }

    public float[][] getPoints() {
        return points;
    }

    public void setPoints(float[][] points) {
        this.points = points;
    }

    public int[] getTextureIndexes() {
        return textureIndexes;
    }

    public void setTextureIndexes(int[] textureIndexes) {
        this.textureIndexes = textureIndexes;
    }

    public int[][] getTextureCoordinates() {
        return textureCoordinates;
    }

    public void setTextureCoordinates(int[][] textureCoordinates) {
        this.textureCoordinates = textureCoordinates;
    }

    public int[] getWallTypes() {
        return wallTypes;
    }

    public void setWallTypes(int[] wallTypes) {
        this.wallTypes = wallTypes;
    }

    public int[][] getWallTextures() {
        return wallTextures;
    }

    public void setWallTextures(int[][] wallTextures) {
        this.wallTextures = wallTextures;
    }

    public float[] getNormal() {
        return normal;
    }

    public void setNormal(float[] normal) {
        this.normal = normal;
    }

    public float[] getPointOffsets() {
        return pointOffsets;
    }

    public void setPointOffsets(float[] pointOffsets) {
        this.pointOffsets = pointOffsets;
    }

    public float getAltitude() {
        return altitude;
    }

    public void setAltitude(float altitude) {
        this.altitude = altitude;
    }

    public float getGrade() {
        return grade;
    }

    public void setGrade(float grade) {
        this.grade = grade;
    }

    public float getInterpolatedGrade() {
        return interpolatedGrade;
    }

    public void setInterpolatedGrade(float interpolatedGrade) {
        this.interpolatedGrade = interpolatedGrade;
    }

    public float getWidth() {
        return width;
    }

    public void setWidth(float width) {
        this.width = width;
    }

    public float getInterpolatedWidth() {
        return interpolatedWidth;
    }

    public void setInterpolatedWidth(float interpolatedWidth) {
        this.interpolatedWidth = interpolatedWidth;
    }

    public float[] getHeightOffsets() {
        return heightOffsets;
    }

    public void setHeightOffsets(float[] heightOffsets) {
        this.heightOffsets = heightOffsets;
    }
}


