package com.mtm2.jtraxx.editor;

import com.mtm2.jtraxx.domain.track.TrackGroundBox;
import com.mtm2.jtraxx.domain.track.TrackDocument;

/**
 * Stateless ground-box edit helpers.
 */
public final class GroundBoxEditService {

    public void updateDerivedFields(TrackGroundBox groundBox) {
        groundBox.setMidX((groundBox.getX() << 6) + (groundBox.getWidth() << 5));
        groundBox.setMidY((groundBox.getY() << 6) + (groundBox.getHeight() << 5));
        groundBox.setMidZ((groundBox.getLower() + groundBox.getUpper()) / 2);
    }

    public int[] ensureFaceTexture(TrackGroundBox groundBox) {
        int[] faceTexture = groundBox.getFaceTexture();
        if (faceTexture == null || faceTexture.length < 6) {
            int[] copy = new int[6];
            if (faceTexture != null) {
                System.arraycopy(faceTexture, 0, copy, 0, Math.min(faceTexture.length, copy.length));
            }
            groundBox.setFaceTexture(copy);
            return copy;
        }
        return faceTexture;
    }

    public int encodedTextureWithPreservedAlignment(int current, int textureIndex) {
        return TexturePaintService.encodedTextureWithPreservedAlignment(current, textureIndex);
    }

    public void transformTextures(TrackGroundBox groundBox, boolean rotate) {
        int[] faceTexture = ensureFaceTexture(groundBox);
        for (int i = 0; i < faceTexture.length; i++) {
            faceTexture[i] = rotate ? rotateEncodedTexture(faceTexture[i]) : mirrorEncodedTexture(faceTexture[i]);
        }
    }

    public int rotateEncodedTexture(int value) {
        return TexturePaintService.rotateEncodedTexture(value);
    }

    public int mirrorEncodedTexture(int value) {
        return TexturePaintService.mirrorEncodedTexture(value);
    }
}


