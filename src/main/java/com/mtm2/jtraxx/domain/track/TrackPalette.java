package com.mtm2.jtraxx.domain.track;

public final class TrackPalette {
    /** Colours 246 to 255, which Windows keeps for itself; Traxx sets them in every palette it loads. */
    private static final byte[][] SYSTEM_COLOURS = {
            {(byte) 224, (byte) 224, (byte) 224},
            {(byte) 160, (byte) 160, (byte) 164},
            {(byte) 128, (byte) 128, (byte) 128},
            {(byte) 255, 0, 0},
            {0, (byte) 255, 0},
            {(byte) 255, (byte) 255, 0},
            {0, 0, (byte) 255},
            {(byte) 255, 0, (byte) 255},
            {0, (byte) 255, (byte) 255},
            {(byte) 255, (byte) 255, (byte) 255},
    };

    private String name;
    private byte[] actData;

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public byte[] getActData() {
        return actData;
    }

    public void setActData(byte[] actData) {
        this.actData = actData;
    }

    /** Sets the system colours in a palette of 256 colours. */
    public static void applySystemColours(byte[] rgb768) {
        if (rgb768 == null || rgb768.length != 768) {
            return;
        }
        for (int i = 0; i < SYSTEM_COLOURS.length; i++) {
            System.arraycopy(SYSTEM_COLOURS[i], 0, rgb768, (246 + i) * 3, 3);
        }
    }
}
