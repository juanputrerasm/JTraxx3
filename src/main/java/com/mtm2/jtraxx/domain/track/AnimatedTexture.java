package com.mtm2.jtraxx.domain.track;

import java.util.ArrayList;
import java.util.List;

public final class AnimatedTexture {
    private int period;
    private final List<String> frameTextureNames = new ArrayList<>();

    public int getPeriod() {
        return period;
    }

    public void setPeriod(int period) {
        this.period = period;
    }

    public List<String> getFrameTextureNames() {
        return frameTextureNames;
    }
}


