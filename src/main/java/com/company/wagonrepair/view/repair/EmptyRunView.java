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
import org.springframework.beans.factory.annotation.Value;

import java.time.LocalDate;

/**
 * Порожний пробег: на выбранную дату линии от станции отцепки заявки до депо
 * ремонта. Депо не ближайшее к станции отцепки — линия красная, иначе синяя.
 */
@Route(value = "repairs/empty-run", layout = MainView.class)
@ViewController(id = "wr_Repair.emptyRun")
@ViewDescriptor(path = "empty-run-view.xml")
public class EmptyRunView extends StandardView {

    static final String NEAREST_COLOR = "#1e78dc";
    static final String DETOUR_COLOR = "#d32020";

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

        routeSource.setStyleProvider(repair -> new Style()
                .withStroke(new Stroke()
                        .withWidth(3d)
                        .withColor(routeColor(repair))));

        depotsDl.load();

        LocalDate today = LocalDate.now();
        repairsDl.setParameter("date", today);
        datePicker.setValue(today);
        repairsDl.load();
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
    }

    /**
     * Точка проверки в тесте: цвет линии по признаку «депо не ближайшее».
     */
    String routeColor(Repair repair) {
        boolean nearest = EmptyRunRoute.isNearestDepot(
                repair.getRepairClaim() == null ? null : repair.getRepairClaim().getDetachmentStation(),
                repair.getDepot(),
                depotsDc.getItems());
        return nearest ? NEAREST_COLOR : DETOUR_COLOR;
    }
}
