package com.company.wagonrepair.view.runcalculation;

import com.company.wagonrepair.entity.RunCalculation;
import com.company.wagonrepair.entity.Station;
import com.company.wagonrepair.rail.RailRoute;
import com.company.wagonrepair.rail.RouteProblem;
import com.company.wagonrepair.service.RunCalculationService;
import com.company.wagonrepair.view.main.MainView;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.router.Route;
import io.jmix.core.Messages;
import io.jmix.flowui.Notifications;
import io.jmix.flowui.component.grid.DataGrid;
import io.jmix.flowui.model.InstanceContainer;
import io.jmix.flowui.view.*;
import io.jmix.maps.utils.GeometryUtils;
import io.jmix.mapsflowui.component.GeoMap;
import io.jmix.mapsflowui.component.model.FitOptions;
import io.jmix.mapsflowui.kit.component.model.Padding;
import io.jmix.mapsflowui.component.model.feature.LineStringFeature;
import io.jmix.mapsflowui.component.model.feature.PointFeature;
import io.jmix.mapsflowui.component.model.layer.TileLayer;
import io.jmix.mapsflowui.component.model.source.VectorSource;
import io.jmix.mapsflowui.component.model.source.XyzSource;
import io.jmix.mapsflowui.kit.component.model.style.Fill;
import io.jmix.mapsflowui.kit.component.model.style.PointStyle;
import io.jmix.mapsflowui.kit.component.model.style.Style;
import io.jmix.mapsflowui.kit.component.model.style.image.CircleStyle;
import io.jmix.mapsflowui.kit.component.model.style.stroke.Stroke;
import org.jspecify.annotations.Nullable;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.LineString;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

import java.util.List;
import java.util.Locale;

/**
 * Расчёт прогона: пары станций с километрами по пути и по прямой. Выбор строки рисует
 * на карте путь по рельсам (сплошная) и прямую (пунктир). Путь даёт RailRouter - на стенде
 * граф OpenStreetMap, у заказчика его заменяет свой источник.
 */
@Route(value = "runCalculations", layout = MainView.class)
@ViewController(id = "wr_RunCalculation.list")
@ViewDescriptor(path = "run-calculation-list-view.xml")
@LookupComponent("runCalculationsDataGrid")
@DialogMode(width = "64em")
public class RunCalculationListView extends StandardListView<RunCalculation> {

    static final String RAIL_COLOR = "#1e78dc";
    static final String STRAIGHT_COLOR = "#d32020";
    static final List<Double> STRAIGHT_DASH = List.of(8d, 6d);
    private static final Locale RU = Locale.of("ru");

    @Value("${wr.map.tile-url:}")
    private String tileUrl;

    @Autowired
    private RunCalculationService service;
    @Autowired
    private Notifications notifications;
    @Autowired
    private Messages messages;

    @ViewComponent
    private GeoMap map;
    @ViewComponent("map.tileLayer")
    private TileLayer tileLayer;
    @ViewComponent("map.routeLayer.routeSource")
    private VectorSource routeSource;
    @ViewComponent
    private DataGrid<RunCalculation> runCalculationsDataGrid;

    @Subscribe
    public void onInit(final InitEvent event) {
        if (tileUrl != null && !tileUrl.isBlank()) {
            tileLayer.setSource(new XyzSource().withUrl(tileUrl.trim()));
        }
        runCalculationsDataGrid.getColumnByKey("detourRatio").setRenderer(
                new com.vaadin.flow.data.renderer.TextRenderer<>(c ->
                        c.getDetourRatio() == null ? "" : String.format(RU, "%.2f", c.getDetourRatio())));
    }

    @Subscribe(id = "runCalculationsDc", target = Target.DATA_CONTAINER)
    public void onRunCalculationsDcItemChange(final InstanceContainer.ItemChangeEvent<RunCalculation> event) {
        showRoute(event.getItem());
    }

    /**
     * Точка проверки в тестах: рисует путь выбранной пары или очищает карту.
     */
    public void showRoute(@Nullable RunCalculation calculation) {
        routeSource.removeAllFeatures();
        if (calculation == null) {
            return;
        }
        RailRoute route = service.routeOf(calculation);
        if (route.problem() == RouteProblem.NO_COORDINATES) {
            warn(route.problem());
            return;
        }
        Station from = calculation.getFromStation();
        Station to = calculation.getToStation();
        Coordinate a = new Coordinate(from.getLongitude(), from.getLatitude());
        Coordinate b = new Coordinate(to.getLongitude(), to.getLatitude());
        LineString straight = GeometryUtils.getGeometryFactory().createLineString(new Coordinate[]{a, b});

        routeSource.addFeature(new LineStringFeature(straight).withStyles(new Style()
                .withStroke(new Stroke().withColor(STRAIGHT_COLOR).withWidth(2d).withLineDash(STRAIGHT_DASH))));
        if (route.found()) {
            routeSource.addFeature(new LineStringFeature(route.line()).withStyles(new Style()
                    .withStroke(new Stroke().withColor(RAIL_COLOR).withWidth(4d))));
        } else {
            warn(route.problem());
        }
        routeSource.addFeature(point(a, "#2b8a3e"));
        routeSource.addFeature(point(b, "#e8590c"));
        // отступ, чтобы точки станций не упирались в край карты
        map.fit(new FitOptions(route.found() ? route.line().union(straight) : straight)
                .withPadding(new Padding(40, 40, 40, 40)));
    }

    private PointFeature point(Coordinate c, String color) {
        return new PointFeature(GeometryUtils.getGeometryFactory().createPoint(c)).withStyles(new PointStyle()
                .withImage(new CircleStyle()
                        .withRadius(7)
                        .withFill(new Fill(color))
                        .withStroke(new Stroke().withWidth(1.5d).withColor("#ffffff")))
                .build());
    }

    private void warn(@Nullable RouteProblem problem) {
        notifications.create(messages.getMessage(getClass(), "routeNotFound"), messages.getMessage(problem))
                .withType(Notifications.Type.WARNING)
                .withPosition(Notification.Position.BOTTOM_END)
                .show();
    }
}
