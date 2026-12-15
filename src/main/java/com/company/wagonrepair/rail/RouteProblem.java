package com.company.wagonrepair.rail;

/**
 * Почему путь по рельсам не найден. Подписи - в messages_ru.properties, ключ routeProblem.ИМЯ.
 */
public enum RouteProblem {
    /** Граф ещё загружается после старта приложения. */
    GRAPH_LOADING,
    /** Граф выключен свойством wr.rail-graph.enabled или не прочитался. */
    GRAPH_UNAVAILABLE,
    /** У станции нет координат. */
    NO_COORDINATES,
    /** Станция отправления дальше 5 км от главного пути (или вне охвата графа). */
    FROM_FAR_FROM_TRACK,
    /** Станция назначения дальше 5 км от главного пути (или вне охвата графа). */
    TO_FAR_FROM_TRACK,
    /** Станции в разных несвязанных частях сети. */
    NO_PATH
}
