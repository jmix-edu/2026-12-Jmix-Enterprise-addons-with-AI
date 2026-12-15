package com.company.wagonrepair.rail;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.Coordinate;
import org.springframework.context.ApplicationEventPublisher;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Настоящий граф из ресурса: читается быстро, пути между учебными станциями находятся,
 * там, где прямой ветки нет, путь заметно длиннее прямой.
 */
class OsmRailGraphResourceTest {

    // широта, долгота учебных станций - как в DemoDataInitializer
    private static final double[][] TRAINING_STATIONS = {
            {55.8427, 37.5305}, {55.6716, 37.7301}, {55.4186, 36.8717}, {55.7953, 38.9757},
            {54.6337, 39.7134}, {54.1999, 37.5773}, {54.5451, 38.6201}, {54.8014, 38.2729},
            {59.8755, 30.4159}, {59.8058, 30.3885}, {56.8351, 35.8930}, {57.8860, 34.0609},
            {58.5266, 31.2501}, {59.7554, 31.0616}, {59.9211, 32.3003}, {57.6256, 39.8353},
            {59.2066, 39.8840}, {58.1866, 40.1857}, {57.7509, 40.8931}, {59.1409, 37.9267},
            {58.0411, 38.8775}, {56.2862, 43.8533}, {56.2282, 43.4545}, {55.5636, 42.0169},
            {55.4175, 43.8514}, {56.1287, 40.4108}, {56.3045, 41.3848},
    };

    private static OsmGraphRailRouter router;
    private static long loadMillis;

    @BeforeAll
    static void load() {
        ApplicationEventPublisher noEvents = event -> {
        };
        router = new OsmGraphRailRouter(true, noEvents);
        long started = System.currentTimeMillis();
        router.loadNow();
        loadMillis = System.currentTimeMillis() - started;
    }

    private static Coordinate at(double lat, double lon) {
        return new Coordinate(lon, lat);
    }

    @Test
    void graphLoadsWithinFiveSeconds() {
        assertThat(router.isReady()).isTrue();
        assertThat(loadMillis).isLessThan(5000);
    }

    @Test
    void rybinskVologdaGoesViaYaroslavl() {
        RailRoute route = router.route(at(58.0411, 38.8775), at(59.2066, 39.8840));
        assertThat(route.found()).isTrue();
        assertThat(route.railKm()).isGreaterThanOrEqualTo(1.8 * route.straightKm());
        assertThat(route.line().getNumPoints()).isGreaterThan(100);
    }

    @Test
    void arzamasMuromIsAlmostStraight() {
        RailRoute route = router.route(at(55.4175, 43.8514), at(55.5636, 42.0169));
        assertThat(route.found()).isTrue();
        assertThat(route.railKm()).isLessThanOrEqualTo(1.15 * route.straightKm());
    }

    @Test
    void allTrainingStationsSnapWithinOneKm() {
        RailGraph graph = graphOf(router);
        for (double[] s : TRAINING_STATIONS) {
            int v = graph.snap(s[1], s[0]);
            assertThat(v).as("станция %s", java.util.Arrays.toString(s)).isNotNegative();
            assertThat(RailRoute.straightKm(s[1], s[0], graph.lon(v), graph.lat(v))).isLessThan(1.0);
        }
    }

    @Test
    void stationOutsideGraphIsFarFromTrack() {
        // Екатеринбург вне охвата графа
        RailRoute route = router.route(at(56.8389, 60.6057), at(59.2066, 39.8840));
        assertThat(route.found()).isFalse();
        assertThat(route.problem()).isEqualTo(RouteProblem.FROM_FAR_FROM_TRACK);
    }

    private static RailGraph graphOf(OsmGraphRailRouter r) {
        try {
            var field = OsmGraphRailRouter.class.getDeclaredField("graph");
            field.setAccessible(true);
            return (RailGraph) field.get(r);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
