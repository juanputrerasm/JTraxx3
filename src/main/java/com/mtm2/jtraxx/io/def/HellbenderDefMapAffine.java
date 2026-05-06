package com.mtm2.jtraxx.io.def;

import java.util.List;
import java.util.Objects;

/**
 * Affine map from raw Hellbender DEF horizontal coordinates to JTraxx editor map plane (same units as
 * {@link com.mtm2.jtraxx.io.raw.GroundBoxLayerLoader} cell centres: {@code grid * 64 + 32}).
 *
 * <p><strong>Not wired:</strong> {@link TvDefLoader} uses {@link HellbenderFlightTerrainDefMapper} only; this type is kept for
 * experiments / tests ({@link HellbenderDefMapAffineTest}) and must not affect baseline placement.
 *
 * <p>{@code mapX = a * defX + b * defZ + c}, {@code mapY = d * defX + e * defZ + f}.
 *
 * <p>Use {@link #fromAnchorsLeastSquares} with <strong>at least four</strong> anchors spread across the map (NW, NE,
 * SW, SE, centre, …). {@link #fromAnchors} solves exactly three equations — appropriate only for non-degenerate
 * triangles in DEF space and map space.
 */
final class HellbenderDefMapAffine {

    private final double a;
    private final double b;
    private final double c;
    private final double d;
    private final double e;
    private final double f;

    HellbenderDefMapAffine(double a, double b, double c, double d, double e, double f) {
        this.a = a;
        this.b = b;
        this.c = c;
        this.d = d;
        this.e = e;
        this.f = f;
    }

    int mapX(int defX, int defZ) {
        return (int) Math.round(a * defX + b * defZ + c);
    }

    int mapY(int defX, int defZ) {
        return (int) Math.round(d * defX + e * defZ + f);
    }

    /**
     * Exact fit to three anchors. Prefer {@link #fromAnchorsLeastSquares} when anchors cluster in map space or when
     * more than three samples are available.
     */
    static HellbenderDefMapAffine fromAnchors(List<HellbenderDefPlacementAnchor> anchors) {
        Objects.requireNonNull(anchors, "anchors");
        if (anchors.size() < 3) {
            throw new IllegalArgumentException("Need at least 3 anchors for a 2D affine in (defX, defZ).");
        }
        HellbenderDefPlacementAnchor p0 = anchors.get(0);
        HellbenderDefPlacementAnchor p1 = anchors.get(1);
        HellbenderDefPlacementAnchor p2 = anchors.get(2);
        double[][] a = {
            { p0.defX(), p0.defZ(), 1.0 },
            { p1.defX(), p1.defZ(), 1.0 },
            { p2.defX(), p2.defZ(), 1.0 },
        };
        double[] bx = { p0.mapX(), p1.mapX(), p2.mapX() };
        double[] by = { p0.mapY(), p1.mapY(), p2.mapY() };
        double[] solX = solve3x3Augmented(a, bx);
        double[] solY = solve3x3Augmented(a, by);
        return new HellbenderDefMapAffine(solX[0], solX[1], solX[2], solY[0], solY[1], solY[2]);
    }

    /**
     * Least-squares fit minimizing error in map X and map Y over {@code N ≥ 4} anchors. Requires anchors that span
     * both DEF axes (non-degenerate normal equations).
     */
    static HellbenderDefMapAffine fromAnchorsLeastSquares(List<HellbenderDefPlacementAnchor> anchors) {
        Objects.requireNonNull(anchors, "anchors");
        if (anchors.size() < 4) {
            throw new IllegalArgumentException("Need at least 4 anchors for a stable least-squares affine.");
        }
        double ata00 = 0;
        double ata01 = 0;
        double ata02 = 0;
        double ata11 = 0;
        double ata12 = 0;
        double ata22 = 0;
        double atbx0 = 0;
        double atbx1 = 0;
        double atbx2 = 0;
        double atby0 = 0;
        double atby1 = 0;
        double atby2 = 0;
        for (HellbenderDefPlacementAnchor p : anchors) {
            double x = p.defX();
            double z = p.defZ();
            double mx = p.mapX();
            double my = p.mapY();
            ata00 += x * x;
            ata01 += x * z;
            ata02 += x;
            ata11 += z * z;
            ata12 += z;
            ata22 += 1;
            atbx0 += x * mx;
            atbx1 += z * mx;
            atbx2 += mx;
            atby0 += x * my;
            atby1 += z * my;
            atby2 += my;
        }
        double[][] a = {
            { ata00, ata01, ata02 },
            { ata01, ata11, ata12 },
            { ata02, ata12, ata22 },
        };
        double[] solX = solve3x3Augmented(a, new double[] { atbx0, atbx1, atbx2 });
        double[] solY = solve3x3Augmented(a, new double[] { atby0, atby1, atby2 });
        return new HellbenderDefMapAffine(solX[0], solX[1], solX[2], solY[0], solY[1], solY[2]);
    }

    /**
     * Axis-aligned fallback when no anchor list exists: {@code mapX = s*defX + tx}, {@code mapY = s*defZ + ty} with
     * {@code s = 64 / 2^20} (one terrain cell per DEF fixed-point cell along each axis), matching ground-box spacing
     * in editor units — not a claim that DEF and RA layers share the same absolute origin.
     */
    static HellbenderDefMapAffine axisAlignedCellScale(int hellbenderGridOffsetX, int hellbenderGridOffsetZ, int cellSize) {
        double s = cellSize / 1048576.0;
        double half = cellSize / 2.0;
        double tx = half + hellbenderGridOffsetX * cellSize;
        double ty = half + hellbenderGridOffsetZ * cellSize;
        return new HellbenderDefMapAffine(s, 0.0, tx, 0.0, s, ty);
    }

    private static double[] solve3x3Augmented(double[][] A, double[] b) {
        double[][] a = new double[3][4];
        for (int i = 0; i < 3; i++) {
            System.arraycopy(A[i], 0, a[i], 0, 3);
            a[i][3] = b[i];
        }
        for (int col = 0; col < 3; col++) {
            int pivot = col;
            for (int r = col + 1; r < 3; r++) {
                if (Math.abs(a[r][col]) > Math.abs(a[pivot][col])) {
                    pivot = r;
                }
            }
            double[] tmp = a[col];
            a[col] = a[pivot];
            a[pivot] = tmp;
            double div = a[col][col];
            if (Math.abs(div) < 1e-30) {
                throw new IllegalArgumentException("Singular anchor system; points may be collinear.");
            }
            for (int j = col; j < 4; j++) {
                a[col][j] /= div;
            }
            for (int r = 0; r < 3; r++) {
                if (r == col) {
                    continue;
                }
                double f = a[r][col];
                for (int j = col; j < 4; j++) {
                    a[r][j] -= f * a[col][j];
                }
            }
        }
        return new double[] { a[0][3], a[1][3], a[2][3] };
    }
}
