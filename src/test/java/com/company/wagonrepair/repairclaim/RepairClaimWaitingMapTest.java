package com.company.wagonrepair.repairclaim;

import com.company.wagonrepair.WagonRepairApplication;
import com.company.wagonrepair.entity.RepairClaim;
import com.company.wagonrepair.entity.RepairClaimStatus;
import com.company.wagonrepair.entity.Station;
import com.company.wagonrepair.security.DepotEmployeeRole;
import com.company.wagonrepair.security.DirectorateRole;
import com.company.wagonrepair.security.LawyerRole;
import com.company.wagonrepair.view.repairclaim.RepairClaimWaitingMapView;
import io.jmix.core.UnconstrainedDataManager;
import io.jmix.flowui.component.grid.DataGrid;
import io.jmix.flowui.model.CollectionContainer;
import io.jmix.flowui.view.ViewControllerUtils;
import io.jmix.mapsflowui.component.GeoMap;
import io.jmix.mapsflowui.component.model.layer.HeatmapLayer;
import io.jmix.mapsflowui.component.model.layer.VectorLayer;
import io.jmix.mapsflowui.component.model.source.DataVectorSource;
import io.jmix.securityflowui.role.annotation.MenuPolicy;
import io.jmix.securityflowui.role.annotation.ViewPolicy;
import io.jmix.tabbedmode.ViewBuilders;
import io.jmix.tabbedmode.testassist.TabbedModeTestAssistConfiguration;
import io.jmix.tabbedmode.testassist.UiTest;
import io.jmix.tabbedmode.testassist.UiTestUtils;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Экран ожидающих ремонта: таблица и карта на одном контейнере, только заявки
 * в статусах «Новая»/«Принята», маркеры по координатам станции отцепки.
 */
@UiTest
@SpringBootTest(classes = {WagonRepairApplication.class, TabbedModeTestAssistConfiguration.class})
@ActiveProfiles("test")
public class RepairClaimWaitingMapTest {

    private static final List<RepairClaimStatus> WAITING =
            List.of(RepairClaimStatus.NEW, RepairClaimStatus.ACCEPTED);

    @Autowired
    UnconstrainedDataManager unconstrainedDataManager;

    @Autowired
    ViewBuilders viewBuilders;

    @Test
    void waitingClaimsAreLoaded() {
        RepairClaimWaitingMapView view = openMap();

        CollectionContainer<RepairClaim> claimsDc = claimsDc(view);
        assertThat(claimsDc.getItems()).isNotEmpty();
        assertThat(claimsDc.getItems())
                .allMatch(claim -> WAITING.contains(claim.getStatus()));

        long expected = unconstrainedDataManager.loadValue(
                        "select count(c) from wr_RepairClaim c where c.status in ('NEW', 'ACCEPTED')",
                        Long.class)
                .one();
        assertThat(claimsDc.getItems()).hasSize((int) expected);
    }

    @Test
    void markersMatchClaimsWithStationCoordinates() {
        RepairClaimWaitingMapView view = openMap();

        List<RepairClaim> claims = claimsDc(view).getItems();
        DataVectorSource<RepairClaim> source = claimSource(view);
        assertThat(source.getItems()).isNotNull();

        List<RepairClaim> withCoordinates = claims.stream()
                .filter(claim -> claim.getDetachmentStation() != null)
                .filter(claim -> claim.getDetachmentStation().getLatitude() != null)
                .filter(claim -> claim.getDetachmentStation().getLongitude() != null)
                .toList();

        assertThat(source.getItems().getItems()).hasSize(withCoordinates.size());
        assertThat(source.getItems().getItems()).allMatch(withCoordinates::contains);
    }

    @Test
    void stationLocationUsesLongitudeAsXAndLatitudeAsY() {
        Station station = unconstrainedDataManager.load(Station.class)
                .query("select s from wr_Station s where s.latitude is not null and s.longitude is not null")
                .maxResults(1)
                .list()
                .getFirst();

        assertThat(station.getLocation()).isNotNull();
        assertThat(station.getLocation().getX()).isEqualTo(station.getLongitude());
        assertThat(station.getLocation().getY()).isEqualTo(station.getLatitude());

        station.setLongitude(null);
        assertThat(station.getLocation()).isNull();
    }

    @Test
    void selectClaimInTableSelectsRow() {
        RepairClaimWaitingMapView view = openMap();

        RepairClaim claim = claimsDc(view).getItems().getFirst();
        view.selectClaimInTable(claim);

        assertThat(claimsDataGrid(view).getSingleSelectedItem())
                .extracting(RepairClaim::getId)
                .isEqualTo(claim.getId());
    }

    @Test
    void rowSelectionCentresMapOnStation() {
        RepairClaimWaitingMapView view = openMap();

        RepairClaim claim = claimsDc(view).getItems().stream()
                .filter(c -> c.getDetachmentStation() != null)
                .filter(c -> c.getDetachmentStation().getLatitude() != null)
                .filter(c -> c.getDetachmentStation().getLongitude() != null)
                .findFirst()
                .orElseThrow();

        claimsDataGrid(view).select(claim);

        Station station = claim.getDetachmentStation();
        GeoMap map = UiTestUtils.getComponent(view, "map");
        assertThat(map.getCenter()).isNotNull();
        assertThat(map.getCenter().getX()).isEqualTo(station.getLongitude());
        assertThat(map.getCenter().getY()).isEqualTo(station.getLatitude());
    }

    @Test
    void mapModesSwitchLayersAndKeepPointsByDefault() {
        RepairClaimWaitingMapView view = openMap();
        GeoMap map = UiTestUtils.getComponent(view, "map");

        // стартовый режим - точки со щелчком по маркеру, как в базовом экране
        assertThat(visibleLayers(map)).containsExactly("claimLayer");

        view.showMapMode(RepairClaimWaitingMapView.MapMode.CLUSTERS);
        assertThat(visibleLayers(map)).containsExactly("claimClusterLayer");

        view.showMapMode(RepairClaimWaitingMapView.MapMode.HEATMAP);
        assertThat(visibleLayers(map)).containsExactly("claimHeatmapLayer");
        view.setHeatmapRadius(35);
        HeatmapLayer heatmap = map.getLayerOrNull("claimHeatmapLayer");
        assertThat(heatmap.getRadius()).isEqualTo(35d);
    }

    private List<String> visibleLayers(GeoMap map) {
        return java.util.stream.Stream.of("claimLayer", "claimClusterLayer", "claimHeatmapLayer")
                .filter(id -> Boolean.TRUE.equals(map.getLayer(id).getVisible()))
                .toList();
    }

    @Test
    void waitingMapIsAllowedForClaimRoles() {
        assertThat(policyValues(DepotEmployeeRole.class, MenuPolicy.class, MenuPolicy::menuIds))
                .contains("wr_RepairClaim.waitingMap");
        assertThat(policyValues(DepotEmployeeRole.class, ViewPolicy.class, ViewPolicy::viewIds))
                .contains("wr_RepairClaim.waitingMap");
        assertThat(policyValues(DirectorateRole.class, MenuPolicy.class, MenuPolicy::menuIds))
                .contains("wr_RepairClaim.waitingMap");
        assertThat(policyValues(DirectorateRole.class, ViewPolicy.class, ViewPolicy::viewIds))
                .contains("wr_RepairClaim.waitingMap");
        assertThat(policyValues(LawyerRole.class, MenuPolicy.class, MenuPolicy::menuIds))
                .contains("wr_RepairClaim.waitingMap");
        assertThat(policyValues(LawyerRole.class, ViewPolicy.class, ViewPolicy::viewIds))
                .contains("wr_RepairClaim.waitingMap");
    }

    private <A extends java.lang.annotation.Annotation> List<String> policyValues(
            Class<?> roleClass, Class<A> annotationClass, java.util.function.Function<A, String[]> values) {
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

    private RepairClaimWaitingMapView openMap() {
        viewBuilders.view(UiTestUtils.getCurrentView(), RepairClaimWaitingMapView.class).open();
        return UiTestUtils.getCurrentView();
    }

    private CollectionContainer<RepairClaim> claimsDc(RepairClaimWaitingMapView view) {
        return ViewControllerUtils.getViewData(view).getContainer("claimsDc");
    }

    private DataGrid<RepairClaim> claimsDataGrid(RepairClaimWaitingMapView view) {
        return UiTestUtils.getComponent(view, "claimsDataGrid");
    }

    @SuppressWarnings("unchecked")
    private DataVectorSource<RepairClaim> claimSource(RepairClaimWaitingMapView view) {
        GeoMap geoMap = UiTestUtils.getComponent(view, "map");
        VectorLayer claimLayer = geoMap.getLayerOrNull("claimLayer");
        assertThat(claimLayer).isNotNull();
        return (DataVectorSource<RepairClaim>) claimLayer.getSource();
    }
}
