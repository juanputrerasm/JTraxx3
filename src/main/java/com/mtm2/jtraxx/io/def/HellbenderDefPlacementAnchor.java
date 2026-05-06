package com.mtm2.jtraxx.io.def;

/**
 * One calibration sample: raw DEF placement {@code X}/{@code Z} and the corresponding JTraxx editor map coordinates
 * (cell centre convention: {@code cell * 64 + 32}).
 */
public record HellbenderDefPlacementAnchor(int defX, int defZ, int mapX, int mapY) {}
