package com.guitarbill.jtraxx3.prefs;

import java.nio.file.Path;

/**
 * Portable replacement for registry-backed legacy preferences.
 */
public record ApplicationPreferences(
        Path artFolder,
        Path modelsFolder,
        Path podFolder,
        Path sitFolder,
        Path soundFolder) {
}
