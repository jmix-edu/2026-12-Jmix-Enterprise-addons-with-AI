package com.company.wagonrepair.view.repairclaim;

import com.company.wagonrepair.entity.RepairClaim;
import com.company.wagonrepair.entity.Station;
import com.company.wagonrepair.view.main.MainView;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.ItemDoubleClickEvent;
import com.vaadin.flow.data.selection.SelectionEvent;
import com.vaadin.flow.router.Route;
import io.jmix.flowui.component.grid.DataGrid;
import io.jmix.flowui.view.StandardView;
import io.jmix.flowui.view.Subscribe;
import io.jmix.flowui.view.ViewComponent;
import io.jmix.flowui.view.ViewController;
import io.jmix.flowui.view.ViewDescriptor;
import io.jmix.mapsflowui.component.GeoMap;
import io.jmix.mapsflowui.component.model.layer.TileLayer;
import io.jmix.mapsflowui.component.model.source.DataVectorSource;
import io.jmix.mapsflowui.component.model.source.XyzSource;
import io.jmix.tabbedmode.ViewBuilders;
import org.locationtech.jts.geom.Coordinate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

/**
 * Заявки, ожидающие ремонта: таблица и карта на одном контейнере данных.
 * Щелчок по маркеру выделяет строку, выбор строки центрирует карту.
 */
@Route(value = "repairClaims/waiting-map", layout = MainView.class)
@ViewController(id = "wr_RepairClaim.waitingMap")
@ViewDescriptor(path = "repair-claim-waiting-map-view.xml")
public class RepairClaimWaitingMapView extends StandardView {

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

    @Subscribe
    public void onInit(final InitEvent event) {
        if (tileUrl != null && !tileUrl.isBlank()) {
            tileLayer.setSource(new XyzSource().withUrl(tileUrl.trim()));
        }

        claimSource.addGeoObjectClickListener(clickEvent ->
                selectClaimInTable(clickEvent.getItem()));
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
