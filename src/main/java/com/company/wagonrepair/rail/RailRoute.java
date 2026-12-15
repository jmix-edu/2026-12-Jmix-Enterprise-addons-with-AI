package com.company.wagonrepair.rail;

import org.jspecify.annotations.Nullable;
import org.locationtech.jts.geom.LineString;

/**
 * Результат поиска пути: линия по рельсам и километры по пути, километры по прямой.
 * Если путь не найден, line и railKm пусты, а problem говорит почему.
 */
public record RailRoute(@Nullable LineString line,
                        @Nullable Double railKm,
                        double straightKm,
                        @Nullable RouteProblem problem) {

    public static RailRoute notFound(double straightKm, RouteProblem problem) {
        return new RailRoute(null, null, straightKm, problem);
    }

    public boolean found() {
        return problem == null;
    }

    /**
     * Километры по прямой: долгота умножается на косинус средней широты. На расстояниях
     * в сотни километров ошибка - доли процента, для сравнения с путём этого хватает.
     */
    public static double straightKm(double lon1, double lat1, double lon2, double lat2) {
        double p = Math.toRadians((lat1 + lat2) / 2);
        return Math.hypot((lon2 - lon1) * 111.32 * Math.cos(p), (lat2 - lat1) * 110.57);
    }
}
