package com.mtm2.jtraxx.domain.track;

public final class TrackTexture {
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


