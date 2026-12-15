package com.company.wagonrepair.rail;

import com.company.wagonrepair.WagonRepairApplication;
import com.company.wagonrepair.entity.RunCalculation;
import com.company.wagonrepair.entity.Station;
import com.company.wagonrepair.service.RunCalculationService;
import com.company.wagonrepair.test_support.FakeRailRouterConfiguration;
import com.company.wagonrepair.test_support.FakeRailRouterConfiguration.FakeRailRouter;
import io.jmix.core.FetchPlan;
import io.jmix.core.UnconstrainedDataManager;
import io.jmix.tabbedmode.testassist.TabbedModeTestAssistConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * Расчёт прогона: километры считаются при сохранении, демо-пары засеваются один раз,
 * строки без километров досчитываются, когда граф загрузился.
 */
// тот же набор классов, что у тестов экранов с фейковым роутером: один общий контекст Spring
@SpringBootTest(classes = {WagonRepairApplication.class, TabbedModeTestAssistConfiguration.class,
        FakeRailRouterConfiguration.class})
@ActiveProfiles("test")
public class RunCalculationTest {

    @Autowired
    UnconstrainedDataManager dataManager;

    @Autowired
    RunCalculationService service;

    @Autowired
    FakeRailRouter router;

    @Autowired
    ApplicationEventPublisher events;

    @AfterEach
    void cleanup() {
        router.problem = null;
        dataManager.remove(dataManager.load(RunCalculation.class).all().list());
    }

    @Test
    void savingCalculatesKm() {
        RunCalculation saved = save(station("312301"), station("300107"));

        assertThat(saved.getStraightKm()).isCloseTo(141, within(5.0));
        assertThat(saved.getRailKm()).isCloseTo(saved.getStraightKm() * FakeRailRouter.DETOUR, within(0.2));
        assertThat(saved.getDetourRatio()).isCloseTo(1.5, within(0.01));
        assertThat(saved.getCalculatedAt()).isNotNull();
    }

    @Test
    void stationWithoutCoordinatesKeepsKmEmpty() {
        Station noCoordinates = dataManager.create(Station.class);
        noCoordinates.setCode("999990");
        noCoordinates.setName("Без координат");
        noCoordinates.setRailway(dataManager.load(Station.class).query("e.code = ?1", "300107")
                .fetchPlan(fp -> fp.add("railway", FetchPlan.BASE)).one().getRailway());
        noCoordinates = dataManager.save(noCoordinates);
        try {
            RunCalculation saved = save(noCoordinates, station("300107"));
            assertThat(saved.getRailKm()).isNull();
            assertThat(saved.getStraightKm()).isNull();
            assertThat(saved.getDetourRatio()).isNull();
        } finally {
            dataManager.remove(dataManager.load(RunCalculation.class).all().list());
            dataManager.remove(noCoordinates);
        }
    }

    @Test
    void detourRatioNullWhenStraightZero() {
        RunCalculation same = save(station("300107"), station("300107"));
        assertThat(same.getStraightKm()).isZero();
        assertThat(same.getDetourRatio()).isNull();
    }

    @Test
    void seedsOnlyWhenTableEmpty() {
        service.seedIfEmpty();
        service.seedIfEmpty();

        var all = dataManager.load(RunCalculation.class).all()
                .fetchPlan(fp -> fp.addFetchPlan(FetchPlan.BASE).add("fromStation", FetchPlan.BASE))
                .list();
        assertThat(all).hasSize(6);
        assertThat(all).extracting(c -> c.getFromStation().getCode()).contains("312301", "244208");
        assertThat(all).allMatch(c -> c.getRailKm() != null);
    }

    @Test
    void recalculatesMissingKmAfterGraphLoaded() {
        router.problem = RouteProblem.GRAPH_LOADING;
        RunCalculation saved = save(station("061502"), station("310005"));
        assertThat(saved.getRailKm()).isNull();
        assertThat(saved.getStraightKm()).isNotNull();

        router.problem = null;
        events.publishEvent(new RailGraphLoadedEvent(this));

        RunCalculation reloaded = dataManager.load(RunCalculation.class).id(saved.getId()).one();
        assertThat(reloaded.getRailKm()).isNotNull();
    }

    private RunCalculation save(Station from, Station to) {
        RunCalculation calculation = dataManager.create(RunCalculation.class);
        calculation.setFromStation(from);
        calculation.setToStation(to);
        return dataManager.save(calculation);
    }

    private Station station(String code) {
        return dataManager.load(Station.class).query("e.code = ?1", code).one();
    }
}
