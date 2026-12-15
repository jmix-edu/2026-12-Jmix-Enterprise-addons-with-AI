package com.company.wagonrepair.test_support;

import com.company.wagonrepair.rail.RailRoute;
import com.company.wagonrepair.rail.RailRouter;
import com.company.wagonrepair.rail.RouteProblem;
import io.jmix.maps.utils.GeometryUtils;
import org.jspecify.annotations.Nullable;
import org.locationtech.jts.geom.Coordinate;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * Свой источник пути вместо графа OSM - так же клиент подменяет его своим бином.
 * Путь: ломаная через точку посередине со сдвигом, км по пути = 1,5 x прямой.
 * Поле problem переключает ответ «путь не найден» (например, граф ещё грузится),
 * farTarget делает одну точку далёкой по пути.
 */
@TestConfiguration
public class FakeRailRouterConfiguration {

    @Bean
    @Primary
    public FakeRailRouter fakeRailRouter() {
        return new FakeRailRouter();
    }

    public static class FakeRailRouter implements RailRouter {

        public static final double DETOUR = 1.5;

        public volatile @Nullable RouteProblem problem;

        /** Путь в эту точку в сто раз длиннее прямой: «по прямой ближе, по рельсам дальше». */
        public volatile @Nullable Coordinate farTarget;

        @Override
        public RailRoute route(Coordinate from, Coordinate to) {
            double straight = RailRoute.straightKm(from.x, from.y, to.x, to.y);
            if (problem != null) {
                return RailRoute.notFound(straight, problem);
            }
            Coordinate middle = new Coordinate((from.x + to.x) / 2 + 0.3, (from.y + to.y) / 2 + 0.3);
            double detour = farTarget != null && farTarget.equals2D(to, 1e-9) ? 100 : DETOUR;
            return new RailRoute(GeometryUtils.getGeometryFactory().createLineString(
                    new Coordinate[]{from, middle, to}), straight * detour, straight, null);
        }
    }
}
