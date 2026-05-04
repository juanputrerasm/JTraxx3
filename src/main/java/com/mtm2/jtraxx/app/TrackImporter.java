package com.mtm2.jtraxx.app;

import java.io.IOException;
import java.nio.file.Path;

/**
 * Format-specific track importer.
 */
public interface TrackImporter {

    boolean supports(Path source);

    TrackImportResult importTrack(TrackImportRequest request) throws IOException;
}
