package com.mtm2.jtraxx.domain.track;

public final class TrackTexture {
    private String name;
    private int width;
    private int height;
    private byte[] data;
    private TextureSource source;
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

    /** New pixels, in the track's colours. The picture they came from, if any, is forgotten. */
    public void setData(byte[] data) {
        this.data = data;
        this.source = null;
    }

    /** The picture in its own colours, or null when only {@link #getData()} is known. */
    public TextureSource getSource() {
        return source;
    }

    public void setSource(TextureSource source) {
        this.source = source;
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


