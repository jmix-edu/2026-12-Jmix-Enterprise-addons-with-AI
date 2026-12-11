package com.company.wagonrepair.station;

import com.company.wagonrepair.WagonRepairApplication;
import com.company.wagonrepair.demo.StationDirectoryImporter;
import com.company.wagonrepair.entity.Railway;
import com.company.wagonrepair.entity.Station;
import com.company.wagonrepair.view.station.StationMapView;
import io.jmix.core.UnconstrainedDataManager;
import io.jmix.flowui.model.CollectionContainer;
import io.jmix.flowui.view.ViewControllerUtils;
import io.jmix.mapsflowui.component.GeoMap;
import io.jmix.mapsflowui.component.event.MapMoveEndEvent;
import io.jmix.mapsflowui.component.model.layer.HeatmapLayer;
import io.jmix.mapsflowui.component.model.layer.VectorLayer;
import io.jmix.mapsflowui.component.model.source.ClusterSource;
import io.jmix.mapsflowui.component.model.source.DataVectorSource;
import io.jmix.mapsflowui.kit.component.model.Extent;
import io.jmix.tabbedmode.ViewBuilders;
import io.jmix.tabbedmode.testassist.TabbedModeTestAssistConfiguration;
import io.jmix.tabbedmode.testassist.UiTest;
import io.jmix.tabbedmode.testassist.UiTestUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.Coordinate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.context.ActiveProfiles;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Один справочник станций: импорт CSV в wr_Station, сам файл справочника,
 * совпадение учебных станций со справочником и экран «Станции на карте».
 */
@UiTest
@SpringBootTest(classes = {WagonRepairApplication.class, TabbedModeTestAssistConfiguration.class})
@ActiveProfiles("test")
public class StationDirectoryTest {

    // Лихоборы уже есть в учебных данных: импорт должен её пропустить
    private static final String SAMPLE = """
            code;name;railroad;operations;latitude;longitude
            198813;Лихоборы;Московская;Х;55.842712;37.5304764
            900001;Тестовая-1;Московская;О;55.75;37.62
            900002;Тестовая-2;Свердловская;§ 3;56.84;60.61
            900003;Тестовая без координат;Северная;;;
            """;

    @Autowired
    StationDirectoryImporter importer;
    @Autowired
    UnconstrainedDataManager dataManager;
    @Autowired
    ViewBuilders viewBuilders;

    @Test
    void importAddsNewStationsAndRailwaysAndSkipsKnownCodes() throws Exception {
        long before = stationCount();

        int added = importer.importFrom(new StringReader(SAMPLE));

        assertThat(added).isEqualTo(3);
        assertThat(stationCount()).isEqualTo(before + 3);

        Station first = station("900001");
        assertThat(first.getRailway().getCode()).isEqualTo("МСК");
        assertThat(first.getOperations()).isEqualTo("О");
        assertThat(first.getLocation().getX()).isEqualTo(37.62);
        assertThat(first.getLocation().getY()).isEqualTo(55.75);

        // этой дороги не было в учебных данных - импорт её создал
        assertThat(station("900002").getRailway().getCode()).isEqualTo("СВЕРД");

        Station noCoords = station("900003");
        assertThat(noCoords.getLocation()).isNull();
        assertThat(noCoords.getOperations()).isNull();

        // повторный импорт ничего не добавляет
        assertThat(importer.importFrom(new StringReader(SAMPLE))).isZero();
    }

    @Test
    void bundledFileIsWellFormedAndKnowsEveryRailway() throws Exception {
        List<String[]> rows = bundledRows();
        assertThat(rows).hasSizeGreaterThan(10_000);
        assertThat(rows).allSatisfy(f -> {
            assertThat(f).hasSize(6);
            assertThat(f[0]).matches("\\d{6}");
            assertThat(StationDirectoryImporter.RAILWAY_CODES).containsKey(f[2]);
        });
        long withCoords = rows.stream().filter(f -> !f[4].isEmpty()).count();
        assertThat(withCoords).isGreaterThan(rows.size() * 7L / 10);
    }

    @Test
    void demoStationsMatchTheDirectory() throws Exception {
        Map<String, String[]> byCode = bundledRows().stream()
                .collect(Collectors.toMap(f -> f[0], Function.identity()));
        List<Station> demo = dataManager.load(Station.class)
                .query("select e from wr_Station e where e.code not like '9000%'")
                .fetchPlan(fp -> fp.addFetchPlan(io.jmix.core.FetchPlan.BASE).add("railway"))
                .list();
        assertThat(demo).hasSize(27);
        assertThat(demo).allSatisfy(station -> {
            String[] row = byCode.get(station.getCode());
            assertThat(row).as("код %s есть в справочнике", station.getCode()).isNotNull();
            assertThat(station.getName()).isEqualTo(row[1]);
            assertThat(station.getRailway().getName()).isEqualTo(row[2]);
            assertThat(station.getLocation()).isNotNull();
        });
    }

    @Test
    void mapShowsClustersHeatmapAndStationsOfVisibleArea() throws Exception {
        importer.importFrom(new StringReader(SAMPLE));
        StationMapView view = openMap();

        CollectionContainer<Station> stationsDc = container(view, "stationsDc");
        // в кластеры и тепловую карту попадают только станции с координатами;
        // для тысяч точек экран грузит лишь название и координаты
        assertThat(stationsDc.getItems()).extracting(Station::getName)
                .contains("Тестовая-1", "Тестовая-2")
                .doesNotContain("Тестовая без координат");

        GeoMap map = UiTestUtils.getComponent(view, "map");
        CollectionContainer<Station> visible = container(view, "visibleStationsDc");

        // мелкий масштаб: отдельных точек нет
        view.onMapMoveEnd(new MapMoveEndEvent(map, false, new Coordinate(37.6, 55.75),
                new Extent(36, 55, 39, 56.5), 6, 0));
        assertThat(visible.getItems()).isEmpty();

        // крупный масштаб: только станции видимой области
        view.onMapMoveEnd(new MapMoveEndEvent(map, false, new Coordinate(37.6, 55.75),
                new Extent(37.5, 55.7, 37.7, 55.8), StationMapView.POINT_ZOOM, 0));
        assertThat(visible.getItems()).extracting(Station::getCode)
                .contains("900001")
                .doesNotContain("900002");

        Station clicked = visible.getItems().stream()
                .filter(s -> s.getCode().equals("900001")).findFirst().orElseThrow();
        view.showStationCard(clicked);
        assertThat(UiTestUtils.<com.vaadin.flow.component.html.Span>getComponent(view, "stationCardText").getText())
                .contains("Тестовая-1", "900001", "Московская");

        // фильтр по дороге подставляет в кластеры источник со станциями дороги, сброс - снова всю сеть
        Railway moscow = dataManager.load(Railway.class)
                .query("select e from wr_Railway e where e.code = 'МСК'").one();
        long moscowWithCoords = dataManager.loadValue("select count(e) from wr_Station e"
                + " where e.railway = :r and e.latitude is not null", Long.class).parameter("r", moscow).one();
        view.filterByRailway(moscow);
        assertThat(clusteredStations(view)).hasSize((int) moscowWithCoords)
                .extracting(Station::getName).contains("Тестовая-1").doesNotContain("Тестовая-2");
        view.filterByRailway(null);
        assertThat(clusteredStations(view)).hasSameSizeAs(stationsDc.getItems());

        view.showMode(StationMapView.Mode.DENSITY);
        HeatmapLayer heatmap = map.getLayerOrNull("heatmapLayer");
        assertThat(heatmap.getVisible()).isTrue();
        view.setHeatmapRadius(12);
        assertThat(heatmap.getRadius()).isEqualTo(12d);
    }

    @AfterEach
    void tearDown() {
        dataManager.load(Station.class)
                .query("select e from wr_Station e where e.code like '9000%'")
                .list()
                .forEach(dataManager::remove);
        // импорт заводит все дороги справочника, учебные данные знают только четыре
        dataManager.load(Railway.class)
                .query("select e from wr_Railway e where e.code not in ('МСК', 'ОКТ', 'СЕВ', 'ГОР')")
                .list()
                .forEach(dataManager::remove);
    }

    private StationMapView openMap() {
        viewBuilders.view(UiTestUtils.getCurrentView(), StationMapView.class).open();
        return UiTestUtils.getCurrentView();
    }

    @SuppressWarnings("unchecked")
    private static List<Station> clusteredStations(StationMapView view) {
        GeoMap map = UiTestUtils.getComponent(view, "map");
        VectorLayer layer = map.getLayer("clusterLayer");
        ClusterSource cluster = (ClusterSource) layer.getSource();
        DataVectorSource<Station> points = cluster.getVectorSource();
        return List.copyOf(points.getItems().getItems());
    }

    private static CollectionContainer<Station> container(StationMapView view, String id) {
        return ViewControllerUtils.getViewData(view).getContainer(id);
    }

    private long stationCount() {
        return dataManager.loadValue("select count(e) from wr_Station e", Long.class).one();
    }

    private Station station(String code) {
        return dataManager.load(Station.class)
                .query("select e from wr_Station e where e.code = :code")
                .parameter("code", code)
                .fetchPlan(fp -> fp.addFetchPlan(io.jmix.core.FetchPlan.BASE).add("railway"))
                .one();
    }

    private static List<String[]> bundledRows() throws Exception {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                new ClassPathResource(StationDirectoryImporter.RESOURCE).getInputStream(),
                StandardCharsets.UTF_8))) {
            return reader.lines().skip(1).map(line -> line.split(";", -1)).toList();
        }
    }
}
