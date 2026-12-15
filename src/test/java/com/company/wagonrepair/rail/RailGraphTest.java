package com.company.wagonrepair.rail;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * Граф путей на маленьком синтетическом примере: кратчайший путь, штраф подъездных,
 * недостижимость, привязка точки к главному пути.
 */
class RailGraphTest {

    // квадрат 0-1-2-3 со стороной ~0,1 градуса; 4 - отдельный узел; 5 - узел только подъездного пути
    private static final float[] LON = {37.0f, 37.1f, 37.1f, 37.0f, 40.0f, 37.01f};
    private static final float[] LAT = {55.0f, 55.0f, 55.1f, 55.1f, 55.0f, 55.01f};
    private static final boolean[] MAIN = {true, true, true, true, true, false};

    private RailGraph square() {
        // рёбра: стороны квадрата по 10 км, диагональ 0-2 через подъездной 5 короче по длине, но с весом x3
        return new RailGraph(LON, LAT, MAIN,
                new int[]{0, 1, 2, 3, 0, 5},
                new int[]{1, 2, 3, 0, 5, 2},
                new float[]{10, 10, 10, 10, 21, 21},
                new float[]{10, 10, 10, 10, 7, 7});
    }

    @Test
    void shortestPathFollowsEdges() {
        RailGraph graph = square();
        int[] path = graph.path(0, 2);
        assertThat(path).hasSize(3);
        assertThat(path[0]).isEqualTo(0);
        assertThat(path[2]).isEqualTo(2);
        assertThat(graph.lengthKm(path)).isCloseTo(20.0, within(1e-6));
    }

    @Test
    void sidingPenaltyAvoidsShortcut() {
        int[] path = square().path(0, 2);
        assertThat(path).doesNotContain(5);
    }

    @Test
    void unreachableGivesEmptyPath() {
        assertThat(square().path(0, 4)).isEmpty();
    }

    @Test
    void sameNodeGivesZeroKm() {
        RailGraph graph = square();
        int[] path = graph.path(1, 1);
        assertThat(path).containsExactly(1);
        assertThat(graph.lengthKm(path)).isZero();
    }

    @Test
    void snapBeyondThresholdIsProblem() {
        // ~0,1 градуса восточнее узла 4 = ~6,4 км, порог 5 км
        assertThat(square().snap(40.1, 55.0)).isEqualTo(-1);
        assertThat(square().snap(37.001, 55.0)).isEqualTo(0);
    }

    @Test
    void snapIgnoresNonMainNodes() {
        // точка прямо на подъездном узле 5 привязывается к ближайшему главному узлу
        int snapped = square().snap(37.01, 55.01);
        assertThat(snapped).isEqualTo(0);
    }

    @Test
    void weightsToManyTargets() {
        double[] weights = square().weightsTo(0, new int[]{1, 2, 4});
        assertThat(weights[0]).isCloseTo(10.0, within(1e-6));
        assertThat(weights[1]).isCloseTo(20.0, within(1e-6));
        assertThat(weights[2]).isInfinite();
    }
}
