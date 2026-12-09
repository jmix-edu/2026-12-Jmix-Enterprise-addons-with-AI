package com.company.wagonrepair.view.repair;

import com.company.wagonrepair.entity.Repair;
import com.company.wagonrepair.view.main.MainView;
import com.vaadin.flow.data.renderer.LitRenderer;
import com.vaadin.flow.data.renderer.Renderer;
import com.vaadin.flow.router.Route;
import io.jmix.core.MetadataTools;
import io.jmix.flowui.component.groupgrid.GroupInfo;
import io.jmix.flowui.component.groupgrid.data.GroupDataGridItems;
import io.jmix.flowui.view.DialogMode;
import io.jmix.flowui.view.LookupComponent;
import io.jmix.flowui.view.StandardListView;
import io.jmix.flowui.view.Supply;
import io.jmix.flowui.view.ViewComponent;
import io.jmix.flowui.view.ViewController;
import io.jmix.flowui.view.ViewDescriptor;
import io.jmix.groupgridflowui.component.GroupDataGrid;
import io.jmix.groupgridflowui.component.renderer.GroupDataGridColumnRendererWrapper;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.util.Objects;

@Route(value = "repairs", layout = MainView.class)
@ViewController(id = "wr_Repair.list")
@ViewDescriptor(path = "repair-list-view.xml")
@LookupComponent("repairsDataGrid")
@DialogMode(width = "64em")
public class RepairListView extends StandardListView<Repair> {

    @Autowired
    private MetadataTools metadataTools;

    @ViewComponent
    private GroupDataGrid<Repair> repairsDataGrid;

    /**
     * Подытог группы. Итога по группе в groupDataGrid 3.1.1 нет: итоговая строка одна на грид.
     * Строка группы - временный пустой экземпляр Repair, поэтому рендерер узнаёт её через
     * getGroupByItem и суммирует стоимость всех записей группы, включая вложенные группы.
     * Считается в памяти, по загруженным записям - как и сама группировка.
     * <p>
     * Обычная колонка группового грида не отдаёт данные строк группы на клиент
     * (DataGridColumn.DataGeneratorWrapper их пропускает). Пропускает всё, кроме рендереров,
     * обёрнутых в GroupDataGridColumnRendererWrapper, - поэтому обёртка. Класс помечен
     * {@code @Internal}: при обновлении Джеймикс проверить, что подытог на месте.
     */
    @Supply(to = "repairsDataGrid.cost", subject = "renderer")
    private Renderer<Repair> repairsDataGridCostRenderer() {
        return new GroupDataGridColumnRendererWrapper<>(
                LitRenderer.<Repair>of("<span style=\"${item.costStyle}\">${item.cost}</span>")
                        .withProperty("cost", this::costText)
                        .withProperty("costStyle", repair -> groupOf(repair) != null ? "font-weight: 600" : ""));
    }

    private String costText(Repair repair) {
        GroupInfo group = groupOf(repair);
        BigDecimal value = group == null
                ? repair.getCost()
                : groupItems().getChildItems(group).stream()
                        .map(Repair::getCost)
                        .filter(Objects::nonNull)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);
        return value == null ? "" : metadataTools.format(value);
    }

    private GroupInfo groupOf(Repair repair) {
        GroupDataGridItems<Repair> items = groupItems();
        return items == null ? null : items.getGroupByItem(repair);
    }

    private GroupDataGridItems<Repair> groupItems() {
        return repairsDataGrid.getItems();
    }
}
