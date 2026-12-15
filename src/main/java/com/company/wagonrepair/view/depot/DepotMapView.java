package com.company.wagonrepair.view.depot;

import com.company.wagonrepair.entity.ClaimMarker;
import com.company.wagonrepair.entity.Depot;
import com.company.wagonrepair.entity.RepairClaim;
import com.company.wagonrepair.entity.RepairClaimStatus;
import com.company.wagonrepair.entity.Station;
import com.company.wagonrepair.service.DepotMapService;
import com.company.wagonrepair.service.DepotZoneService;
import com.company.wagonrepair.service.RepairClaimRedirectService;
import com.company.wagonrepair.view.main.MainView;
import com.vaadin.flow.component.ClickEvent;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import io.jmix.flowui.kit.component.button.JmixButton;
import io.jmix.flowui.model.CollectionLoader;
import io.jmix.mapsflowui.component.model.source.HasFeatureModify;
import com.vaadin.flow.router.Route;
import io.jmix.core.DataManager;
import io.jmix.core.FetchPlan;
import io.jmix.core.Messages;
import io.jmix.flowui.Dialogs;
import io.jmix.flowui.Notifications;
import io.jmix.flowui.action.DialogAction;
import io.jmix.flowui.model.CollectionContainer;
import io.jmix.flowui.view.*;
import io.jmix.mapsflowui.component.model.feature.PolygonFeature;
import io.jmix.mapsflowui.component.model.layer.TileLayer;
import io.jmix.mapsflowui.component.model.source.DataVectorSource;
import io.jmix.mapsflowui.component.model.source.HasGeoObjectDrag;
import io.jmix.mapsflowui.component.model.source.VectorSource;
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
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.Polygon;
import io.jmix.maps.utils.GeometryUtils;
import org.springframework.beans.factory.annotation.Value;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Карта депо: маркеры по координатам депо, размер и цвет — по числу ремонтов.
 * Поверх - заявки, которые ещё можно перенаправить (новые и принятые). Маркер заявки
 * перетаскивают из зоны своего депо в зону другого: на старте подсвечивается исходная зона,
 * после отпускания - целевая, и после подтверждения заявка уходит в другое депо. Маркер
 * в любом случае возвращается на станцию отцепки: перетаскивание - жест, а не новые координаты.
 * <p>
 * Дирекция проводит зону вручную: щелчок по зоне выбирает депо, «Править зону» кладёт копию
 * зоны в отдельный редактируемый слой, конец правки сохраняет многоугольник в хранимый
 * атрибут депо. «Вернуть расчётную» очищает его.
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

    @ViewComponent("map.claimLayer.claimSource")
    private DataVectorSource<ClaimMarker> claimSource;

    @ViewComponent("map.highlightLayer.highlightSource")
    private VectorSource highlightSource;

    @ViewComponent
    private CollectionContainer<Depot> depotsDc;

    @ViewComponent
    private Span mapHint;

    @ViewComponent
    private CollectionContainer<ClaimMarker> claimMarkersDc;

    @Autowired
    private DataManager dataManager;

    @Autowired
    private Dialogs dialogs;

    @Autowired
    private Notifications notifications;

    @Autowired
    private Messages messages;

    @Autowired
    private RepairClaimRedirectService redirectService;

    @Autowired
    private DepotZoneService zoneService;

    @ViewComponent
    private CollectionLoader<Depot> depotsDl;

    @ViewComponent("map.zoneEditLayer.zoneEditSource")
    private VectorSource zoneEditSource;

    @ViewComponent
    private HorizontalLayout zoneToolbar;

    @ViewComponent
    private Span zoneInfo;

    @ViewComponent
    private JmixButton editZoneButton;

    @ViewComponent
    private JmixButton resetZoneButton;

    @ViewComponent
    private JmixButton doneZoneButton;

    private Map<UUID, Integer> repairsByDepot = Map.of();

    /** Депо, чья зона выбрана щелчком; null - не выбрано. */
    private UUID selectedDepotId;

    /** Идёт правка: копия зоны лежит в редактируемом слое. */
    private boolean editing;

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

        claimSource.setStyleProvider(marker -> new PointStyle()
                .withImage(new CircleStyle()
                        .withRadius(6)
                        .withFill(new Fill("#e8590c"))
                        .withStroke(new Stroke().withWidth(1.5d).withColor("#ffffff")))
                .build());
        if (redirectService.canRedirect()) {
            claimSource.addGeoObjectDragStartListener(this::onClaimDragStart);
            claimSource.addGeoObjectDragEndListener(this::onClaimDragEnd);
        } else {
            claimSource.setFeatureDragEnabled(false);
            mapHint.setText(messages.getMessage(getClass(), "mapHintReadOnly"));
        }
        loadClaimMarkers();

        if (zoneService.canEditZones()) {
            zoneToolbar.setVisible(true);
            serviceZoneSource.addGeoObjectClickListener(clickEvent -> selectZone(clickEvent.getItem()));
        } else {
            // без права на зоны кнопки режима правки на карте быть не должно
            zoneEditSource.setFeatureModifyEnabled(false);
        }
    }

    private void selectZone(Depot depot) {
        if (editing) {
            return;
        }
        selectedDepotId = depot.getId();
        highlightSource.removeAllFeatures();
        highlight(depot, "rgba(250, 176, 5, 0.25)", "#f08c00");
        updateZoneToolbar();
    }

    private void updateZoneToolbar() {
        Depot depot = depotById(selectedDepotId);
        if (depot == null) {
            zoneInfo.setText(messages.getMessage(getClass(), "zoneInfo.none"));
        } else if (editing) {
            zoneInfo.setText(messages.formatMessage(getClass(), "zoneInfo.editing", depot.getName()));
        } else {
            zoneInfo.setText(messages.formatMessage(getClass(),
                    depot.getManualZone() == null ? "zoneInfo.calculated" : "zoneInfo.manual",
                    depot.getName()));
        }
        editZoneButton.setEnabled(depot != null && !editing);
        resetZoneButton.setEnabled(depot != null && !editing && depot.getManualZone() != null);
        doneZoneButton.setVisible(editing);
    }

    @Subscribe(id = "editZoneButton", subject = "clickListener")
    public void onEditZoneButtonClick(final ClickEvent<JmixButton> event) {
        Depot depot = depotById(selectedDepotId);
        if (depot == null || depot.getServiceZone() == null) {
            return;
        }
        highlightSource.removeAllFeatures();
        zoneEditSource.removeAllFeatures();
        zoneEditSource.addFeature(new PolygonFeature(depot.getServiceZone()).withStyles(new Style()
                .withFill(new Fill("rgba(250, 176, 5, 0.3)"))
                .withStroke(new Stroke().withWidth(3d).withColor("#f08c00"))));
        editing = true;
        updateZoneToolbar();
    }

    /**
     * Конец правки вершин: многоугольник из слоя правки - в хранимый атрибут депо.
     */
    @Subscribe("map.zoneEditLayer.zoneEditSource")
    public void onZoneEditSourceFeatureModifyEnd(final HasFeatureModify.SourceFeatureModifyEndEvent event) {
        event.getFeatures().stream()
                .filter(PolygonFeature.class::isInstance)
                .map(f -> ((PolygonFeature) f).getPolygon())
                .findFirst()
                .ifPresent(this::saveEditedZone);
    }

    /**
     * Сохраняет проведённую зону выбранного депо. Public - для теста: правку мышью на карте
     * тест не повторит, а сохранение и перерисовку проверит.
     */
    public void saveEditedZone(Polygon zone) {
        Depot depot = depotById(selectedDepotId);
        if (depot == null) {
            return;
        }
        try {
            zoneService.saveManualZone(depot.getId(), zone);
            notifications.create(messages.formatMessage(getClass(), "zoneSaved", depot.getName()))
                    .withType(Notifications.Type.SUCCESS)
                    .show();
        } catch (IllegalArgumentException e) {
            warn(messages.getMessage(getClass(), "zoneInvalid"));
        }
        depotsDl.load();
        updateZoneToolbar();
    }

    @Subscribe(id = "doneZoneButton", subject = "clickListener")
    public void onDoneZoneButtonClick(final ClickEvent<JmixButton> event) {
        zoneEditSource.removeAllFeatures();
        editing = false;
        Depot depot = depotById(selectedDepotId);
        if (depot != null) {
            highlight(depot, "rgba(250, 176, 5, 0.25)", "#f08c00");
        }
        updateZoneToolbar();
    }

    @Subscribe(id = "resetZoneButton", subject = "clickListener")
    public void onResetZoneButtonClick(final ClickEvent<JmixButton> event) {
        Depot depot = depotById(selectedDepotId);
        if (depot == null) {
            return;
        }
        zoneService.saveManualZone(depot.getId(), null);
        depotsDl.load();
        notifications.create(messages.formatMessage(getClass(), "zoneReset", depot.getName()))
                .withType(Notifications.Type.SUCCESS)
                .show();
        highlightSource.removeAllFeatures();
        Depot reloaded = depotById(selectedDepotId);
        if (reloaded != null) {
            highlight(reloaded, "rgba(250, 176, 5, 0.25)", "#f08c00");
        }
        updateZoneToolbar();
    }

    /** Для теста: выбрать зону депо, как щелчком по карте. */
    public void selectDepotZone(Depot depot) {
        selectZone(depot);
    }

    /**
     * Маркеры заявок у станции отцепки. Несколько заявок на одной станции разводятся по
     * маленькому кругу, иначе видна и доступна для перетаскивания только верхняя.
     */
    private void loadClaimMarkers() {
        List<RepairClaim> claims = dataManager.load(RepairClaim.class)
                .query("select e from wr_RepairClaim e where e.status in :statuses"
                        + " and e.detachmentStation.latitude is not null order by e.number")
                .parameter("statuses", RepairClaimRedirectService.REDIRECTABLE.stream()
                        .map(RepairClaimStatus::getId).toList())
                .fetchPlan(fp -> fp.addFetchPlan(FetchPlan.BASE)
                        .add("detachmentStation", FetchPlan.BASE)
                        .add("depot", FetchPlan.BASE))
                .list();

        Map<UUID, Integer> perStation = new HashMap<>();
        List<ClaimMarker> markers = new ArrayList<>();
        for (RepairClaim claim : claims) {
            Station station = claim.getDetachmentStation();
            int index = perStation.merge(station.getId(), 1, Integer::sum) - 1;
            double angle = index * 2.4;
            double radius = index == 0 ? 0 : 0.02 + 0.004 * index;

            ClaimMarker marker = dataManager.create(ClaimMarker.class);
            marker.setId(claim.getId());
            marker.setNumber(claim.getNumber());
            marker.setDepotId(claim.getDepot() == null ? null : claim.getDepot().getId());
            marker.setLocation(GeometryUtils.createPoint(
                    station.getLongitude() + radius * Math.cos(angle) * 1.8,
                    station.getLatitude() + radius * Math.sin(angle)));
            markers.add(marker);
        }
        claimMarkersDc.setItems(markers);
    }

    private void onClaimDragStart(HasGeoObjectDrag.GeoObjectDragStartEvent<ClaimMarker> event) {
        highlightSource.removeAllFeatures();
        event.getItems().stream().findFirst()
                .map(marker -> depotById(marker.getDepotId()))
                .ifPresent(depot -> highlight(depot, "rgba(232, 89, 12, 0.25)", "#e8590c"));
    }

    /**
     * Зона, куда отпустили маркер, ищется по точке отпускания среди зон обслуживания.
     */
    private void onClaimDragEnd(HasGeoObjectDrag.GeoObjectDragEndEvent<ClaimMarker> event) {
        ClaimMarker marker = event.getItems().stream().findFirst().orElse(null);
        Coordinate drop = event.getMouseCoordinate();
        if (marker == null || drop == null) {
            resetMap();
            return;
        }
        List<Depot> targets = depotsAt(drop);

        if (targets.isEmpty()) {
            warn(messages.getMessage(getClass(), "claimDrop.outside"));
            resetMap();
            return;
        }
        if (targets.size() > 1) {
            warn(messages.formatMessage(getClass(), "claimDrop.ambiguous",
                    String.join(", ", targets.stream().map(Depot::getName).toList())));
            resetMap();
            return;
        }
        Depot target = targets.getFirst();
        if (Objects.equals(target.getId(), marker.getDepotId())) {
            resetMap();
            return;
        }

        RepairClaim claim = dataManager.load(RepairClaim.class).id(marker.getId())
                .fetchPlan(fp -> fp.addFetchPlan(FetchPlan.BASE).add("depot", FetchPlan.BASE))
                .one();
        String reason = redirectService.checkRedirect(claim, target);
        if (reason != null) {
            warn(reason);
            resetMap();
            return;
        }

        highlight(target, "rgba(47, 158, 68, 0.3)", "#2f9e44");
        dialogs.createOptionDialog()
                .withHeader(messages.getMessage(getClass(), "claimDrop.header"))
                .withText(messages.formatMessage(getClass(), "claimDrop.text",
                        claim.getNumber(), claim.getDepot().getName(), target.getName()))
                .withActions(
                        new DialogAction(DialogAction.Type.YES).withHandler(e -> redirect(claim, target)),
                        new DialogAction(DialogAction.Type.NO).withHandler(e -> resetMap()))
                .open();
    }

    private void redirect(RepairClaim claim, Depot target) {
        try {
            redirectService.redirect(claim, target);
            notifications.create(messages.formatMessage(getClass(), "claimDrop.done",
                            claim.getNumber(), target.getName()))
                    .withType(Notifications.Type.SUCCESS)
                    .show();
        } catch (IllegalStateException e) {
            warn(e.getMessage());
        } finally {
            resetMap();
        }
    }

    /**
     * Маркеры - на станции отцепки, подсветка снята. Новые объекты маркеров, а не те же:
     * перетаскивание уже записало в маркер точку отпускания.
     */
    private void resetMap() {
        highlightSource.removeAllFeatures();
        loadClaimMarkers();
    }

    private void highlight(Depot depot, String fill, String stroke) {
        Polygon zone = depot.getServiceZone();
        if (zone == null) {
            return;
        }
        highlightSource.addFeature(new PolygonFeature(zone).withStyles(new Style()
                .withFill(new Fill(fill))
                .withStroke(new Stroke().withWidth(3d).withColor(stroke))));
    }

    /**
     * Депо, в зону которых попадает точка (долгота - X, широта - Y).
     */
    public List<Depot> depotsAt(Coordinate coordinate) {
        Point point = GeometryUtils.createPoint(coordinate.getX(), coordinate.getY());
        return depotsDc.getItems().stream()
                .filter(d -> d.getServiceZone() != null && d.getServiceZone().contains(point))
                .toList();
    }

    private Depot depotById(UUID id) {
        return id == null ? null : depotsDc.getItemOrNull(id);
    }

    private void warn(String text) {
        notifications.create(text)
                .withType(Notifications.Type.WARNING)
                .show();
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
