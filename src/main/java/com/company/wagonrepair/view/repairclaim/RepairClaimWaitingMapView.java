package com.company.wagonrepair.view.repairclaim;

import com.company.wagonrepair.entity.RepairClaim;
import com.company.wagonrepair.entity.Station;
import com.company.wagonrepair.view.main.MainView;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.ItemDoubleClickEvent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.slider.IntegerSlider;
import com.vaadin.flow.data.selection.SelectionEvent;
import com.vaadin.flow.router.Route;
import io.jmix.flowui.component.grid.DataGrid;
import io.jmix.flowui.component.radiobuttongroup.JmixRadioButtonGroup;
import io.jmix.flowui.view.MessageBundle;
import io.jmix.flowui.view.StandardView;
import io.jmix.flowui.view.Subscribe;
import io.jmix.flowui.view.ViewComponent;
import io.jmix.flowui.view.ViewController;
import io.jmix.flowui.view.ViewDescriptor;
import io.jmix.mapsflowui.component.GeoMap;
import io.jmix.mapsflowui.component.model.layer.HeatmapLayer;
import io.jmix.mapsflowui.component.model.layer.TileLayer;
import io.jmix.mapsflowui.component.model.layer.VectorLayer;
import io.jmix.mapsflowui.component.model.source.ClusterSource;
import io.jmix.mapsflowui.component.model.source.DataVectorSource;
import io.jmix.mapsflowui.component.model.source.HeatmapDataVectorSource;
import io.jmix.mapsflowui.component.model.source.XyzSource;
import io.jmix.mapsflowui.kit.component.model.style.Fill;
import io.jmix.mapsflowui.kit.component.model.style.Style;
import io.jmix.mapsflowui.kit.component.model.style.text.TextStyle;
import io.jmix.tabbedmode.ViewBuilders;
import org.locationtech.jts.geom.Coordinate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

/**
 * Заявки, ожидающие ремонта: таблица и карта на одном контейнере данных.
 * Щелчок по маркеру выделяет строку, выбор строки центрирует карту.
 * Переключатель над картой показывает те же заявки точками, кластерами или тепловой картой;
 * фильтр таблицы действует на все три режима, потому что слои берут данные из одного контейнера.
 */
@Route(value = "repairClaims/waiting-map", layout = MainView.class)
@ViewController(id = "wr_RepairClaim.waitingMap")
@ViewDescriptor(path = "repair-claim-waiting-map-view.xml")
public class RepairClaimWaitingMapView extends StandardView {

    public enum MapMode {POINTS, CLUSTERS, HEATMAP}

    /**
     * Вес одной заявки на тепловой карте (0..1): несколько заявок на станции дают пятно ярче.
     */
    private static final double CLAIM_WEIGHT = 0.35;

    /**
     * Общий вид: все депо стенда (как mapView в XML).
     */
    private static final Coordinate OVERVIEW_CENTER = new Coordinate(37.6, 56.5);
    private static final double OVERVIEW_ZOOM = 6;

    @Autowired
    private ViewBuilders viewBuilders;

    @Value("${wr.map.tile-url:}")
    private String tileUrl;

    @ViewComponent
    private DataGrid<RepairClaim> claimsDataGrid;
    @ViewComponent
    private GeoMap map;
    @ViewComponent("map.tileLayer")
    private TileLayer tileLayer;
    @ViewComponent("map.claimLayer.claimSource")
    private DataVectorSource<RepairClaim> claimSource;
    @ViewComponent("map.claimLayer")
    private VectorLayer claimLayer;
    @ViewComponent("map.claimClusterLayer")
    private VectorLayer claimClusterLayer;
    @ViewComponent("map.claimClusterLayer.claimClusterSource")
    private ClusterSource claimClusterSource;
    @ViewComponent("map.claimHeatmapLayer")
    private HeatmapLayer claimHeatmapLayer;
    @ViewComponent("map.claimHeatmapLayer.claimHeatmapSource")
    private HeatmapDataVectorSource<RepairClaim> claimHeatmapSource;
    @ViewComponent
    private HorizontalLayout mapToolbar;
    @ViewComponent
    private JmixRadioButtonGroup<MapMode> mapModeGroup;
    @ViewComponent
    private MessageBundle messageBundle;

    private final IntegerSlider radiusSlider = new IntegerSlider(5, 50);

    @Subscribe
    public void onInit(final InitEvent event) {
        if (tileUrl != null && !tileUrl.isBlank()) {
            tileLayer.setSource(new XyzSource().withUrl(tileUrl.trim()));
        }

        claimSource.addGeoObjectClickListener(clickEvent ->
                selectClaimInTable(clickEvent.getItem()));

        claimClusterSource.setPointTextStyle(new Style()
                .withText(new TextStyle()
                        .withFont("bold 12px sans-serif")
                        .withFill(new Fill("#ffffff"))));
        claimHeatmapSource.setWeightProvider(claim -> CLAIM_WEIGHT);

        radiusSlider.setLabel(messageBundle.getMessage("radiusSlider.label"));
        radiusSlider.setValue(claimHeatmapLayer.getRadius().intValue());
        radiusSlider.setWidth("12em");
        radiusSlider.addValueChangeListener(e -> setHeatmapRadius(e.getValue()));
        mapToolbar.add(radiusSlider);

        mapModeGroup.setItems(MapMode.values());
        mapModeGroup.setItemLabelGenerator(mode -> messageBundle.getMessage("mapMode." + mode.name()));
        mapModeGroup.setValue(MapMode.POINTS);
        mapModeGroup.addValueChangeListener(e -> showMapMode(e.getValue()));
        showMapMode(MapMode.POINTS);
    }

    public void showMapMode(MapMode mode) {
        claimLayer.setVisible(mode == MapMode.POINTS);
        claimClusterLayer.setVisible(mode == MapMode.CLUSTERS);
        claimHeatmapLayer.setVisible(mode == MapMode.HEATMAP);
        radiusSlider.setVisible(mode == MapMode.HEATMAP);
        if (mode != MapMode.POINTS) {
            // кластеры и пятна читаются только на общем виде: после щелчка по строке карта приближена к станции
            map.setCenter(OVERVIEW_CENTER);
            map.setZoom(OVERVIEW_ZOOM);
        }
    }

    public void setHeatmapRadius(int radius) {
        claimHeatmapLayer.setRadius((double) radius);
        claimHeatmapLayer.setBlur(radius * 1.5);
    }

    @Subscribe("claimsDataGrid")
    public void onClaimsDataGridSelection(final SelectionEvent<Grid<RepairClaim>, RepairClaim> event) {
        event.getFirstSelectedItem().ifPresent(this::centerOnStation);
    }

    @Subscribe("claimsDataGrid")
    public void onClaimsDataGridItemDoubleClick(final ItemDoubleClickEvent<RepairClaim> event) {
        viewBuilders.detail(this, RepairClaim.class)
                .editEntity(event.getItem())
                .open();
    }

    /**
     * Точка проверки в тесте: щелчок по маркеру выделяет соответствующую строку.
     */
    public void selectClaimInTable(RepairClaim claim) {
        claimsDataGrid.select(claim);
    }

    private void centerOnStation(RepairClaim claim) {
        Station station = claim.getDetachmentStation();
        if (station == null || station.getLatitude() == null || station.getLongitude() == null) {
            return;
        }
        map.setCenter(new Coordinate(station.getLongitude(), station.getLatitude()));
        map.setZoom(9);
    }
}
