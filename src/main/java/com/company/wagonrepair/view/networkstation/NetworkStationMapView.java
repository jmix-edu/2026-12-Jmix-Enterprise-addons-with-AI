package com.company.wagonrepair.view.networkstation;

import com.company.wagonrepair.entity.NetworkStation;
import com.company.wagonrepair.entity.RepairClaim;
import com.company.wagonrepair.view.main.MainView;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.router.Route;
import io.jmix.core.Messages;
import io.jmix.flowui.component.radiobuttongroup.JmixRadioButtonGroup;
import io.jmix.flowui.model.CollectionContainer;
import io.jmix.flowui.model.CollectionLoader;
import io.jmix.flowui.view.*;
import io.jmix.mapsflowui.component.GeoMap;
import io.jmix.mapsflowui.component.model.layer.HeatmapLayer;
import io.jmix.mapsflowui.component.model.layer.TileLayer;
import io.jmix.mapsflowui.component.model.layer.VectorLayer;
import io.jmix.mapsflowui.component.model.source.ClusterSource;
import io.jmix.mapsflowui.component.model.source.HeatmapDataVectorSource;
import io.jmix.mapsflowui.component.model.source.XyzSource;
import io.jmix.mapsflowui.kit.component.model.style.Fill;
import io.jmix.mapsflowui.kit.component.model.style.Style;
import io.jmix.mapsflowui.kit.component.model.style.text.TextStyle;
import org.locationtech.jts.geom.Coordinate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

import java.util.List;

/**
 * Станции сети РЖД на карте: тысячи точек из справочника, собранного из открытых данных.
 * Три режима: кластеры станций, тепловая карта плотности станций, тепловая карта заявок стенда
 * по станциям отцепки. Режим меняет видимость слоёв, данные загружаются один раз.
 */
@Route(value = "networkStations/map", layout = MainView.class)
@ViewController(id = "wr_NetworkStation.map")
@ViewDescriptor(path = "network-station-map-view.xml")
public class NetworkStationMapView extends StandardView {

    public enum Mode {CLUSTERS, STATION_DENSITY, CLAIMS}

    /**
     * Вес одной точки тепловой карты (0..1). С весом 1 тысячи соседних станций и
     * десятки заявок на одной станции сливаются в сплошное красное пятно.
     */
    private static final double STATION_WEIGHT = 0.15;
    private static final double CLAIM_WEIGHT = 0.12;

    @Autowired
    private Messages messages;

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
    @ViewComponent("map.stationHeatmapLayer")
    private HeatmapLayer stationHeatmapLayer;
    @ViewComponent("map.claimHeatmapLayer")
    private HeatmapLayer claimHeatmapLayer;
    @ViewComponent("map.stationHeatmapLayer.stationHeatmapSource")
    private HeatmapDataVectorSource<NetworkStation> stationHeatmapSource;
    @ViewComponent("map.claimHeatmapLayer.claimHeatmapSource")
    private HeatmapDataVectorSource<RepairClaim> claimHeatmapSource;
    @ViewComponent
    private JmixRadioButtonGroup<Mode> modeGroup;
    @ViewComponent
    private Span stationsInfo;
    @ViewComponent
    private CollectionContainer<NetworkStation> stationsDc;

    @Subscribe
    public void onInit(final InitEvent event) {
        if (tileUrl != null && !tileUrl.isBlank()) {
            tileLayer.setSource(new XyzSource().withUrl(tileUrl.trim()));
        }
        clusterSource.setAttributions(List.of(messages.getMessage(getClass(), "osmAttribution")));
        // число станций в кластере - подписью на кружке
        clusterSource.setPointTextStyle(new Style()
                .withText(new TextStyle()
                        .withFont("bold 11px sans-serif")
                        .withFill(new Fill("#ffffff"))));

        stationHeatmapSource.setWeightProvider(station -> STATION_WEIGHT);
        claimHeatmapSource.setWeightProvider(claim -> CLAIM_WEIGHT);

        modeGroup.setItems(Mode.values());
        modeGroup.setItemLabelGenerator(mode -> messages.getMessage(getClass(), "mode." + mode.name()));
        modeGroup.setValue(Mode.CLUSTERS);
        modeGroup.addValueChangeListener(e -> showMode(e.getValue()));
    }

    @Subscribe(id = "stationsDl", target = Target.DATA_LOADER)
    public void onStationsDlPostLoad(final CollectionLoader.PostLoadEvent<NetworkStation> event) {
        stationsInfo.setText(messages.formatMessage(getClass(), "stationsInfo", stationsDc.getItems().size()));
    }

    public void showMode(Mode mode) {
        clusterLayer.setVisible(mode == Mode.CLUSTERS);
        stationHeatmapLayer.setVisible(mode == Mode.STATION_DENSITY);
        claimHeatmapLayer.setVisible(mode == Mode.CLAIMS);
        // заявки стенда - вокруг Москвы, станции - по всей сети
        if (mode == Mode.CLAIMS) {
            map.setCenter(new Coordinate(38.5, 56.8));
            map.setZoom(5.5);
        } else {
            map.setCenter(new Coordinate(65, 58));
            map.setZoom(3.5);
        }
    }
}
