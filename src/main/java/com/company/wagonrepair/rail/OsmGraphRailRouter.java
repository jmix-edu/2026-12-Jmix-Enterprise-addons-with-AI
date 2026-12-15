package com.company.wagonrepair.rail;

import io.jmix.maps.utils.GeometryUtils;
import org.jspecify.annotations.Nullable;
import org.locationtech.jts.geom.Coordinate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Путь по рельсам на графе OpenStreetMap из ресурса data/rail-graph.bin.gz.
 * Граф грузится в фоне после старта, вход в приложение не ждёт; до загрузки путь не ищется
 * (GRAPH_LOADING), экраны рисуют прямую. Свойство wr.rail-graph.enabled=false выключает граф
 * (в тестах).
 */
@Component
public class OsmGraphRailRouter implements RailRouter {

    private static final Logger log = LoggerFactory.getLogger(OsmGraphRailRouter.class);
    public static final String RESOURCE = "com/company/wagonrepair/data/rail-graph.bin.gz";

    private final boolean enabled;
    private final ApplicationEventPublisher events;
    private volatile @Nullable RailGraph graph;
    private volatile boolean failed;

    public OsmGraphRailRouter(@Value("${wr.rail-graph.enabled:true}") boolean enabled,
                              ApplicationEventPublisher events) {
        this.enabled = enabled;
        this.events = events;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onApplicationReady() {
        if (!enabled) {
            return;
        }
        Thread loader = new Thread(this::loadNow, "rail-graph-loader");
        loader.setDaemon(true);
        loader.start();
    }

    /**
     * Читает граф сразу, в текущем потоке. Вызывается загрузчиком и тестами.
     */
    public void loadNow() {
        long started = System.currentTimeMillis();
        try (InputStream in = new ClassPathResource(RESOURCE).getInputStream()) {
            RailGraph loaded = RailGraph.read(in);
            graph = loaded;
            log.info("Граф путей загружен за {} мс: {} узлов. {}",
                    System.currentTimeMillis() - started, loaded.size(), loaded.getHeader());
            events.publishEvent(new RailGraphLoadedEvent(this));
        } catch (IOException | RuntimeException e) {
            failed = true;
            log.error("Граф путей не загружен, пути будут по прямой", e);
        }
    }

    public boolean isReady() {
        return graph != null;
    }

    @Override
    public RailRoute route(Coordinate from, Coordinate to) {
        double straight = RailRoute.straightKm(from.x, from.y, to.x, to.y);
        RailGraph g = graph;
        if (g == null) {
            return RailRoute.notFound(straight, unavailable());
        }
        int a = g.snap(from.x, from.y);
        if (a < 0) {
            return RailRoute.notFound(straight, RouteProblem.FROM_FAR_FROM_TRACK);
        }
        int b = g.snap(to.x, to.y);
        if (b < 0) {
            return RailRoute.notFound(straight, RouteProblem.TO_FAR_FROM_TRACK);
        }
        int[] path = g.path(a, b);
        if (path.length == 0) {
            return RailRoute.notFound(straight, RouteProblem.NO_PATH);
        }
        // линия: точка станции, узлы пути, точка станции назначения
        Coordinate[] points = new Coordinate[path.length + 2];
        points[0] = new Coordinate(from.x, from.y);
        for (int i = 0; i < path.length; i++) {
            points[i + 1] = new Coordinate(g.lon(path[i]), g.lat(path[i]));
        }
        points[points.length - 1] = new Coordinate(to.x, to.y);
        double railKm = g.lengthKm(path)
                + RailRoute.straightKm(from.x, from.y, g.lon(a), g.lat(a))
                + RailRoute.straightKm(to.x, to.y, g.lon(b), g.lat(b));
        return new RailRoute(GeometryUtils.getGeometryFactory().createLineString(points),
                railKm, straight, null);
    }

    @Override
    public List<@Nullable Double> railKmTo(Coordinate from, List<Coordinate> targets) {
        RailGraph g = graph;
        List<@Nullable Double> result = new ArrayList<>(targets.size());
        int a = g == null ? -1 : g.snap(from.x, from.y);
        if (g == null || a < 0) {
            targets.forEach(t -> result.add(null));
            return result;
        }
        int[] nodes = new int[targets.size()];
        for (int i = 0; i < nodes.length; i++) {
            nodes[i] = g.snap(targets.get(i).x, targets.get(i).y);
        }
        int[] reachable = java.util.Arrays.stream(nodes).filter(v -> v >= 0).toArray();
        double[] weights = g.weightsTo(a, reachable);
        for (int i = 0, r = 0; i < nodes.length; i++) {
            if (nodes[i] < 0) {
                result.add(null);
                continue;
            }
            double w = weights[r++];
            // для сравнения депо между собой берём вес пути (км со штрафом подъездных)
            result.add(Double.isInfinite(w) ? null : w);
        }
        return result;
    }

    private RouteProblem unavailable() {
        return enabled && !failed ? RouteProblem.GRAPH_LOADING : RouteProblem.GRAPH_UNAVAILABLE;
    }
}
