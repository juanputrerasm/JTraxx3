package com.mtm2.jtraxx.app;

import com.mtm2.jtraxx.io.podtrack.PodTrackLoader;
import com.mtm2.jtraxx.io.sit.TrackEdSitLoader;
import com.mtm2.jtraxx.io.txx.TxxTrackReader;
import com.mtm2.jtraxx.prefs.ApplicationPreferences;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Ordered registry for track importers.
 */
public final class TrackImporterRegistry {
    private final List<TrackImporter> importers;

    public TrackImporterRegistry(List<TrackImporter> importers) {
        this.importers = List.copyOf(importers);
    }

    public static TrackImporterRegistry defaults() {
        List<TrackImporter> importers = new ArrayList<>();
        importers.add(new ExtensionTrackImporter(".pod") {
            @Override
            public TrackImportResult importTrack(TrackImportRequest request) throws IOException {
                PodTrackLoader loader = new PodTrackLoader(request.progressListener());
                var opened = request.openedPod();
                return new TrackImportResult(
                        opened != null
                                ? loader.load(opened.archive(), request.source(), request.trackIndex())
                                : loader.load(request.source(), request.trackIndex()),
                        List.of(),
                        TrackLoadPolicy.viewOnly(TrackLoadPolicy.SourceKind.POD));
            }
        });
        importers.add(new ExtensionTrackImporter(".txx") {
            @Override
            public TrackImportResult importTrack(TrackImportRequest request) throws IOException {
                ApplicationPreferences preferences = request.preferences();
                TrackLoadResult result = new TxxTrackReader(
                        request.progressListener(),
                        preferences.artFolder(),
                        preferences.modelsFolder())
                        .readWithReport(request.source());
                return new TrackImportResult(
                        result.document(),
                        result.warnings(),
                        TrackLoadPolicy.editable(TrackLoadPolicy.SourceKind.TXX));
            }
        });
        importers.add(new ExtensionTrackImporter(".sit") {
            @Override
            public TrackImportResult importTrack(TrackImportRequest request) throws IOException {
                ApplicationPreferences preferences = request.preferences();
                TrackLoadResult result = new TrackEdSitLoader(
                        request.progressListener(),
                        preferences.artFolder(),
                        preferences.modelsFolder())
                        .loadWithReport(request.source());
                return new TrackImportResult(
                        result.document(),
                        result.warnings(),
                        TrackLoadPolicy.editable(TrackLoadPolicy.SourceKind.SIT));
            }
        });
        return new TrackImporterRegistry(importers);
    }

    public Optional<TrackImporter> find(Path source) {
        return importers.stream()
                .filter(importer -> importer.supports(source))
                .findFirst();
    }

    private abstract static class ExtensionTrackImporter implements TrackImporter {
        private final String extension;

        ExtensionTrackImporter(String extension) {
            this.extension = extension.toLowerCase(Locale.ROOT);
        }

        @Override
        public boolean supports(Path source) {
            String fileName = source.getFileName().toString().toLowerCase(Locale.ROOT);
            return fileName.endsWith(extension);
        }
    }
}
