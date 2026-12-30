package com.mtm2.jtraxx.editor;

import com.mtm2.jtraxx.domain.track.TrackBox;
import com.mtm2.jtraxx.domain.track.TrackGroundBox;
import com.mtm2.jtraxx.domain.track.TrackDocument;

/**
 * Copy helpers for mutable track objects.
 */
public final class ClipboardService {

    public TrackBox copyBox(TrackBox source) {
        TrackBox copy = new TrackBox();
        copy.setPosition(source.getPosition() != null ? source.getPosition().clone() : new int[3]);
        copy.setTheta(source.getTheta());
        copy.setPhi(source.getPhi());
        copy.setPsi(source.getPsi());
        copy.setLength(source.getLength());
        copy.setWidth(source.getWidth());
        copy.setHeight(source.getHeight());
        copy.setMass(source.getMass());
        copy.setBvel(source.getBvel() != null ? source.getBvel().clone() : new float[3]);
        copy.setP(source.getP());
        copy.setQ(source.getQ());
        copy.setR(source.getR());
        copy.setType(source.getType());
        copy.setFlags(source.getFlags());
        copy.setPriority(source.getPriority());
        copy.setSoundContinuous(source.getSoundContinuous());
        copy.setSoundImpact(source.getSoundImpact());
        copy.setCheckpointSequence(source.getCheckpointSequence());
        copy.setHeightAboveGround(source.getHeightAboveGround());
        copy.setzFraction(source.getzFraction());
        copy.setCrushX(source.getCrushX());
        copy.setCrushY(source.getCrushY());
        copy.setCrushZ(source.getCrushZ());
        copy.setModelName(source.getModelName());
        copy.setCrushName(source.getCrushName());
        return copy;
    }

    public TrackGroundBox copyGroundBox(TrackGroundBox source) {
        TrackGroundBox copy = new TrackGroundBox();
        copy.setX(source.getX());
        copy.setY(source.getY());
        copy.setWidth(source.getWidth());
        copy.setHeight(source.getHeight());
        copy.setLower(source.getLower());
        copy.setUpper(source.getUpper());
        copy.setFaceTexture(source.getFaceTexture() != null ? source.getFaceTexture().clone() : new int[6]);
        copy.setMidX(source.getMidX());
        copy.setMidY(source.getMidY());
        copy.setMidZ(source.getMidZ());
        return copy;
    }
}


