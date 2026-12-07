package com.company.wagonrepair.depot;

import com.company.wagonrepair.WagonRepairApplication;
import com.company.wagonrepair.entity.Depot;
import com.company.wagonrepair.entity.Station;
import com.company.wagonrepair.view.depot.DepotMapView;
import io.jmix.core.DataManager;
import io.jmix.flowui.model.CollectionContainer;
import io.jmix.flowui.view.ViewControllerUtils;
import io.jmix.mapsflowui.component.GeoMap;
import io.jmix.mapsflowui.component.model.layer.VectorLayer;
import io.jmix.mapsflowui.component.model.source.DataVectorSource;
import io.jmix.mapsflowui.kit.component.model.layer.Layer;
import io.jmix.tabbedmode.ViewBuilders;
import io.jmix.tabbedmode.testassist.TabbedModeTestAssistConfiguration;
import io.jmix.tabbedmode.testassist.UiTest;
import io.jmix.tabbedmode.testassist.UiTestUtils;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.Polygon;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Зона обслуживания депо на карте: выпуклый многоугольник вокруг депо и его
 * обслуживаемых станций, слой зоны рисуется под маркерами.
 */
@UiTest
@SpringBootTest(classes = {WagonRepairApplication.class, TabbedModeTestAssistConfiguration.class})
@ActiveProfiles("test")
public class DepotServiceZoneTest {

    @Autowired
    DataManager dataManager;

    @Autowired
    ViewBuilders viewBuilders;

    @Test
    void serviceZoneCoversDepotAndServedStations() {
        Depot depot = depotWithCoordinates();

        Polygon zone = depot.getServiceZone();

        assertThat(zone).isNotNull();
        assertThat(zone.isEmpty()).isFalse();
        assertThat(zone.covers(point(depot))).isTrue();
        for (Station station : depot.getServedStations()) {
            if (station.getLatitude() != null && station.getLongitude() != null) {
                assertThat(zone.covers(point(station))).isTrue();
            }
        }
    }

    @Test
    void depotWithoutCoordinatesHasNoZone() {
        Depot depot = depotWithCoordinates();
        depot.setLatitude(null);

        assertThat(depot.getServiceZone()).isNull();
    }

    @Test
    void depotWithoutServedStationsStillHasZoneAroundItself() {
        Depot depot = depotWithCoordinates();
        depot.setServedStations(List.of());

        Polygon zone = depot.getServiceZone();

        assertThat(zone).isNotNull();
        assertThat(zone.isEmpty()).isFalse();
        assertThat(zone.covers(point(depot))).isTrue();
    }

    @Test
    void serviceZoneChangesWhenServedStationsChange() {
        Depot depot = depotWithCoordinates();
        Polygon before = depot.getServiceZone();

        Station distant = stationOutside(depot, before);
        List<Station> served = new ArrayList<>(depot.getServedStations());
        served.add(distant);
        depot.setServedStations(served);

        Polygon after = depot.getServiceZone();

        assertThat(after).isNotNull();
        assertThat(after.getArea()).isGreaterThan(before.getArea());
        assertThat(after.covers(point(distant))).isTrue();
    }

    @Test
    void mapHasServiceZoneLayerUnderMarkers() {
        viewBuilders.view(UiTestUtils.getCurrentView(), DepotMapView.class).open();
        DepotMapView view = UiTestUtils.getCurrentView();

        CollectionContainer<Depot> depotsDc =
                ViewControllerUtils.getViewData(view).getContainer("depotsDc");
        assertThat(depotsDc.getItems()).isNotEmpty();

        DataVectorSource<Depot> zoneSource = serviceZoneSource(view);
        assertThat(zoneSource.getItems()).isNotNull();
        assertThat(zoneSource.getItems().getItems()).hasSameSizeAs(depotsDc.getItems());
        assertThat(zoneSource.getStyleProvider()).isNotNull();
        assertThat(zoneSource.getStyleProvider().apply(depotsDc.getItems().getFirst())).isNotNull();

        GeoMap geoMap = UiTestUtils.getComponent(view, "map");
        List<Layer<?>> layers = new ArrayList<>(geoMap.getLayers());
        Layer<?> zoneLayer = geoMap.getLayerOrNull("serviceZoneLayer");
        Layer<?> depotLayer = geoMap.getLayerOrNull("depotLayer");
        assertThat(zoneLayer).isNotNull();
        assertThat(depotLayer).isNotNull();
        assertThat(layers.indexOf(zoneLayer)).isLessThan(layers.indexOf(depotLayer));
    }

    private Depot depotWithCoordinates() {
        return dataManager.load(Depot.class).all().maxResults(1).list().getFirst();
    }

    /**
     * Станция за пределами текущей зоны: добавление такой станции обязано
     * увеличить площадь полигона.
     */
    private Station stationOutside(Depot depot, Polygon zone) {
        return dataManager.load(Station.class).all().list().stream()
                .filter(s -> s.getLatitude() != null && s.getLongitude() != null)
                .filter(s -> !zone.covers(point(s)))
                .max(Comparator.comparingDouble(s -> distance(s, depot)))
                .orElseThrow();
    }

    private static double distance(Station station, Depot depot) {
        return Math.abs(station.getLatitude() - depot.getLatitude())
                + Math.abs(station.getLongitude() - depot.getLongitude());
    }

    private static Point point(Depot depot) {
        return io.jmix.maps.utils.GeometryUtils.createPoint(depot.getLongitude(), depot.getLatitude());
    }

    private static Point point(Station station) {
        return io.jmix.maps.utils.GeometryUtils.createPoint(station.getLongitude(), station.getLatitude());
    }

    @SuppressWarnings("unchecked")
    private DataVectorSource<Depot> serviceZoneSource(DepotMapView view) {
        GeoMap geoMap = UiTestUtils.getComponent(view, "map");
        VectorLayer zoneLayer = geoMap.getLayerOrNull("serviceZoneLayer");
        assertThat(zoneLayer).isNotNull();
        return (DataVectorSource<Depot>) zoneLayer.getSource();
    }
}
