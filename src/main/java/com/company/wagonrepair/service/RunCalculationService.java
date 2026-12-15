package com.company.wagonrepair.service;

import com.company.wagonrepair.entity.RunCalculation;
import com.company.wagonrepair.entity.Station;
import com.company.wagonrepair.rail.RailGraphLoadedEvent;
import com.company.wagonrepair.rail.RailRoute;
import com.company.wagonrepair.rail.RailRouter;
import com.company.wagonrepair.rail.RouteProblem;
import io.jmix.core.FetchPlan;
import io.jmix.core.SaveContext;
import io.jmix.core.UnconstrainedDataManager;
import io.jmix.core.event.EntitySavingEvent;
import io.jmix.core.security.SystemAuthenticator;
import org.jspecify.annotations.Nullable;
import org.locationtech.jts.geom.Coordinate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Расчёт прогона: километры по пути и по прямой. Считает при каждом сохранении, а когда
 * граф путей загрузился - засевает демо-пары (если таблица пуста) и досчитывает строки,
 * сохранённые, пока граф грузился.
 */
@Service
public class RunCalculationService {

    private static final Logger log = LoggerFactory.getLogger(RunCalculationService.class);

    /** Демо-пары по кодам ЕСР: где прямой ветки нет и где путь почти прямой. */
    static final String[][] DEMO_PAIRS = {
            {"312301", "300107"}, // Рыбинск-Товарный → Вологда I: через Ярославль
            {"061502", "310005"}, // Тверь → Ярославль-Главный
            {"305007", "260003"}, // Кострома → Нижний Новгород-Сортировочный
            {"302304", "310005"}, // Череповец I → Ярославль-Главный: через Вологду
            {"040101", "050009"}, // Великий Новгород → Бологое-Московское
            {"244208", "240000"}, // Арзамас II → Муром I: почти по прямой
    };

    private final RailRouter router;
    private final UnconstrainedDataManager dataManager;
    private final SystemAuthenticator systemAuthenticator;

    public RunCalculationService(RailRouter router, UnconstrainedDataManager dataManager,
                                 SystemAuthenticator systemAuthenticator) {
        this.router = router;
        this.dataManager = dataManager;
        this.systemAuthenticator = systemAuthenticator;
    }

    @EventListener
    public void onSaving(final EntitySavingEvent<RunCalculation> event) {
        calculate(event.getEntity());
    }

    @EventListener
    public void onGraphLoaded(final RailGraphLoadedEvent event) {
        systemAuthenticator.runWithSystem(() -> {
            seedIfEmpty();
            recalculateMissing();
        });
    }

    /**
     * Путь для строки таблицы; без координат у станции - NO_COORDINATES.
     */
    public RailRoute routeOf(RunCalculation calculation) {
        Coordinate from = coordinate(calculation.getFromStation());
        Coordinate to = coordinate(calculation.getToStation());
        if (from == null || to == null) {
            return RailRoute.notFound(0, RouteProblem.NO_COORDINATES);
        }
        return router.route(from, to);
    }

    /**
     * Демо-пары, если расчётов ещё нет. Отдельно от DemoDataInitializer: тот работает только
     * на пустой базе, а таблица расчётов появляется и в базе, где данные уже есть.
     */
    public void seedIfEmpty() {
        if (!dataManager.load(RunCalculation.class).all().maxResults(1).list().isEmpty()) {
            return;
        }
        List<String> codes = java.util.Arrays.stream(DEMO_PAIRS).flatMap(java.util.Arrays::stream).toList();
        Map<String, Station> stations = dataManager.load(Station.class)
                .query("select e from wr_Station e where e.code in :codes")
                .parameter("codes", codes)
                .list().stream()
                .collect(Collectors.toMap(Station::getCode, Function.identity()));
        SaveContext ctx = new SaveContext();
        for (String[] pair : DEMO_PAIRS) {
            Station from = stations.get(pair[0]);
            Station to = stations.get(pair[1]);
            if (from == null || to == null) {
                continue;
            }
            RunCalculation calculation = dataManager.create(RunCalculation.class);
            calculation.setFromStation(from);
            calculation.setToStation(to);
            ctx.saving(calculation);
        }
        dataManager.save(ctx);
        log.info("Демо-пары расчёта прогона: {}", ctx.getEntitiesToSave().size());
    }

    /**
     * Пересчитать строки без километров по пути (сохранены до загрузки графа).
     */
    public void recalculateMissing() {
        List<RunCalculation> missing = dataManager.load(RunCalculation.class)
                .query("select e from wr_RunCalculation e where e.railKm is null")
                .fetchPlan(fp -> fp.addFetchPlan(FetchPlan.BASE)
                        .add("fromStation", FetchPlan.BASE)
                        .add("toStation", FetchPlan.BASE))
                .list();
        if (!missing.isEmpty()) {
            SaveContext ctx = new SaveContext();
            missing.forEach(ctx::saving);
            dataManager.save(ctx);
        }
    }

    void calculate(RunCalculation calculation) {
        RailRoute route = routeOf(calculation);
        calculation.setRailKm(round(route.railKm()));
        calculation.setStraightKm(route.problem() == RouteProblem.NO_COORDINATES ? null : round(route.straightKm()));
        calculation.setCalculatedAt(OffsetDateTime.now());
    }

    private static @Nullable Double round(@Nullable Double km) {
        return km == null ? null : Math.round(km * 10) / 10.0;
    }

    private static @Nullable Coordinate coordinate(@Nullable Station station) {
        if (station == null || station.getLatitude() == null || station.getLongitude() == null) {
            return null;
        }
        return new Coordinate(station.getLongitude(), station.getLatitude());
    }
}
