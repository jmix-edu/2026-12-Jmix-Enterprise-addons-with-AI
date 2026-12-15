package com.company.wagonrepair.view.repair;

import com.company.wagonrepair.WagonRepairApplication;
import com.company.wagonrepair.entity.Depot;
import com.company.wagonrepair.entity.Repair;
import com.company.wagonrepair.entity.RepairClaim;
import com.company.wagonrepair.entity.Station;
import com.company.wagonrepair.rail.RouteProblem;
import com.company.wagonrepair.test_support.FakeRailRouterConfiguration;
import com.company.wagonrepair.test_support.FakeRailRouterConfiguration.FakeRailRouter;
import io.jmix.core.Metadata;
import io.jmix.flowui.model.CollectionContainer;
import io.jmix.flowui.view.ViewControllerUtils;
import io.jmix.tabbedmode.ViewBuilders;
import io.jmix.tabbedmode.testassist.TabbedModeTestAssistConfiguration;
import io.jmix.tabbedmode.testassist.UiTest;
import io.jmix.tabbedmode.testassist.UiTestUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.Coordinate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.Comparator;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Порожний пробег по рельсам: линия идёт по пути, ближайшее депо считается по километрам
 * пути; пока пути нет - прямая и цвет по прямой, как раньше.
 */
@UiTest
@SpringBootTest(classes = {WagonRepairApplication.class, TabbedModeTestAssistConfiguration.class,
        FakeRailRouterConfiguration.class})
@ActiveProfiles("test")
public class EmptyRunRailTest {

    @Autowired
    ViewBuilders viewBuilders;
    @Autowired
    FakeRailRouter router;
    @Autowired
    Metadata metadata;

    @AfterEach
    void reset() {
        router.problem = null;
        router.farTarget = null;
    }

    @Test
    void lineFollowsRailWhenRouteFound() {
        EmptyRunView view = openView();

        List<Repair> repairs = repairsDc(view).getItems();
        assertThat(repairs).isNotEmpty();
        assertThat(repairs).filteredOn(r -> r.getEmptyRunLine() != null)
                .isNotEmpty()
                .allMatch(r -> r.getEmptyRunLine().getNumPoints() == 3);
        assertThat(view.isRailLine(repairs.getFirst())).isTrue();
    }

    @Test
    void routeFallsBackToStraightWhenGraphNotReady() {
        router.problem = RouteProblem.GRAPH_LOADING;
        EmptyRunView view = openView();

        List<Repair> repairs = repairsDc(view).getItems();
        assertThat(repairs).filteredOn(r -> r.getEmptyRunLine() != null)
                .isNotEmpty()
                .allMatch(r -> r.getEmptyRunLine().getNumPoints() == 2);
        assertThat(view.isRailLine(repairs.getFirst())).isFalse();
    }

    @Test
    void railLinesAppearOnceGraphLoaded() {
        router.problem = RouteProblem.GRAPH_LOADING;
        EmptyRunView view = openView();
        assertThat(view.getShownRouteProblem()).isEqualTo(RouteProblem.GRAPH_LOADING);

        router.problem = null;
        view.applyDate(java.time.LocalDate.now());

        assertThat(repairsDc(view).getItems()).filteredOn(r -> r.getEmptyRunLine() != null)
                .isNotEmpty()
                .allMatch(r -> r.getEmptyRunLine().getNumPoints() == 3);
        assertThat(view.getShownRouteProblem()).isNull();
    }

    @Test
    void colorUsesRailDistance() {
        EmptyRunView view = openView();
        List<Depot> depots = depotsDc(view).getItems();
        Station station = repairsDc(view).getItems().stream()
                .map(r -> r.getRepairClaim().getDetachmentStation())
                .filter(st -> st != null && st.getLatitude() != null)
                .findFirst().orElseThrow();
        Depot nearestByStraight = depots.stream()
                .min(Comparator.comparingDouble(d -> Math.hypot(d.getLatitude() - station.getLatitude(),
                        d.getLongitude() - station.getLongitude())))
                .orElseThrow();
        Repair repair = repair(station, nearestByStraight);

        assertThat(view.routeColor(repair)).isEqualTo(EmptyRunView.NEAREST_COLOR);

        router.farTarget = new Coordinate(nearestByStraight.getLongitude(), nearestByStraight.getLatitude());
        view.clearRouteCache();
        assertThat(view.routeColor(repair)).isEqualTo(EmptyRunView.DETOUR_COLOR);
    }

    private Repair repair(Station station, Depot depot) {
        RepairClaim claim = metadata.create(RepairClaim.class);
        claim.setDetachmentStation(station);
        Repair repair = metadata.create(Repair.class);
        repair.setRepairClaim(claim);
        repair.setDepot(depot);
        return repair;
    }

    private EmptyRunView openView() {
        viewBuilders.view(UiTestUtils.getCurrentView(), EmptyRunView.class).open();
        return UiTestUtils.getCurrentView();
    }

    private CollectionContainer<Repair> repairsDc(EmptyRunView view) {
        return ViewControllerUtils.getViewData(view).getContainer("repairsDc");
    }

    private CollectionContainer<Depot> depotsDc(EmptyRunView view) {
        return ViewControllerUtils.getViewData(view).getContainer("depotsDc");
    }
}
