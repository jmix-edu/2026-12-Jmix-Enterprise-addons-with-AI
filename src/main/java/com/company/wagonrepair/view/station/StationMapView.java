package com.company.wagonrepair.view.station;

import com.company.wagonrepair.entity.Railway;
import com.company.wagonrepair.entity.Station;
import com.company.wagonrepair.view.main.MainView;
import com.vaadin.flow.component.AbstractField;
import com.vaadin.flow.component.ClickEvent;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.slider.IntegerSlider;
import com.vaadin.flow.router.Route;
import io.jmix.core.DataManager;
import io.jmix.core.FetchPlan;
import io.jmix.flowui.component.combobox.EntityComboBox;
import io.jmix.flowui.component.radiobuttongroup.JmixRadioButtonGroup;
import io.jmix.flowui.model.CollectionContainer;
import io.jmix.flowui.model.CollectionLoader;
import io.jmix.flowui.model.DataComponents;
import io.jmix.flowui.view.*;
import io.jmix.mapsflowui.component.GeoMap;
import io.jmix.mapsflowui.component.data.ContainerDataVectorSourceItems;
import io.jmix.mapsflowui.component.event.MapMoveEndEvent;
import io.jmix.mapsflowui.component.model.layer.HeatmapLayer;
import io.jmix.mapsflowui.component.model.layer.TileLayer;
import io.jmix.mapsflowui.component.model.layer.VectorLayer;
import io.jmix.mapsflowui.component.model.source.ClusterSource;
import io.jmix.mapsflowui.component.model.source.DataVectorSource;
import io.jmix.mapsflowui.component.model.source.HeatmapDataVectorSource;
import io.jmix.mapsflowui.component.model.source.XyzSource;
import io.jmix.mapsflowui.kit.component.model.Extent;
import io.jmix.mapsflowui.kit.component.model.Padding;
import io.jmix.mapsflowui.kit.component.model.style.Fill;
import io.jmix.mapsflowui.kit.component.model.style.PointStyle;
import io.jmix.mapsflowui.kit.component.model.style.Style;
import io.jmix.mapsflowui.kit.component.model.style.image.CircleStyle;
import io.jmix.mapsflowui.kit.component.model.style.stroke.Stroke;
import io.jmix.mapsflowui.kit.component.model.style.text.TextStyle;
import io.jmix.tabbedmode.ViewBuilders;
import org.jspecify.annotations.Nullable;
import org.locationtech.jts.geom.Coordinate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

import java.util.List;

/**
 * Станции сети на карте: тысячи точек справочника, собранного из открытых данных.
 * <ul>
 *     <li>Кластеры: на мелком масштабе станции собраны в кружки с числом, щелчок по кружку приближает карту.
 *     С масштаба {@link #POINT_ZOOM} кластеры сменяются отдельными точками видимой области:
 *     сервер подгружает только станции, попавшие в окно карты, и по щелчку показывает карточку станции.</li>
 *     <li>Плотность: тепловая карта по всем станциям, радиус пятна - ползунком.</li>
 * </ul>
 * Фильтр по дороге подставляет в слои станции дороги и вписывает карту в её границы.
 */
@Route(value = "stations/map", layout = MainView.class)
@ViewController(id = "wr_Station.map")
@ViewDescriptor(path = "station-map-view.xml")
public class StationMapView extends StandardView {

    public enum Mode {CLUSTERS, DENSITY}

    /**
     * С этого масштаба вместо кластеров видны отдельные станции (совпадает с minZoom/maxZoom слоёв в XML).
     */
    public static final double POINT_ZOOM = 10;

    /**
     * Вес одной станции на тепловой карте (0..1). С весом 1 тысячи соседних станций
     * сливаются в сплошное красное пятно.
     */
    private static final double STATION_WEIGHT = 0.05;

    @Autowired
    private DataManager dataManager;
    @Autowired
    private ViewBuilders viewBuilders;
    @Autowired
    private DataComponents dataComponents;

    @Value("${wr.map.tile-url:}")
    private String tileUrl;

    @ViewComponent
    private GeoMap map;
    @ViewComponent("map.tileLayer")
    private TileLayer tileLayer;
    @ViewComponent("map.clusterLayer")
    private VectorLayer clusterLayer;
    @ViewComponent("map.clusterLayer.clusterSource")
    private ClusterSource clusterSource;
    @ViewComponent("map.visibleStationsLayer")
    private VectorLayer visibleStationsLayer;
    @ViewComponent("map.visibleStationsLayer.visibleStationsSource")
    private DataVectorSource<Station> visibleStationsSource;
    @ViewComponent("map.heatmapLayer")
    private HeatmapLayer heatmapLayer;
    @ViewComponent("map.heatmapLayer.heatmapSource")
    private HeatmapDataVectorSource<Station> heatmapSource;
    @ViewComponent
    private HorizontalLayout toolbar;
    @ViewComponent
    private JmixRadioButtonGroup<Mode> modeGroup;
    @ViewComponent
    private EntityComboBox<Railway> railwayFilter;
    @ViewComponent
    private Span stationsInfo;
    @ViewComponent
    private HorizontalLayout stationCard;
    @ViewComponent
    private Span stationCardText;
    @ViewComponent
    private CollectionContainer<Station> stationsDc;
    @ViewComponent
    private CollectionLoader<Station> visibleStationsDl;
    @ViewComponent
    private CollectionContainer<Station> visibleStationsDc;
    @ViewComponent
    private MessageBundle messageBundle;

    private final IntegerSlider radiusSlider = new IntegerSlider(2, 30);

    @Nullable
    private Station selectedStation;
    private static final Coordinate NETWORK_CENTER = new Coordinate(65, 58);
    private static final double NETWORK_ZOOM = 3.5;

    @Nullable
    private Extent lastExtent;
    private double lastZoom;

    @Subscribe
    public void onInit(final InitEvent event) {
        if (tileUrl != null && !tileUrl.isBlank()) {
            tileLayer.setSource(new XyzSource().withUrl(tileUrl.trim()));
        }
        clusterSource.setAttributions(List.of(messageBundle.getMessage("osmAttribution")));
        // число станций в кластере - подписью на кружке
        clusterSource.setPointTextStyle(new Style()
                .withText(new TextStyle()
                        .withFont("bold 11px sans-serif")
                        .withFill(new Fill("#ffffff"))));

        visibleStationsSource.setStyleProvider(this::stationStyle);
        visibleStationsSource.addGeoObjectClickListener(click -> showStationCard(click.getItem()));
        map.addMoveEndListener(this::onMapMoveEnd);

        heatmapSource.setWeightProvider(station -> STATION_WEIGHT);
        radiusSlider.setLabel(messageBundle.getMessage("radiusSlider.label"));
        radiusSlider.setValue(heatmapLayer.getRadius().intValue());
        radiusSlider.setWidth("12em");
        radiusSlider.addValueChangeListener(e -> setHeatmapRadius(e.getValue()));
        toolbar.addComponentAtIndex(1, radiusSlider);

        modeGroup.setItems(Mode.values());
        modeGroup.setItemLabelGenerator(mode -> messageBundle.getMessage("mode." + mode.name()));
        modeGroup.setValue(Mode.CLUSTERS);
        modeGroup.addValueChangeListener(e -> showMode(e.getValue()));
        showMode(Mode.CLUSTERS);
    }

    @Subscribe(id = "stationsDl", target = Target.DATA_LOADER)
    public void onStationsDlPostLoad(final CollectionLoader.PostLoadEvent<Station> event) {
        updateStationsInfo(stationsDc.getItems().size(), null);
    }

    @Subscribe("railwayFilter")
    public void onRailwayFilterValueChange(
            final AbstractField.ComponentValueChangeEvent<EntityComboBox<Railway>, Railway> event) {
        filterByRailway(event.getValue());
    }

    /**
     * Фильтр по дороге. Контейнер всей сети не перезагружается: Jmix Maps 3.1.1 переносит замену
     * элементов контейнера на клиент поштучно, и кластерный источник пересчитывается после каждой
     * точки - на 11 тысячах станций вкладка зависает. Поэтому в слои подставляется новый источник:
     * со станциями дороги или снова с уже загруженной сетью. Клиент получает его целиком, как при открытии.
     */
    public void filterByRailway(@Nullable Railway railway) {
        hideStationCard();
        if (railway == null) {
            showStations(stationsDc);
            updateStationsInfo(stationsDc.getItems().size(), null);
            map.setCenter(NETWORK_CENTER);
            map.setZoom(NETWORK_ZOOM);
        } else {
            List<Station> stations = dataManager.load(Station.class)
                    .query("select e from wr_Station e where e.railway = :railway"
                            + " and e.latitude is not null and e.longitude is not null")
                    .parameter("railway", railway)
                    .fetchPlan(fp -> fp.addFetchPlan(FetchPlan.INSTANCE_NAME).add("location"))
                    .list();
            CollectionContainer<Station> container = dataComponents.createCollectionContainer(Station.class);
            container.setItems(stations);
            showStations(container);
            updateStationsInfo(stations.size(), railway);
            fitToStations(stations);
        }
        reloadVisibleStations();
    }

    private void showStations(CollectionContainer<Station> container) {
        DataVectorSource<Station> points = new DataVectorSource<>();
        points.setItems(new ContainerDataVectorSourceItems<>(container, "location"));
        // кластер заменяется целиком: замена только вложенного источника в 3.1.1 даёт
        // ошибку синхронизации в консоли браузера (SelectInteractions ждёт у кластера getFeatureSelectEnabled)
        ClusterSource cluster = new ClusterSource()
                .withDistance(clusterSource.getDistance())
                .withMinDistance(clusterSource.getMinDistance())
                .withAttributions(clusterSource.getAttributions())
                .withPointTextStyle(clusterSource.getPointTextStyle())
                .withVectorSource(points);
        clusterLayer.setSource(cluster);
        clusterSource = cluster;

        HeatmapDataVectorSource<Station> heat = new HeatmapDataVectorSource<>();
        heat.setItems(new ContainerDataVectorSourceItems<>(container, "location"));
        heat.setWeightProvider(station -> STATION_WEIGHT);
        heatmapLayer.setSource(heat);
    }

    private void updateStationsInfo(int onMap, @Nullable Railway railway) {
        long total = railway == null
                ? dataManager.loadValue("select count(e) from wr_Station e", Long.class).one()
                : dataManager.loadValue("select count(e) from wr_Station e where e.railway = :railway", Long.class)
                .parameter("railway", railway)
                .one();
        stationsInfo.setText(messageBundle.formatMessage("stationsInfo", onMap, total));
    }

    @Subscribe(id = "openStationButton", subject = "clickListener")
    public void onOpenStationButtonClick(final ClickEvent<Button> event) {
        if (selectedStation != null) {
            viewBuilders.detail(this, Station.class)
                    .editEntity(selectedStation)
                    .open();
        }
    }

    public void showMode(Mode mode) {
        boolean clusters = mode == Mode.CLUSTERS;
        clusterLayer.setVisible(clusters);
        visibleStationsLayer.setVisible(clusters);
        heatmapLayer.setVisible(!clusters);
        radiusSlider.setVisible(!clusters);
        if (!clusters) {
            hideStationCard();
        }
    }

    public void setHeatmapRadius(int radius) {
        heatmapLayer.setRadius((double) radius);
        // размытие держим пропорциональным радиусу, иначе пятна становятся то кольцами, то кашей
        heatmapLayer.setBlur(radius * 1.6);
    }

    /**
     * Точка проверки в тесте: карта сдвинулась, на крупном масштабе подгружаются станции видимой области.
     */
    public void onMapMoveEnd(MapMoveEndEvent event) {
        lastExtent = event.getExtent();
        lastZoom = event.getZoom();
        reloadVisibleStations();
    }

    public void showStationCard(Station station) {
        selectedStation = station;
        stationCardText.setText(messageBundle.formatMessage("stationCard",
                station.getName(),
                station.getCode(),
                station.getRailway() != null ? station.getRailway().getName() : "-",
                station.getOperations() != null ? station.getOperations() : "-"));
        stationCard.setVisible(true);
    }

    private void hideStationCard() {
        selectedStation = null;
        stationCard.setVisible(false);
    }

    private void reloadVisibleStations() {
        if (lastExtent == null || lastZoom < POINT_ZOOM) {
            visibleStationsDc.getMutableItems().clear();
            return;
        }
        visibleStationsDl.setParameter("minLat", lastExtent.getMinY());
        visibleStationsDl.setParameter("maxLat", lastExtent.getMaxY());
        visibleStationsDl.setParameter("minLon", lastExtent.getMinX());
        visibleStationsDl.setParameter("maxLon", lastExtent.getMaxX());
        Railway railway = railwayFilter.getValue();
        if (railway != null) {
            visibleStationsDl.setParameter("railway", railway);
        } else {
            visibleStationsDl.removeParameter("railway");
        }
        visibleStationsDl.load();
    }

    private void fitToStations(List<Station> stations) {
        if (stations.isEmpty()) {
            return;
        }
        double minLon = Double.MAX_VALUE, minLat = Double.MAX_VALUE;
        double maxLon = -Double.MAX_VALUE, maxLat = -Double.MAX_VALUE;
        for (Station s : stations) {
            minLon = Math.min(minLon, s.getLongitude());
            maxLon = Math.max(maxLon, s.getLongitude());
            minLat = Math.min(minLat, s.getLatitude());
            maxLat = Math.max(maxLat, s.getLatitude());
        }
        map.zoomToExtent(new Extent(minLon, minLat, maxLon, maxLat));
    }

    private Style stationStyle(Station station) {
        return new PointStyle()
                .withImage(new CircleStyle()
                        .withRadius(5)
                        .withFill(new Fill("#1c7ed6"))
                        .withStroke(new Stroke().withWidth(1.5d).withColor("#ffffff")))
                .withText(new TextStyle()
                        .withText(station.getName())
                        .withFont("11px sans-serif")
                        .withOffsetY(14)
                        .withFill(new Fill("#1a1a1a"))
                        .withBackgroundFill(new Fill("rgba(255, 255, 255, 0.7)"))
                        .withPadding(new Padding(1, 3, 1, 3)))
                .build();
    }
}
