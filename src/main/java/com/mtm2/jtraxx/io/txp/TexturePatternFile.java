package com.mtm2.jtraxx.io.txp;

import java.util.ArrayList;
import java.util.List;

/**
 * Legacy Traxx pattern file (`TXPH1`) container.
 */
public final class TexturePatternFile {
    private final List<TexturePattern> patterns = new ArrayList<>();

    public List<TexturePattern> getPatterns() {
        return patterns;
    }
}
