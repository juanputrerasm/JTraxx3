package com.mtm2.jtraxx.domain.track;

public final class TrackTextureTransition {
    private String name = "Transition";
    private final int[] grid = new int[9];
    private int base = -1;
    private int threshold = 127;
    private int minAlt = 0;
    private int maxAlt = 255;
    private boolean invert;
    private boolean fillToMax = true;
    private boolean fillToMin = true;

    public TrackTextureTransition() {
        for (int i = 0; i < 9; i++) grid[i] = -1;
    }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    /** Flat 3×3 grid of texture indices; index = row*3+col; -1 = unset. */
    public int[] getGrid() { return grid; }

    public int getBase() { return base; }
    public void setBase(int base) { this.base = base; }

    public int getThreshold() { return threshold; }
    public void setThreshold(int threshold) { this.threshold = threshold; }

    public int getMinAlt() { return minAlt; }
    public void setMinAlt(int minAlt) { this.minAlt = minAlt; }

    public int getMaxAlt() { return maxAlt; }
    public void setMaxAlt(int maxAlt) { this.maxAlt = maxAlt; }

    public boolean isInvert() { return invert; }
    public void setInvert(boolean invert) { this.invert = invert; }

    public boolean isFillToMax() { return fillToMax; }
    public void setFillToMax(boolean fillToMax) { this.fillToMax = fillToMax; }

    public boolean isFillToMin() { return fillToMin; }
    public void setFillToMin(boolean fillToMin) { this.fillToMin = fillToMin; }
}
