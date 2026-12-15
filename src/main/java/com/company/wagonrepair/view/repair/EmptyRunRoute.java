package com.company.wagonrepair.view.repair;

import com.company.wagonrepair.entity.Depot;
import com.company.wagonrepair.entity.Station;

import java.util.List;

/**
 * Помощник экрана «Порожний пробег»: определяет, попадает ли ремонт в депо, ближайшее
 * к станции отцепки - по километрам пути, а если пути нет, по прямой.
 */
public final class EmptyRunRoute {

    private EmptyRunRoute() {
    }

    /**
     * true, если депо — одно из ближайших к станции. Депо без координат в
     * кандидаты не входят; при равенстве минимума ближайшими считаются все
     * такие депо. Без координат станции или депо — false.
     */
    public static boolean isNearestDepot(Station station, Depot depot, List<Depot> depots) {
        if (station == null || depot == null || depots == null) {
            return false;
        }
        if (station.getLatitude() == null || station.getLongitude() == null
                || depot.getLatitude() == null || depot.getLongitude() == null) {
            return false;
        }

        double target = distance(station, depot);
        double min = Double.MAX_VALUE;
        for (Depot candidate : depots) {
            if (candidate.getLatitude() == null || candidate.getLongitude() == null) {
                continue;
            }
            min = Math.min(min, distance(station, candidate));
        }

        return min != Double.MAX_VALUE && target <= min;
    }

    /**
     * true, если километры до депо - минимум среди известных. Если до депо путь не найден
     * (null) - null: решать по прямой.
     */
    public static Boolean isNearestByKm(Integer depotIndex, List<Double> kmToDepots) {
        Double target = kmToDepots.get(depotIndex);
        if (target == null) {
            return null;
        }
        return kmToDepots.stream().filter(java.util.Objects::nonNull).allMatch(km -> target <= km);
    }

    // Квадрат расстояния в градусах с cos(latitude) — то же приближение, что в DemoDataInitializer
    private static double distance(Station station, Depot depot) {
        double dLat = station.getLatitude() - depot.getLatitude();
        double dLon = (station.getLongitude() - depot.getLongitude())
                * Math.cos(Math.toRadians(station.getLatitude()));
        return dLat * dLat + dLon * dLon;
    }
}
