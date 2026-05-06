package com.mtm2.jtraxx.io.def;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class HellbenderDefMapAffineTest {

    @Test
    void fromAnchorsLeastSquares_recoversKnownAffineFromFourSamples() {
        double a = 1e-4;
        double b = 2e-5;
        double c = 500;
        double d = -3e-5;
        double e = 1.1e-4;
        double f = 600;
        record P(int dx, int dz) {}
        List<P> pts = List.of(new P(0, 0), new P(1_000_000, 0), new P(0, 2_000_000), new P(-500_000, 1_500_000));
        List<HellbenderDefPlacementAnchor> anchors =
                pts.stream()
                        .map(
                                p ->
                                        new HellbenderDefPlacementAnchor(
                                                p.dx,
                                                p.dz,
                                                (int) Math.round(a * p.dx + b * p.dz + c),
                                                (int) Math.round(d * p.dx + e * p.dz + f)))
                        .toList();
        HellbenderDefMapAffine fit = HellbenderDefMapAffine.fromAnchorsLeastSquares(anchors);
        for (P p : pts) {
            assertEquals((int) Math.round(a * p.dx + b * p.dz + c), fit.mapX(p.dx, p.dz));
            assertEquals((int) Math.round(d * p.dx + e * p.dz + f), fit.mapY(p.dx, p.dz));
        }
    }
}
