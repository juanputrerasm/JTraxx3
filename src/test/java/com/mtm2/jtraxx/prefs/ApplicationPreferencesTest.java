package com.mtm2.jtraxx.prefs;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class ApplicationPreferencesTest {
    @Test
    void defaultsEnableTerrainOcclusionForObjectAndGroundBoxGrids() {
        assertTrue(ApplicationPreferences.defaults().terrainOccludesObjectAndGroundBoxGrids());
    }

    @Test
    void recentTracksKeepTenDistinctMostRecentEntries() {
        ApplicationPreferences preferences = ApplicationPreferences.defaults();
        for (int i = 0; i < 12; i++) {
            preferences = preferences.withRecentTrackLoaded(Path.of("tracks", "track-" + i + ".txx"));
        }

        preferences = preferences.withRecentTrackLoaded(Path.of("tracks", "track-5.txx"));
        List<Path> recent = preferences.recentTrackPaths();

        assertEquals(10, recent.size());
        assertEquals(Path.of("tracks", "track-5.txx").toAbsolutePath().normalize(), recent.get(0));
        assertEquals(Path.of("tracks", "track-11.txx").toAbsolutePath().normalize(), recent.get(1));
        assertEquals(Path.of("tracks", "track-2.txx").toAbsolutePath().normalize(), recent.get(9));
    }
}
