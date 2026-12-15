package com.company.wagonrepair.view.runcalculation;

import com.company.wagonrepair.WagonRepairApplication;
import com.company.wagonrepair.entity.RunCalculation;
import com.company.wagonrepair.entity.Station;
import com.company.wagonrepair.rail.RouteProblem;
import com.company.wagonrepair.security.DirectorateRole;
import com.company.wagonrepair.test_support.FakeRailRouterConfiguration;
import com.company.wagonrepair.test_support.FakeRailRouterConfiguration.FakeRailRouter;
import io.jmix.core.FetchPlan;
import io.jmix.core.UnconstrainedDataManager;
import io.jmix.mapsflowui.component.GeoMap;
import io.jmix.mapsflowui.component.model.feature.LineStringFeature;
import io.jmix.mapsflowui.component.model.feature.PointFeature;
import io.jmix.mapsflowui.component.model.layer.VectorLayer;
import io.jmix.mapsflowui.component.model.source.VectorSource;
import io.jmix.mapsflowui.kit.component.model.feature.Feature;
import io.jmix.securityflowui.role.annotation.MenuPolicy;
import io.jmix.securityflowui.role.annotation.ViewPolicy;
import io.jmix.tabbedmode.ViewBuilders;
import io.jmix.tabbedmode.testassist.TabbedModeTestAssistConfiguration;
import io.jmix.tabbedmode.testassist.UiTest;
import io.jmix.tabbedmode.testassist.UiTestUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Экран «Расчёт прогона»: выбор пары рисует путь по рельсам и прямую, без пути - только
 * прямую; экран доступен дирекции.
 */
@UiTest
@SpringBootTest(classes = {WagonRepairApplication.class, TabbedModeTestAssistConfiguration.class,
        FakeRailRouterConfiguration.class})
@ActiveProfiles("test")
public class RunCalculationViewTest {

    @Autowired
    UnconstrainedDataManager dataManager;
    @Autowired
    ViewBuilders viewBuilders;
    @Autowired
    FakeRailRouter router;

    @AfterEach
    void cleanup() {
        router.problem = null;
        dataManager.remove(dataManager.load(RunCalculation.class).all().list());
    }

    @Test
    void selectingRowDrawsRailAndStraight() {
        RunCalculationListView view = openWithPair();

        view.showRoute(firstRow(view));

        Collection<Feature> features = routeSource(view).getFeatures();
        List<LineStringFeature> lines = features.stream()
                .filter(LineStringFeature.class::isInstance).map(LineStringFeature.class::cast).toList();
        assertThat(lines).hasSize(2);
        assertThat(lines).anyMatch(l -> l.getLineString().getNumPoints() == 3);
        assertThat(lines).anyMatch(l -> l.getLineString().getNumPoints() == 2
                && l.getStyles().getFirst().getStroke().getLineDash().equals(RunCalculationListView.STRAIGHT_DASH));
        assertThat(features).filteredOn(PointFeature.class::isInstance).hasSize(2);
    }

    @Test
    void routeFallsBackToStraightWhenGraphNotReady() {
        RunCalculationListView view = openWithPair();
        router.problem = RouteProblem.GRAPH_LOADING;

        view.showRoute(firstRow(view));

        Collection<Feature> features = routeSource(view).getFeatures();
        assertThat(features).filteredOn(LineStringFeature.class::isInstance).hasSize(1);
        assertThat(features).filteredOn(PointFeature.class::isInstance).hasSize(2);
    }

    @Test
    void emptySelectionClearsMap() {
        RunCalculationListView view = openWithPair();
        view.showRoute(firstRow(view));

        view.showRoute(null);

        assertThat(routeSource(view).getFeatures()).isEmpty();
    }

    @Test
    void runCalculationsAllowedForDirectorate() {
        assertThat(values(MenuPolicy.class, "menuIds")).contains("wr_RunCalculation.list");
        assertThat(values(ViewPolicy.class, "viewIds"))
                .contains("wr_RunCalculation.list", "wr_RunCalculation.detail");
    }

    private RunCalculationListView openWithPair() {
        RunCalculation calculation = dataManager.create(RunCalculation.class);
        calculation.setFromStation(station("312301"));
        calculation.setToStation(station("300107"));
        dataManager.save(calculation);
        viewBuilders.view(UiTestUtils.getCurrentView(), RunCalculationListView.class).open();
        return UiTestUtils.getCurrentView();
    }

    private RunCalculation firstRow(RunCalculationListView view) {
        io.jmix.flowui.model.CollectionContainer<RunCalculation> dc = io.jmix.flowui.view.ViewControllerUtils.getViewData(view).getContainer("runCalculationsDc");
        return dc.getItems().getFirst();
    }

    private VectorSource routeSource(RunCalculationListView view) {
        GeoMap map = UiTestUtils.getComponent(view, "map");
        return map.<VectorLayer>getLayer("routeLayer").getSource();
    }

    private Station station(String code) {
        return dataManager.load(Station.class).query("e.code = ?1", code).fetchPlan(FetchPlan.BASE).one();
    }

    private List<String> values(Class<? extends java.lang.annotation.Annotation> type, String attribute) {
        return Arrays.stream(DirectorateRole.class.getDeclaredMethods())
                .flatMap(m -> Arrays.stream(m.getAnnotationsByType(type)))
                .flatMap(a -> {
                    try {
                        return Arrays.stream((String[]) type.getMethod(attribute).invoke(a));
                    } catch (ReflectiveOperationException e) {
                        throw new IllegalStateException(e);
                    }
                })
                .toList();
    }
}
