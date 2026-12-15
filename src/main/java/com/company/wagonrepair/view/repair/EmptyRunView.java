package com.company.wagonrepair.view.repair;

import com.company.wagonrepair.entity.Depot;
import com.company.wagonrepair.entity.Repair;
import com.company.wagonrepair.view.main.MainView;
import com.vaadin.flow.router.Route;
import io.jmix.flowui.component.SupportsTypedValue.TypedValueChangeEvent;
import io.jmix.flowui.component.datepicker.TypedDatePicker;
import io.jmix.flowui.model.CollectionContainer;
import io.jmix.flowui.model.CollectionLoader;
import io.jmix.flowui.view.*;
import io.jmix.mapsflowui.component.model.layer.TileLayer;
import io.jmix.mapsflowui.component.model.source.DataVectorSource;
import io.jmix.mapsflowui.component.model.source.XyzSource;
import io.jmix.mapsflowui.kit.component.model.style.Style;
import io.jmix.mapsflowui.kit.component.model.style.stroke.Stroke;
import com.company.wagonrepair.entity.Station;
import com.company.wagonrepair.rail.RailRoute;
import com.company.wagonrepair.rail.RailRouter;
import com.company.wagonrepair.rail.RouteProblem;
import io.jmix.core.Messages;
import io.jmix.flowui.Notifications;
import org.jspecify.annotations.Nullable;
import org.locationtech.jts.geom.Coordinate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Порожний пробег: на выбранную дату линии от станции отцепки заявки до депо ремонта.
 * Линия идёт по рельсам (путь даёт RailRouter); пока пути нет - прямая пунктиром.
 * Депо не ближайшее к станции отцепки по километрам пути - линия красная, иначе синяя.
 */
@Route(value = "repairs/empty-run", layout = MainView.class)
@ViewController(id = "wr_Repair.emptyRun")
@ViewDescriptor(path = "empty-run-view.xml")
public class EmptyRunView extends StandardView {

    static final String NEAREST_COLOR = "#1e78dc";
    static final String DETOUR_COLOR = "#d32020";
    static final List<Double> STRAIGHT_DASH = List.of(8d, 6d);

    @Autowired
    private RailRouter railRouter;
    @Autowired
    private Notifications notifications;
    @Autowired
    private Messages messages;

    // причина, по которой часть линий прямая; уведомление показывается один раз на загрузку
    private @Nullable RouteProblem shownRouteProblem;

    // пути и километры до депо на время экрана: пар «станция - депо» немного
    private final Map<String, RailRoute> routes = new HashMap<>();
    private final Map<UUID, List<@Nullable Double>> kmToDepots = new HashMap<>();

    @Value("${wr.map.tile-url:}")
    private String tileUrl;

    @ViewComponent
    private TypedDatePicker<LocalDate> datePicker;
    @ViewComponent
    private CollectionLoader<Repair> repairsDl;
    @ViewComponent
    private CollectionLoader<Depot> depotsDl;
    @ViewComponent
    private CollectionContainer<Repair> repairsDc;
    @ViewComponent
    private CollectionContainer<Depot> depotsDc;
    @ViewComponent("map.tileLayer")
    private TileLayer tileLayer;
    @ViewComponent("map.routeLayer.routeSource")
    private DataVectorSource<Repair> routeSource;

    @Subscribe
    public void onInit(final InitEvent event) {
        if (tileUrl != null && !tileUrl.isBlank()) {
            tileLayer.setSource(new XyzSource().withUrl(tileUrl.trim()));
        }

        routeSource.setStyleProvider(repair -> {
            Stroke stroke = new Stroke().withWidth(3d).withColor(routeColor(repair));
            return new Style().withStroke(isRailLine(repair) ? stroke : stroke.withLineDash(STRAIGHT_DASH));
        });

        depotsDl.load();

        LocalDate today = LocalDate.now();
        repairsDl.setParameter("date", today);
        datePicker.setValue(today);
        repairsDl.load();
        applyRailLines();
    }

    @Subscribe("datePicker")
    public void onDatePickerValueChange(final TypedValueChangeEvent<TypedDatePicker<LocalDate>, LocalDate> event) {
        applyDate(event.getValue());
    }

    /**
     * Точка проверки в тесте: перезагружает ремонты на указанную дату.
     */
    void applyDate(LocalDate date) {
        if (date == null) {
            repairsDc.getMutableItems().clear();
            return;
        }
        repairsDl.setParameter("date", date);
        repairsDl.load();
        applyRailLines();
    }

    /**
     * Каждому ремонту - путь по рельсам от станции отцепки до депо, если он найден.
     */
    void applyRailLines() {
        RouteProblem problem = null;
        for (Repair repair : repairsDc.getItems()) {
            Station station = repair.getRepairClaim() == null ? null : repair.getRepairClaim().getDetachmentStation();
            Depot depot = repair.getDepot();
            if (station == null || depot == null || station.getLatitude() == null || station.getLongitude() == null
                    || depot.getLatitude() == null || depot.getLongitude() == null) {
                continue;
            }
            String key = station.getId() + "/" + depot.getId();
            RailRoute route = routes.get(key);
            if (route == null) {
                route = railRouter.route(new Coordinate(station.getLongitude(), station.getLatitude()),
                        new Coordinate(depot.getLongitude(), depot.getLatitude()));
                // ответ «граф ещё грузится» не запоминаем: при смене даты путь появится
                if (route.problem() != RouteProblem.GRAPH_LOADING) {
                    routes.put(key, route);
                }
            }
            repair.setRailLine(route.found() ? route.line() : null);
            if (route.problem() == RouteProblem.GRAPH_LOADING || route.problem() == RouteProblem.GRAPH_UNAVAILABLE) {
                problem = route.problem();
            }
        }
        shownRouteProblem = problem;
        if (problem != null) {
            notifications.create(messages.getMessage(problem))
                    .withType(Notifications.Type.WARNING)
                    .show();
        }
        // источник карты берёт геометрию при загрузке контейнера; отдаём элементы заново,
        // чтобы он перечитал линии уже с путями по рельсам
        repairsDc.setItems(new ArrayList<>(repairsDc.getItems()));
    }

    /**
     * Точка проверки в тесте: о какой беде с графом путей сказали пользователю.
     */
    @Nullable RouteProblem getShownRouteProblem() {
        return shownRouteProblem;
    }

    /**
     * Точка проверки в тесте: линия ремонта идёт по рельсам.
     */
    boolean isRailLine(Repair repair) {
        return repair.getRailLine() != null;
    }

    /**
     * Точка проверки в тесте: забыть посчитанные пути (источник пути сменился).
     */
    void clearRouteCache() {
        routes.clear();
        kmToDepots.clear();
    }

    /**
     * Точка проверки в тесте: цвет линии по признаку «депо не ближайшее».
     */
    String routeColor(Repair repair) {
        Station station = repair.getRepairClaim() == null ? null : repair.getRepairClaim().getDetachmentStation();
        List<Depot> depots = depotsDc.getItems();
        Boolean nearest = null;
        int index = depots.indexOf(repair.getDepot());
        if (station != null && station.getLatitude() != null && station.getLongitude() != null && index >= 0) {
            List<@Nullable Double> km = kmToDepots.get(station.getId());
            if (km == null) {
                km = railRouter.railKmTo(new Coordinate(station.getLongitude(), station.getLatitude()),
                        depots.stream().map(d -> new Coordinate(d.getLongitude(), d.getLatitude())).toList());
                // ни одного пути (граф ещё грузится) - не запоминаем, спросим снова
                if (km.stream().anyMatch(java.util.Objects::nonNull)) {
                    kmToDepots.put(station.getId(), km);
                }
            }
            nearest = EmptyRunRoute.isNearestByKm(index, km);
        }
        if (nearest == null) {
            // пути нет - как раньше, по прямой
            nearest = EmptyRunRoute.isNearestDepot(station, repair.getDepot(), depots);
        }
        return nearest ? NEAREST_COLOR : DETOUR_COLOR;
    }
}
