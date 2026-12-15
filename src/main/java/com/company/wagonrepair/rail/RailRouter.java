package com.company.wagonrepair.rail;

import org.jspecify.annotations.Nullable;
import org.locationtech.jts.geom.Coordinate;

import java.util.ArrayList;
import java.util.List;

/**
 * Источник пути по рельсам. Экраны знают только этот интерфейс.
 * На стенде - {@link OsmGraphRailRouter} (граф OpenStreetMap внутри приложения).
 * В своём приложении его заменяют своим бином с аннотацией @Primary: граф своей сети,
 * внешний маршрутизатор или учётная система с тарифными расстояниями.
 * Координаты: x - долгота, y - широта.
 */
public interface RailRouter {

    RailRoute route(Coordinate from, Coordinate to);

    /**
     * Километры по пути от одной точки до нескольких; null - путь не найден.
     * Реализация по умолчанию зовёт route() для каждой цели, граф делает это за один проход.
     */
    default List<@Nullable Double> railKmTo(Coordinate from, List<Coordinate> targets) {
        List<@Nullable Double> result = new ArrayList<>(targets.size());
        for (Coordinate target : targets) {
            result.add(route(from, target).railKm());
        }
        return result;
    }
}
