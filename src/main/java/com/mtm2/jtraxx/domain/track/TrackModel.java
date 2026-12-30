package com.mtm2.jtraxx.domain.track;

import java.util.ArrayList;
import java.util.List;

public final class TrackModel {
    public record VertexBounds(int vertexCount, int baseZ, int minX, int maxX, int minY, int maxY, int minZ, int maxZ) {
        public String describe() {
            return String.format(
                    java.util.Locale.ROOT,
                    "vertexCount=%d baseZ=%d boundsX=%d..%d boundsY=%d..%d boundsZ=%d..%d",
                    vertexCount,
                    baseZ,
                    minX,
                    maxX,
                    minY,
                    maxY,
                    minZ,
                    maxZ);
        }
    }

    private String name;
    private byte[] data;
    private int baseZ;
    private int magnifyPower = 65536;
    private String format = "UNKNOWN";
    private boolean geometryDecoded;
    private VertexBounds rawVertexBounds;
    private String animatedTexturesSpec;
    private final List<String> animatedTextureNames = new ArrayList<>();
    private final List<String> frameModelNames = new ArrayList<>();
    private final List<TrackModelVertex> vertices = new ArrayList<>();
    private final List<TrackModelPolygon> polygons = new ArrayList<>();
    private boolean backdrop;
    /** True when a referenced POD .BIN was not found or could not be decoded (flight DEF objects). */
    private boolean missingPodAsset;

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

    public int getMagnifyPower() {
        return magnifyPower;
    }

    public void setMagnifyPower(int magnifyPower) {
        this.magnifyPower = magnifyPower;
    }

    public float getMagnifyScale() {
        if (magnifyPower <= 0) {
            return 1.0f;
        }
        long scaleQ16 = ((long) Integer.MAX_VALUE / magnifyPower) * 2L;
        return scaleQ16 / 65536.0f;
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

    public VertexBounds getRawVertexBounds() {
        return rawVertexBounds;
    }

    public void setRawVertexBounds(VertexBounds rawVertexBounds) {
        this.rawVertexBounds = rawVertexBounds;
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

    /** The models an animated {@code .BIN} shows in turn, upper case; empty for the others. */
    public List<String> getFrameModelNames() {
        return frameModelNames;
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

    public boolean isMissingPodAsset() {
        return missingPodAsset;
    }

    public void setMissingPodAsset(boolean missingPodAsset) {
        this.missingPodAsset = missingPodAsset;
    }
}


