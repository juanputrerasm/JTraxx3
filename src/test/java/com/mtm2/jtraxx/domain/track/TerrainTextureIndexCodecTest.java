package com.mtm2.jtraxx.domain.track;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.mtm2.jtraxx.domain.track.TrackDocument.TrackOrigin;
import org.junit.jupiter.api.Test;

class TerrainTextureIndexCodecTest {

    @Test
    void tvFamilyExpandedTextureListUsesFullTransposedClrByte() {
        TrackDocument document = tvDocumentWithTextureCount(68);
        document.getTerrain().setGridSize(256);
        document.getTerrain().setClrBytesPerCell(1);
        byte[] clr = new byte[256 * 256];
        clr[37 + 25 * 256] = 67;
        document.getTerrain().setClrData(clr);

        int terrainIndex = 25 + 37 * 256;

        assertEquals(67, TerrainTextureIndexCodec.readTextureIndex(document, terrainIndex));
        assertEquals(0, TerrainTextureIndexCodec.readTextureAlignment(document, terrainIndex));
    }

    @Test
    void tvFamilyCompactTextureListKeepsRowMajorPackedRotation() {
        TrackDocument document = tvDocumentWithTextureCount(61);
        document.getTerrain().setGridSize(256);
        document.getTerrain().setClrBytesPerCell(1);
        byte[] clr = new byte[256 * 256];
        clr[25 + 37 * 256] = (byte) (16 | (2 << 6));
        clr[37 + 25 * 256] = 9;
        document.getTerrain().setClrData(clr);

        int terrainIndex = 25 + 37 * 256;

        assertEquals(16, TerrainTextureIndexCodec.readTextureIndex(document, terrainIndex));
        assertEquals(2 << 14, TerrainTextureIndexCodec.readTextureAlignment(document, terrainIndex));
    }

    @Test
    void twoByteClrDecodingIsUnchangedForMtmTracks() {
        TrackDocument document = new TrackDocument();
        document.setTrackOrigin(TrackOrigin.MTM2);
        addTextures(document, 128);
        document.getTerrain().setGridSize(256);
        document.getTerrain().setClrBytesPerCell(2);
        byte[] clr = new byte[256 * 256 * 2];
        int terrainIndex = 25 + 37 * 256;
        int offset = terrainIndex * 2;
        int encoded = 0xC02A;
        clr[offset] = (byte) (encoded & 0xFF);
        clr[offset + 1] = (byte) ((encoded >>> 8) & 0xFF);
        document.getTerrain().setClrData(clr);

        assertEquals(42, TerrainTextureIndexCodec.readTextureIndex(document, terrainIndex));
        assertEquals(0xC000, TerrainTextureIndexCodec.readTextureAlignment(document, terrainIndex));
    }

    private static TrackDocument tvDocumentWithTextureCount(int textureCount) {
        TrackDocument document = new TrackDocument();
        document.setTrackOrigin(TrackOrigin.TERMINAL_VELOCITY);
        addTextures(document, textureCount);
        return document;
    }

    private static void addTextures(TrackDocument document, int textureCount) {
        for (int i = 0; i < textureCount; i++) {
            TrackTexture texture = new TrackTexture();
            texture.setName("TEXTURE" + i + ".RAW");
            document.getTextures().add(texture);
        }
    }
}
