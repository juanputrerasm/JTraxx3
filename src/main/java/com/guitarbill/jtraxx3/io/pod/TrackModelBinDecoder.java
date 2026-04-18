package com.guitarbill.jtraxx3.io.pod;

import com.guitarbill.jtraxx3.domain.track.TrackDocument.TrackModel;
import com.guitarbill.jtraxx3.domain.track.TrackModelPolygon;
import com.guitarbill.jtraxx3.domain.track.TrackModelVertex;
import com.guitarbill.jtraxx3.io.txx.LegacyBinaryReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * First-pass decoder for legacy BIN model payloads.
 */
public final class TrackModelBinDecoder {

    private static final int SIGNATURE_LWO = 0x4D524F46;
    private static final int SIGNATURE_BIN = 0x00000014;
    private static final int SIGNATURE_ANIMATED_BIN = 0x00000020;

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
        while (reader.remaining() >= Integer.BYTES) {
            int token = reader.readInt32();
            switch (token) {
                case 0x00000003 -> {
                    reader.skip(4);
                    int count = reader.readInt32();
                    reader.skip(Math.multiplyExact(count, 12));
                }
                case 0x0000000D -> {
                    reader.skip(4);
                    currentTexture = upper(reader.readFixedAscii(16));
                }
                case 0x0000001D -> {
                    reader.skip(4);
                    int count = reader.readInt32();
                    reader.skip(16);
                    for (int i = 0; i < count; i++) {
                        String frameName = upper(reader.readFixedAscii(32));
                        if (i == 0) {
                            currentTexture = frameName;
                        } else if (!frameName.isBlank()) {
                            extraAnimatedTextures.add(frameName);
                        }
                    }
                }
                case 0x0000000A -> {
                    reader.skip(4);
                    currentTexture = "";
                }
                case 0x00000011, 0x00000018, 0x00000029, 0x00000033, 0x00000034, 0x0000000E ->
                        model.getPolygons().add(readMappedPolygon(reader, token, currentTexture));
                case 0x00000019 ->
                        model.getPolygons().add(readUnmappedPolygon(reader, token, currentTexture));
                default -> {
                    model.getAnimatedTextureNames().addAll(extraAnimatedTextures);
                    if (!extraAnimatedTextures.isEmpty()) {
                        model.setAnimatedTexturesSpec(String.join(";", extraAnimatedTextures));
                    }
                    return;
                }
            }
        }

        model.getAnimatedTextureNames().addAll(extraAnimatedTextures);
        if (!extraAnimatedTextures.isEmpty()) {
            model.setAnimatedTexturesSpec(String.join(";", extraAnimatedTextures));
        }
    }

    private TrackModelPolygon readMappedPolygon(LegacyBinaryReader reader, int type, String textureName) throws IOException {
        int vertexCount = reader.readInt32();
        reader.skip(16);
        int[] vertexIndices = new int[vertexCount];
        int[] textureU = new int[vertexCount];
        int[] textureV = new int[vertexCount];
        for (int i = 0; i < vertexCount; i++) {
            vertexIndices[i] = reader.readInt32();
            textureU[i] = reader.readInt32() >> 16;
            textureV[i] = reader.readInt32() >> 16;
        }
        return new TrackModelPolygon(type, textureName, vertexIndices, textureU, textureV);
    }

    private TrackModelPolygon readUnmappedPolygon(LegacyBinaryReader reader, int type, String textureName) throws IOException {
        int vertexCount = reader.readInt32();
        reader.skip(16);
        int[] vertexIndices = new int[vertexCount];
        for (int i = 0; i < vertexCount; i++) {
            vertexIndices[i] = reader.readInt32();
        }
        return new TrackModelPolygon(type, textureName, vertexIndices, new int[vertexCount], new int[vertexCount]);
    }

    private String upper(String value) {
        return value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
    }
}
