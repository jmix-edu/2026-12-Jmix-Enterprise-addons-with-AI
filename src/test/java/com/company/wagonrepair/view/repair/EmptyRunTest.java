package com.company.wagonrepair.view.repair;

import com.company.wagonrepair.WagonRepairApplication;
import com.company.wagonrepair.entity.Depot;
import com.company.wagonrepair.entity.Repair;
import com.company.wagonrepair.entity.RepairClaim;
import com.company.wagonrepair.entity.Station;
import com.company.wagonrepair.security.DepotEmployeeRole;
import com.company.wagonrepair.security.DirectorateRole;
import com.company.wagonrepair.security.LawyerRole;
import io.jmix.core.FetchPlan;
import io.jmix.core.Metadata;
import io.jmix.core.UnconstrainedDataManager;
import io.jmix.flowui.component.datepicker.TypedDatePicker;
import io.jmix.flowui.model.CollectionContainer;
import io.jmix.flowui.view.ViewControllerUtils;
import io.jmix.mapsflowui.component.GeoMap;
import io.jmix.mapsflowui.component.model.layer.VectorLayer;
import io.jmix.mapsflowui.component.model.source.DataVectorSource;
import io.jmix.securityflowui.role.annotation.MenuPolicy;
import io.jmix.securityflowui.role.annotation.ViewPolicy;
import io.jmix.tabbedmode.ViewBuilders;
import io.jmix.tabbedmode.testassist.TabbedModeTestAssistConfiguration;
import io.jmix.tabbedmode.testassist.UiTest;
import io.jmix.tabbedmode.testassist.UiTestUtils;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.LineString;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.lang.annotation.Annotation;
import java.lang.reflect.Method;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Порожний пробег: линии только по ремонтам, бывшим в работе в выбранный день,
 * от станции отцепки к депо ремонта; красная линия — депо не ближайшее.
 */
@UiTest
@SpringBootTest(classes = {WagonRepairApplication.class, TabbedModeTestAssistConfiguration.class})
@ActiveProfiles("test")
public class EmptyRunTest {

    private static final String DATE_CONDITION =
            "select count(r) from wr_Repair r "
                    + "where r.startDate <= :date and (r.endDate is null or r.endDate >= :date)";

    @Autowired
    UnconstrainedDataManager unconstrainedDataManager;

    @Autowired
    Metadata metadata;

    @Autowired
    ViewBuilders viewBuilders;

    @Test
    void emptyRunLineGoesFromDetachmentStationToDepot() {
        Repair repair = repairWithCoordinates();
        Station station = repair.getRepairClaim().getDetachmentStation();
        Depot depot = repair.getDepot();

        LineString line = repair.getEmptyRunLine();

        assertThat(line).isNotNull();
        assertThat(line.getNumPoints()).isEqualTo(2);
        assertThat(line.getCoordinateN(0).getX()).isEqualTo(station.getLongitude());
        assertThat(line.getCoordinateN(0).getY()).isEqualTo(station.getLatitude());
        assertThat(line.getCoordinateN(1).getX()).isEqualTo(depot.getLongitude());
        assertThat(line.getCoordinateN(1).getY()).isEqualTo(depot.getLatitude());
    }

    @Test
    void emptyRunLineIsNullWithoutCoordinatesOrClaim() {
        Repair repair = repairWithCoordinates();

        repair.getDepot().setLatitude(null);
        assertThat(repair.getEmptyRunLine()).isNull();

        repair.getDepot().setLatitude(56.0);
        repair.getRepairClaim().getDetachmentStation().setLongitude(null);
        assertThat(repair.getEmptyRunLine()).isNull();

        repair.getRepairClaim().getDetachmentStation().setLongitude(37.0);
        repair.setRepairClaim(null);
        assertThat(repair.getEmptyRunLine()).isNull();
    }

    @Test
    void repairsAreLoadedForToday() {
        EmptyRunView view = openView();

        LocalDate today = LocalDate.now();
        List<Repair> repairs = repairsDc(view).getItems();
        assertThat(repairs).isNotEmpty();
        assertThat(repairs).allMatch(repair -> !repair.getStartDate().isAfter(today)
                && (repair.getEndDate() == null || !repair.getEndDate().isBefore(today)));
        assertThat(repairs).hasSize((int) countForDate(today));

        assertThat(datePicker(view).getTypedValue()).isEqualTo(today);
    }

    @Test
    void changingDateReloadsRepairs() {
        EmptyRunView view = openView();

        LocalDate otherDate = LocalDate.now().minusDays(10);
        view.applyDate(otherDate);

        assertThat(repairsDc(view).getItems()).hasSize((int) countForDate(otherDate));
        assertThat(repairsDc(view).getItems()).allMatch(repair ->
                !repair.getStartDate().isAfter(otherDate)
                        && (repair.getEndDate() == null || !repair.getEndDate().isBefore(otherDate)));
    }

    @Test
    void routeSourceContainsOnlyRepairsWithLine() {
        EmptyRunView view = openView();

        List<Repair> withLine = repairsDc(view).getItems().stream()
                .filter(repair -> repair.getEmptyRunLine() != null)
                .toList();
        DataVectorSource<Repair> source = routeSource(view);

        assertThat(source.getItems()).isNotNull();
        assertThat(source.getItems().getItems()).hasSize(withLine.size());
        assertThat(source.getItems().getItems()).allMatch(withLine::contains);
    }

    @Test
    void routeColorMarksDetourAndNearestDepot() {
        EmptyRunView view = openView();

        List<Depot> depots = depotsDc(view).getItems();
        Station station = stationWithCoordinates();

        Depot nearest = depots.stream()
                .filter(depot -> EmptyRunRoute.isNearestDepot(station, depot, depots))
                .findFirst()
                .orElseThrow();
        Depot detour = depots.stream()
                .filter(depot -> !EmptyRunRoute.isNearestDepot(station, depot, depots))
                .findFirst()
                .orElseThrow();

        assertThat(view.routeColor(syntheticRepair(station, nearest)))
                .isEqualTo(EmptyRunView.NEAREST_COLOR);
        assertThat(view.routeColor(syntheticRepair(station, detour)))
                .isEqualTo(EmptyRunView.DETOUR_COLOR);
    }

    @Test
    void styleProviderIsSet() {
        EmptyRunView view = openView();

        assertThat(routeSource(view).getStyleProvider()).isNotNull();
    }

    @Test
    void nearestDepotComparison() {
        Station station = metadata.create(Station.class);
        station.setLatitude(55.0);
        station.setLongitude(37.0);

        Depot nearest = depotAt(55.0, 37.1);
        Depot equalDistance = depotAt(55.0, 36.9);
        Depot farther = depotAt(56.0, 37.0);
        List<Depot> depots = List.of(nearest, equalDistance, farther);

        assertThat(EmptyRunRoute.isNearestDepot(station, nearest, depots)).isTrue();
        assertThat(EmptyRunRoute.isNearestDepot(station, equalDistance, depots)).isTrue();
        assertThat(EmptyRunRoute.isNearestDepot(station, farther, depots)).isFalse();

        Depot withoutCoordinates = metadata.create(Depot.class);
        assertThat(EmptyRunRoute.isNearestDepot(station, withoutCoordinates, depots)).isFalse();
        assertThat(EmptyRunRoute.isNearestDepot(station, nearest, List.of(withoutCoordinates))).isFalse();
    }

    @Test
    void mapViewIsAsOnDepotMap() {
        EmptyRunView view = openView();

        GeoMap map = UiTestUtils.getComponent(view, "map");
        assertThat(map.getCenter()).isNotNull();
        assertThat(map.getCenter().getX()).isEqualTo(37.6);
        assertThat(map.getCenter().getY()).isEqualTo(56.5);
    }

    @Test
    void emptyRunIsAllowedOnlyForDirectorate() {
        assertThat(policyValues(DirectorateRole.class, MenuPolicy.class, MenuPolicy::menuIds))
                .contains("wr_Repair.emptyRun");
        assertThat(policyValues(DirectorateRole.class, ViewPolicy.class, ViewPolicy::viewIds))
                .contains("wr_Repair.emptyRun");

        assertThat(policyValues(DepotEmployeeRole.class, MenuPolicy.class, MenuPolicy::menuIds))
                .doesNotContain("wr_Repair.emptyRun");
        assertThat(policyValues(DepotEmployeeRole.class, ViewPolicy.class, ViewPolicy::viewIds))
                .doesNotContain("wr_Repair.emptyRun");

        assertThat(policyValues(LawyerRole.class, MenuPolicy.class, MenuPolicy::menuIds))
                .doesNotContain("wr_Repair.emptyRun");
        assertThat(policyValues(LawyerRole.class, ViewPolicy.class, ViewPolicy::viewIds))
                .doesNotContain("wr_Repair.emptyRun");
    }

    private EmptyRunView openView() {
        viewBuilders.view(UiTestUtils.getCurrentView(), EmptyRunView.class).open();
        return UiTestUtils.getCurrentView();
    }

    private long countForDate(LocalDate date) {
        return unconstrainedDataManager.loadValue(DATE_CONDITION, Long.class)
                .parameter("date", date)
                .one();
    }

    private Repair repairWithCoordinates() {
        return unconstrainedDataManager.load(Repair.class)
                .query("select r from wr_Repair r "
                        + "where r.repairClaim.detachmentStation.latitude is not null "
                        + "and r.repairClaim.detachmentStation.longitude is not null "
                        + "and r.depot.latitude is not null and r.depot.longitude is not null")
                .fetchPlan(fp -> fp.addFetchPlan(FetchPlan.BASE)
                        .add("depot", FetchPlan.BASE)
                        .add("repairClaim", claim -> claim.addFetchPlan(FetchPlan.BASE)
                                .add("detachmentStation", FetchPlan.BASE)))
                .maxResults(1)
                .list()
                .getFirst();
    }

    private Station stationWithCoordinates() {
        return unconstrainedDataManager.load(Station.class)
                .query("select s from wr_Station s where s.latitude is not null and s.longitude is not null")
                .maxResults(1)
                .list()
                .getFirst();
    }

    private Repair syntheticRepair(Station station, Depot depot) {
        RepairClaim claim = metadata.create(RepairClaim.class);
        claim.setDetachmentStation(station);
        Repair repair = metadata.create(Repair.class);
        repair.setRepairClaim(claim);
        repair.setDepot(depot);
        return repair;
    }

    private Depot depotAt(double latitude, double longitude) {
        Depot depot = metadata.create(Depot.class);
        depot.setLatitude(latitude);
        depot.setLongitude(longitude);
        return depot;
    }

    private CollectionContainer<Repair> repairsDc(EmptyRunView view) {
        return ViewControllerUtils.getViewData(view).getContainer("repairsDc");
    }

    private CollectionContainer<Depot> depotsDc(EmptyRunView view) {
        return ViewControllerUtils.getViewData(view).getContainer("depotsDc");
    }

    private TypedDatePicker<LocalDate> datePicker(EmptyRunView view) {
        return UiTestUtils.getComponent(view, "datePicker");
    }

    @SuppressWarnings("unchecked")
    private DataVectorSource<Repair> routeSource(EmptyRunView view) {
        GeoMap geoMap = UiTestUtils.getComponent(view, "map");
        VectorLayer routeLayer = geoMap.getLayerOrNull("routeLayer");
        assertThat(routeLayer).isNotNull();
        return (DataVectorSource<Repair>) routeLayer.getSource();
    }

    private <A extends Annotation> List<String> policyValues(
            Class<?> roleClass, Class<A> annotationClass, Function<A, String[]> values) {
        return Arrays.stream(roleClass.getDeclaredMethods())
                .map(Method::getAnnotations)
                .flatMap(Arrays::stream)
                .filter(annotationClass::isInstance)
                .map(annotationClass::cast)
                .map(values)
                .filter(Objects::nonNull)
                .flatMap(Arrays::stream)
                .toList();
    }
}
