package com.mtm2.jtraxx.io.txp;

import java.util.ArrayList;
import java.util.List;

/**
 * Legacy Traxx texture pattern (`TXP1`) record.
 */
public final class TexturePattern {
    private String name;
    private int width;
    private int height;
    private int[] encodedCells = new int[0];
    private final List<String> textureNames = new ArrayList<>();
    private int thumbnailWidth;
    private int thumbnailHeight;
    private int[] thumbnailPalette = new int[256];
    private byte[] thumbnailData = new byte[0];
    private boolean autoload;

    public TexturePattern copy() {
        TexturePattern copy = new TexturePattern();
        copy.name = name;
        copy.width = width;
        copy.height = height;
        copy.encodedCells = encodedCells.clone();
        copy.textureNames.addAll(textureNames);
        copy.thumbnailWidth = thumbnailWidth;
        copy.thumbnailHeight = thumbnailHeight;
        copy.thumbnailPalette = thumbnailPalette.clone();
        copy.thumbnailData = thumbnailData.clone();
        copy.autoload = autoload;
        return copy;
    }

    public boolean isAutoload() {
        return autoload;
    }

    public void setAutoload(boolean autoload) {
        this.autoload = autoload;
    }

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

    public int[] getEncodedCells() {
        return encodedCells;
    }

    public void setEncodedCells(int[] encodedCells) {
        this.encodedCells = encodedCells != null ? encodedCells : new int[0];
    }

    public List<String> getTextureNames() {
        return textureNames;
    }

    public int getThumbnailWidth() {
        return thumbnailWidth;
    }

    public void setThumbnailWidth(int thumbnailWidth) {
        this.thumbnailWidth = thumbnailWidth;
    }

    public int getThumbnailHeight() {
        return thumbnailHeight;
    }

    public void setThumbnailHeight(int thumbnailHeight) {
        this.thumbnailHeight = thumbnailHeight;
    }

    public int[] getThumbnailPalette() {
        return thumbnailPalette;
    }

    public void setThumbnailPalette(int[] thumbnailPalette) {
        this.thumbnailPalette = thumbnailPalette != null ? thumbnailPalette : new int[256];
    }

    public byte[] getThumbnailData() {
        return thumbnailData;
    }

    public void setThumbnailData(byte[] thumbnailData) {
        this.thumbnailData = thumbnailData != null ? thumbnailData : new byte[0];
    }
}
