package com.company.wagonrepair.view.depot;

import com.company.wagonrepair.entity.Depot;
import com.company.wagonrepair.service.DepotMapService;
import com.company.wagonrepair.view.main.MainView;
import com.vaadin.flow.router.Route;
import io.jmix.flowui.view.*;
import io.jmix.mapsflowui.component.model.layer.TileLayer;
import io.jmix.mapsflowui.component.model.source.DataVectorSource;
import io.jmix.mapsflowui.component.model.source.XyzSource;
import io.jmix.mapsflowui.kit.component.model.Padding;
import io.jmix.mapsflowui.kit.component.model.style.Fill;
import io.jmix.mapsflowui.kit.component.model.style.PointStyle;
import io.jmix.mapsflowui.kit.component.model.style.Style;
import io.jmix.mapsflowui.kit.component.model.style.image.CircleStyle;
import io.jmix.mapsflowui.kit.component.model.style.stroke.Stroke;
import io.jmix.mapsflowui.kit.component.model.style.text.TextStyle;
import io.jmix.tabbedmode.ViewBuilders;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

import java.util.Map;
import java.util.UUID;

/**
 * Карта депо: маркеры по координатам депо, размер и цвет — по числу ремонтов.
 */
@Route(value = "depots/map", layout = MainView.class)
@ViewController(id = "wr_Depot.map")
@ViewDescriptor(path = "depot-map-view.xml")
public class DepotMapView extends StandardView {

    @Autowired
    private DepotMapService depotMapService;

    @Autowired
    private ViewBuilders viewBuilders;

    @Value("${wr.map.tile-url:}")
    private String tileUrl;

    @ViewComponent("map.tileLayer")
    private TileLayer tileLayer;

    @ViewComponent("map.depotLayer.depotSource")
    private DataVectorSource<Depot> depotSource;

    @ViewComponent("map.serviceZoneLayer.serviceZoneSource")
    private DataVectorSource<Depot> serviceZoneSource;

    private Map<UUID, Integer> repairsByDepot = Map.of();

    @Subscribe
    public void onInit(final InitEvent event) {
        if (tileUrl != null && !tileUrl.isBlank()) {
            tileLayer.setSource(new XyzSource().withUrl(tileUrl.trim()));
        }

        repairsByDepot = depotMapService.countRepairsByDepot();

        serviceZoneSource.setStyleProvider(depot -> new Style()
                .withFill(new Fill("rgba(30, 120, 220, 0.15)"))
                .withStroke(new Stroke()
                        .withWidth(2d)
                        .withColor("rgba(30, 120, 220, 0.6)")));

        depotSource.setStyleProvider(this::styleFor);
        depotSource.addGeoObjectClickListener(clickEvent ->
                viewBuilders.detail(this, Depot.class)
                        .editEntity(clickEvent.getItem())
                        .open());
    }

    private Style styleFor(Depot depot) {
        int repairs = repairsByDepot.getOrDefault(depot.getId(), 0);
        DepotMarkerScale scale = DepotMarkerScale.of(repairs);

        return new PointStyle()
                .withImage(new CircleStyle()
                        .withRadius(scale.getRadius())
                        .withFill(new Fill(scale.getColor()))
                        .withStroke(new Stroke()
                                .withWidth(2d)
                                .withColor("#ffffff")))
                .withText(new TextStyle()
                        .withText(depot.getName() + ": " + repairs)
                        .withFont("bold 12px sans-serif")
                        .withOffsetY(scale.getRadius() + 10)
                        .withFill(new Fill("#1a1a1a"))
                        .withBackgroundFill(new Fill("rgba(255, 255, 255, 0.7)"))
                        .withPadding(new Padding(2, 4, 2, 4)))
                .build();
    }
}
