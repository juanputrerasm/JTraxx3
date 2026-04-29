package com.mtm2.jtraxx.io.pod;

import com.mtm2.jtraxx.domain.track.TrackDocument.TrackModel;
import com.mtm2.jtraxx.domain.track.TrackModelPolygon;
import com.mtm2.jtraxx.domain.track.TrackModelVertex;
import com.mtm2.jtraxx.io.txx.LegacyBinaryReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Decoder for Terminal-Reality-style {@code .BIN} static model blobs (magic {@code 0x14} / {@code 0x20}).
 *
 * <p>Face records and block layout are aligned with the public
 * <a href="https://github.com/jtrfp/jtrfp">jtrfp</a> project: legacy {@code BinDataLoader} (face header and
 * {@code 0x1D} short tail) and the newer {@code BINFile.Model} grammar where {@code 0x02} is a vertex+UV strip
 * plus a fixed int tail (not a fixed 136-byte rotor), {@code 0x1D} may use 32-byte frame name strings, and
 * additional non-face chunks ({@code 0x04}, {@code 0x16}, {@code 0x17}, {@code 0x1F}) appear before faces.
 *
 * <p>UV integers are scaled like {@code BinDataLoader.readFaceBlock} ({@link #BIN_TEXTURE_UV_SCALE}).
 */
public final class TrackModelBinDecoder {

    /** Same divisor jtrfp applies to raw U/V ints in {@code BinDataLoader.readFaceBlock}. */
    public static final float BIN_TEXTURE_UV_SCALE = (float) 0xFF0000;

    private static final int SIGNATURE_LWO = 0x4D524F46;
    private static final int SIGNATURE_BIN = 0x00000014;
    private static final int SIGNATURE_ANIMATED_BIN = 0x00000020;

    private static final int MAX_CORNERS_PER_FACE = 256;

    public void decodeInto(TrackModel model) throws IOException {
        byte[] data = model.getData();
        model.getVertices().clear();
        model.getPolygons().clear();
        model.getAnimatedTextureNames().clear();
        model.setAnimatedTexturesSpec(null);
        model.setGeometryDecoded(false);
        model.setFormat("UNKNOWN");

        if (data == null || data.length < Integer.BYTES) {
            return;
        }

        LegacyBinaryReader reader = new LegacyBinaryReader(data);
        int signature = reader.readInt32();
        if (signature == SIGNATURE_LWO) {
            model.setFormat("LWO");
            return;
        }
        if (signature != SIGNATURE_BIN && signature != SIGNATURE_ANIMATED_BIN) {
            model.setFormat(String.format(Locale.ROOT, "0x%08X", signature));
            return;
        }

        model.setFormat(signature == SIGNATURE_ANIMATED_BIN ? "ANIMATED_BIN" : "BIN");
        decodeBinPayload(reader, model);
        model.setGeometryDecoded(true);
    }

    private void decodeBinPayload(LegacyBinaryReader reader, TrackModel model) throws IOException {
        reader.skip(12);
        int vertexCount = reader.readInt32();
        if (vertexCount < 0 || vertexCount > 200_000) {
            return;
        }
        int baseZ = 0;
        for (int i = 0; i < vertexCount; i++) {
            int x = reader.readInt32() >> 1;
            int z = reader.readInt32() >> 1;
            int y = reader.readInt32() >> 1;
            model.getVertices().add(new TrackModelVertex(x, y, z));
            if (z < baseZ) {
                baseZ = z;
            }
        }
        model.setBaseZ(baseZ - 31);

        String currentTexture = "";
        List<String> extraAnimatedTextures = new ArrayList<>();
        int meshVerts = model.getVertices().size();

        blocks:
        while (reader.remaining() >= Integer.BYTES) {
            int token = reader.readInt32();
            switch (token) {
                case 0x00000000 -> {
                    break blocks;
                }
                case 0x00000002 -> {
                    if (reader.remaining() < 8) {
                        break blocks;
                    }
                    reader.skip(4);
                    int nv = reader.readInt32();
                    long strip = (long) nv * 12;
                    long tail80 = 20L * Integer.BYTES;
                    if (nv >= 0
                            && nv <= MAX_CORNERS_PER_FACE
                            && reader.remaining() >= strip + tail80) {
                        reader.skip((int) strip);
                        reader.skip((int) tail80);
                    } else if (reader.remaining() >= 34 * Integer.BYTES) {
                        reader.skip(34 * Integer.BYTES);
                    } else {
                        break blocks;
                    }
                }
                case 0x00000003 -> {
                    if (reader.remaining() < 8) {
                        break blocks;
                    }
                    reader.skip(8);
                    if (meshVerts < 1) {
                        break blocks;
                    }
                    if (reader.remaining() < (long) meshVerts * 12) {
                        break blocks;
                    }
                    reader.skip(meshVerts * 12);
                }
                case 0x00000004 -> {
                    if (reader.remaining() < 8) {
                        break blocks;
                    }
                    reader.skip(4);
                    int n = reader.readInt32();
                    long need = (long) n * 8;
                    if (n < 0 || n > 4096 || reader.remaining() < need) {
                        break blocks;
                    }
                    reader.skip((int) need);
                }
                case 0x0000000D -> {
                    if (reader.remaining() < 4 + 16) {
                        break blocks;
                    }
                    reader.skip(4);
                    currentTexture = upper(reader.readFixedAscii(16));
                }
                case 0x0000001D -> {
                    if (reader.remaining() < 24) {
                        break blocks;
                    }
                    reader.skip(4);
                    int num = reader.readInt32();
                    reader.skip(16);
                    if (num < 0 || num > 1024) {
                        break blocks;
                    }
                    long tail32 = (long) num * 32;
                    long tail8 = (long) num * 8;
                    if (reader.remaining() >= tail32) {
                        for (int i = 0; i < num; i++) {
                            String frame = upper(reader.readFixedAscii(32));
                            if (i == 0) {
                                currentTexture = frame;
                            } else if (!frame.isBlank()) {
                                extraAnimatedTextures.add(frame);
                            }
                        }
                    } else if (reader.remaining() >= tail8) {
                        reader.skip((int) tail8);
                    } else {
                        break blocks;
                    }
                }
                case 0x0000000A -> {
                    if (reader.remaining() < Integer.BYTES) {
                        break blocks;
                    }
                    reader.skip(4);
                    currentTexture = "";
                }
                case 0x0000000C -> {
                    if (reader.remaining() < 24) {
                        break blocks;
                    }
                    reader.skip(24);
                }
                case 0x00000012 -> {
                    if (reader.remaining() < 4) {
                        break blocks;
                    }
                    reader.skip(4);
                }
                case 0x00000016 -> {
                    if (reader.remaining() < 3 * Integer.BYTES) {
                        break blocks;
                    }
                    reader.skip(3 * Integer.BYTES);
                }
                case 0x00000017 -> {
                    if (reader.remaining() < 2 * Integer.BYTES) {
                        break blocks;
                    }
                    reader.skip(2 * Integer.BYTES);
                }
                case 0x0000001F -> {
                    if (reader.remaining() < 8) {
                        break blocks;
                    }
                    reader.skip(4);
                    int n = reader.readInt32();
                    long need = (long) n * 4;
                    if (n < 0 || n > 200_000 || reader.remaining() < need) {
                        break blocks;
                    }
                    reader.skip((int) need);
                }
                case 0x00000011,
                        0x00000018,
                        0x00000022,
                        0x00000029,
                        0x00000033,
                        0x00000034,
                        0x0000000E -> {
                    TrackModelPolygon p = readMappedFace(reader, token, currentTexture, meshVerts);
                    if (p != null) {
                        model.getPolygons().add(p);
                    }
                }
                case 0x00000005, 0x00000019, 0x00000006, 0x0000000F -> {
                    TrackModelPolygon p = readUnmappedFace(reader, token, currentTexture, meshVerts);
                    if (p != null) {
                        model.getPolygons().add(p);
                    }
                }
                default -> {
                    break blocks;
                }
            }
        }

        model.getAnimatedTextureNames().addAll(extraAnimatedTextures);
        if (!extraAnimatedTextures.isEmpty()) {
            model.setAnimatedTexturesSpec(String.join(";", extraAnimatedTextures));
        }
    }

    /**
     * Textured face: corner count, normal (3×int32), magic (int32), then per corner index + U + V — jtrfp
     * {@code BinDataLoader.readFaceBlock} / {@code BINFile.Model.DataBlock.FaceBlock}.
     */
    private static TrackModelPolygon readMappedFace(
            LegacyBinaryReader reader, int type, String textureName, int meshVertexCount) throws IOException {
        if (meshVertexCount < 1) {
            return null;
        }
        int n = reader.readInt32();
        long need = 16L + (long) n * 12;
        if (n < 3 || n > MAX_CORNERS_PER_FACE || reader.remaining() < need) {
            return null;
        }
        reader.skip(16);
        int[] vertexIndices = new int[n];
        int[] textureU = new int[n];
        int[] textureV = new int[n];
        for (int i = 0; i < n; i++) {
            vertexIndices[i] = reader.readInt32();
            textureU[i] = reader.readInt32();
            textureV[i] = reader.readInt32();
        }
        if (!indicesValid(vertexIndices, meshVertexCount)) {
            if (!indicesValidOneBased(vertexIndices, meshVertexCount)) {
                return null;
            }
            for (int i = 0; i < vertexIndices.length; i++) {
                vertexIndices[i]--;
            }
        }
        return new TrackModelPolygon(type, textureName, vertexIndices, textureU, textureV);
    }

    private static TrackModelPolygon readUnmappedFace(
            LegacyBinaryReader reader, int type, String textureName, int meshVertexCount) throws IOException {
        if (meshVertexCount < 1) {
            return null;
        }
        int n = reader.readInt32();
        long need = 16L + (long) n * 4;
        if (n < 3 || n > MAX_CORNERS_PER_FACE || reader.remaining() < need) {
            return null;
        }
        reader.skip(16);
        int[] vertexIndices = new int[n];
        for (int i = 0; i < n; i++) {
            vertexIndices[i] = reader.readInt32();
        }
        if (!indicesValid(vertexIndices, meshVertexCount)) {
            if (!indicesValidOneBased(vertexIndices, meshVertexCount)) {
                return null;
            }
            for (int i = 0; i < vertexIndices.length; i++) {
                vertexIndices[i]--;
            }
        }
        return new TrackModelPolygon(type, textureName, vertexIndices, new int[n], new int[n]);
    }

    private static boolean indicesValid(int[] ix, int meshVertexCount) {
        for (int i : ix) {
            if (i < 0 || i >= meshVertexCount) {
                return false;
            }
        }
        return true;
    }

    private static boolean indicesValidOneBased(int[] ix, int meshVertexCount) {
        for (int i : ix) {
            int z = i - 1;
            if (z < 0 || z >= meshVertexCount) {
                return false;
            }
        }
        return true;
    }

    private static String upper(String value) {
        return value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
    }
}
