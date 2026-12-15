package com.company.wagonrepair.depot;

import com.company.wagonrepair.WagonRepairApplication;
import com.company.wagonrepair.entity.Depot;
import com.company.wagonrepair.service.DepotZoneService;
import com.company.wagonrepair.view.depot.DepotMapView;
import io.jmix.core.DataManager;
import io.jmix.core.FetchPlan;
import io.jmix.core.security.SystemAuthenticator;
import io.jmix.flowui.kit.component.button.JmixButton;
import io.jmix.flowui.model.CollectionContainer;
import io.jmix.flowui.view.ViewControllerUtils;
import io.jmix.maps.utils.GeometryUtils;
import io.jmix.tabbedmode.ViewBuilders;
import io.jmix.tabbedmode.testassist.TabbedModeTestAssistConfiguration;
import io.jmix.tabbedmode.testassist.UiTest;
import io.jmix.tabbedmode.testassist.UiTestUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Polygon;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Зона, проведённая вручную: хранится в депо, заменяет расчётную на карте и при поиске
 * зоны под точкой, сбрасывается обратно. Править может дирекция, депо - нет.
 */
@UiTest
@SpringBootTest(classes = {WagonRepairApplication.class, TabbedModeTestAssistConfiguration.class})
@ActiveProfiles("test")
public class DepotManualZoneTest {

    @Autowired
    DataManager dataManager;

    @Autowired
    ViewBuilders viewBuilders;

    @Autowired
    DepotZoneService zoneService;

    @Autowired
    SystemAuthenticator systemAuthenticator;

    @AfterEach
    void resetZones() {
        systemAuthenticator.runWithSystem(() -> dataManager.load(Depot.class).all().list().forEach(d -> {
            if (d.getManualZone() != null) {
                d.setManualZone(null);
                dataManager.save(d);
            }
        }));
    }

    @Test
    void editedZoneIsStoredAndReplacesCalculatedOnMap() {
        viewBuilders.view(UiTestUtils.getCurrentView(), DepotMapView.class).open();
        DepotMapView view = UiTestUtils.getCurrentView();
        Depot depot = depots(view).getItems().getFirst();
        Polygon square = squareAround(depot, 0.5);

        view.selectDepotZone(depot);
        JmixButton edit = UiTestUtils.getComponent(view, "editZoneButton");
        assertThat(edit.isEnabled()).isTrue();
        view.saveEditedZone(square);

        Depot stored = reload(depot);
        assertThat(stored.getManualZone()).isNotNull();
        assertThat(stored.getManualZone().equalsExact(square, 1e-9)).isTrue();
        assertThat(stored.getServiceZone().equalsExact(square, 1e-9)).isTrue();
        assertThat(stored.getCalculatedZone()).isNotNull();

        // карта перечитала депо: зона под точкой ищется уже по проведённой вручную
        Depot onMap = depots(view).getItem(depot.getId());
        assertThat(onMap.getManualZone()).isNotNull();
        Coordinate corner = new Coordinate(depot.getLongitude() + 0.45, depot.getLatitude() + 0.45);
        assertThat(view.depotsAt(corner)).extracting(Depot::getId).contains(depot.getId());

        JmixButton reset = UiTestUtils.getComponent(view, "resetZoneButton");
        assertThat(reset.isEnabled()).isTrue();
    }

    @Test
    void resetReturnsCalculatedZone() {
        Depot depot = dataManager.load(Depot.class).all().maxResults(1).list().getFirst();
        zoneService.saveManualZone(depot.getId(), squareAround(depot, 0.3));

        zoneService.saveManualZone(depot.getId(), null);

        Depot stored = reload(depot);
        assertThat(stored.getManualZone()).isNull();
        assertThat(stored.getServiceZone()).isNotNull();
        assertThat(stored.getServiceZone().equalsExact(stored.getCalculatedZone(), 1e-9)).isTrue();
    }

    @Test
    void selfIntersectingBorderIsRejected() {
        Depot depot = dataManager.load(Depot.class).all().maxResults(1).list().getFirst();
        double x = depot.getLongitude(), y = depot.getLatitude();
        Polygon bowtie = GeometryUtils.getGeometryFactory().createPolygon(new Coordinate[]{
                new Coordinate(x, y), new Coordinate(x + 1, y + 1),
                new Coordinate(x + 1, y), new Coordinate(x, y + 1), new Coordinate(x, y)});

        assertThatThrownBy(() -> zoneService.saveManualZone(depot.getId(), bowtie))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(reload(depot).getManualZone()).isNull();
    }

    @Test
    void directorateEditsZonesDepotDoesNot() {
        assertThat(systemAuthenticator.withUser("director", zoneService::canEditZones)).isTrue();
        assertThat(systemAuthenticator.withUser("depot1", zoneService::canEditZones)).isFalse();
        assertThat(systemAuthenticator.withUser("lawyer", zoneService::canEditZones)).isFalse();
    }

    private Depot reload(Depot depot) {
        return dataManager.load(Depot.class).id(depot.getId())
                .fetchPlan(fp -> fp.addFetchPlan(FetchPlan.BASE).add("servedStations", FetchPlan.BASE))
                .one();
    }

    private static CollectionContainer<Depot> depots(DepotMapView view) {
        return ViewControllerUtils.getViewData(view).getContainer("depotsDc");
    }

    private static Polygon squareAround(Depot depot, double half) {
        double x = depot.getLongitude(), y = depot.getLatitude();
        return GeometryUtils.getGeometryFactory().createPolygon(new Coordinate[]{
                new Coordinate(x - half, y - half), new Coordinate(x + half, y - half),
                new Coordinate(x + half, y + half), new Coordinate(x - half, y + half),
                new Coordinate(x - half, y - half)});
    }
}
