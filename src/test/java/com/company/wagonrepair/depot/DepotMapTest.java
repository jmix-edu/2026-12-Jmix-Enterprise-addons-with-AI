package com.company.wagonrepair.depot;

import com.company.wagonrepair.WagonRepairApplication;
import com.company.wagonrepair.entity.ClaimMarker;
import com.company.wagonrepair.entity.Depot;
import org.locationtech.jts.geom.Coordinate;
import com.company.wagonrepair.service.DepotMapService;
import com.company.wagonrepair.view.depot.DepotMapView;
import com.company.wagonrepair.view.depot.DepotMarkerScale;
import io.jmix.core.DataManager;
import io.jmix.core.UnconstrainedDataManager;
import io.jmix.core.security.SystemAuthenticator;
import io.jmix.flowui.model.CollectionContainer;
import io.jmix.flowui.view.ViewControllerUtils;
import io.jmix.mapsflowui.component.GeoMap;
import io.jmix.mapsflowui.component.model.layer.VectorLayer;
import io.jmix.mapsflowui.component.model.source.DataVectorSource;
import io.jmix.mapsflowui.kit.component.model.style.Style;
import io.jmix.tabbedmode.ViewBuilders;
import io.jmix.tabbedmode.testassist.TabbedModeTestAssistConfiguration;
import io.jmix.tabbedmode.testassist.UiTest;
import io.jmix.tabbedmode.testassist.UiTestUtils;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Карта депо: экран открывается с маркерами по координатам, число ремонтов
 * считается группированным запросом, шкала раскрашивает маркеры по порогам.
 */
@UiTest
@SpringBootTest(classes = {WagonRepairApplication.class, TabbedModeTestAssistConfiguration.class})
@ActiveProfiles("test")
public class DepotMapTest {

    @Autowired
    DataManager dataManager;

    @Autowired
    UnconstrainedDataManager unconstrainedDataManager;

    @Autowired
    SystemAuthenticator systemAuthenticator;

    @Autowired
    DepotMapService depotMapService;

    @Autowired
    ViewBuilders viewBuilders;

    @Test
    void mapOpensWithMarkers() {
        DepotMapView view = openMap();

        CollectionContainer<Depot> depotsDc = depotsDc(view);
        assertThat(depotsDc.getItems()).isNotEmpty();

        DataVectorSource<Depot> depotSource = depotSource(view);
        assertThat(depotSource.getItems()).isNotNull();
        assertThat(depotSource.getItems().getItems()).hasSameSizeAs(depotsDc.getItems());

        assertThat(depotSource.getStyleProvider()).isNotNull();
        Style style = depotSource.getStyleProvider().apply(depotsDc.getItems().getFirst());
        assertThat(style).isNotNull();
    }

    @Test
    void claimMarkersAreRedirectableClaims() {
        DepotMapView view = openMap();

        @SuppressWarnings("unchecked")
        CollectionContainer<ClaimMarker> markersDc = (CollectionContainer<ClaimMarker>)
                ViewControllerUtils.getViewData(view).getContainer("claimMarkersDc");
        long expected = dataManager.loadValue("select count(e) from wr_RepairClaim e"
                        + " where e.status in ('NEW', 'ACCEPTED')"
                        + " and e.detachmentStation.latitude is not null", Long.class)
                .one();
        assertThat(markersDc.getItems()).hasSize((int) expected);
        assertThat(markersDc.getItems()).allSatisfy(m -> {
            assertThat(m.getLocation()).isNotNull();
            assertThat(m.getDepotId()).isNotNull();
        });
    }

    @Test
    void dropPointFindsDepotZone() {
        DepotMapView view = openMap();

        // точка депо лежит в его собственной зоне
        for (Depot depot : depotsDc(view).getItems()) {
            assertThat(view.depotsAt(new Coordinate(depot.getLongitude(), depot.getLatitude())))
                    .contains(depot);
        }
        // середина Белого моря - вне всех зон
        assertThat(view.depotsAt(new Coordinate(37.0, 65.5))).isEmpty();
    }

    @Test
    void repairsAreCountedPerDepot() {
        List<Depot> depots = unconstrainedDataManager.load(Depot.class).all().maxResults(2).list();
        assertThat(depots).hasSize(2);

        Map<UUID, Integer> counts = systemAuthenticator.withUser("admin",
                depotMapService::countRepairsByDepot);

        for (Depot depot : depots) {
            long expected = unconstrainedDataManager.loadValue(
                            "select count(r) from wr_Repair r where r.depot.id = :id", Long.class)
                    .parameter("id", depot.getId())
                    .one();
            assertThat(counts.getOrDefault(depot.getId(), 0)).isEqualTo((int) expected);
        }
    }

    @Test
    void locationUsesLongitudeAsXAndLatitudeAsY() {
        Depot depot = dataManager.load(Depot.class).all().maxResults(1).list().getFirst();
        assertThat(depot.getLocation()).isNotNull();
        assertThat(depot.getLocation().getX()).isEqualTo(depot.getLongitude());
        assertThat(depot.getLocation().getY()).isEqualTo(depot.getLatitude());

        depot.setLongitude(null);
        assertThat(depot.getLocation()).isNull();
    }

    @Test
    void scaleColoursByThresholds() {
        assertThat(DepotMarkerScale.of(24).getColor()).isEqualTo(DepotMarkerScale.GREEN);
        assertThat(DepotMarkerScale.of(25).getColor()).isEqualTo(DepotMarkerScale.ORANGE);
        assertThat(DepotMarkerScale.of(31).getColor()).isEqualTo(DepotMarkerScale.ORANGE);
        assertThat(DepotMarkerScale.of(32).getColor()).isEqualTo(DepotMarkerScale.RED);
    }

    private DepotMapView openMap() {
        viewBuilders.view(UiTestUtils.getCurrentView(), DepotMapView.class).open();
        return UiTestUtils.getCurrentView();
    }

    @SuppressWarnings("unchecked")
    private CollectionContainer<Depot> depotsDc(DepotMapView view) {
        return (CollectionContainer<Depot>) ViewControllerUtils.getViewData(view).getContainer("depotsDc");
    }

    @SuppressWarnings("unchecked")
    private DataVectorSource<Depot> depotSource(DepotMapView view) {
        GeoMap geoMap = UiTestUtils.getComponent(view, "map");
        VectorLayer depotLayer = geoMap.getLayerOrNull("depotLayer");
        assertThat(depotLayer).isNotNull();
        return (DataVectorSource<Depot>) depotLayer.getSource();
    }
}
