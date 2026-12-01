package com.company.wagonrepair.repair;

import com.company.wagonrepair.WagonRepairApplication;
import com.company.wagonrepair.view.repair.RepairListView;
import io.jmix.flowui.component.groupgrid.GroupInfo;
import io.jmix.groupgridflowui.component.GroupDataGrid;
import io.jmix.tabbedmode.ViewBuilders;
import io.jmix.tabbedmode.testassist.TabbedModeTestAssistConfiguration;
import io.jmix.tabbedmode.testassist.UiTest;
import io.jmix.tabbedmode.testassist.UiTestUtils;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Список ремонтов показывает группирующую таблицу: строки сгруппированы
 * по депо, внутри депо — по виду ремонта.
 */
@UiTest
@SpringBootTest(classes = {WagonRepairApplication.class, TabbedModeTestAssistConfiguration.class})
@ActiveProfiles("test")
public class RepairGroupingTest {

    @Autowired
    ViewBuilders viewBuilders;

    @Test
    void repairsAreGroupedByDepotAndRepairKind() {
        viewBuilders.view(UiTestUtils.getCurrentView(), RepairListView.class).open();
        RepairListView repairListView = UiTestUtils.getCurrentView();

        GroupDataGrid<?> repairsDataGrid = UiTestUtils.getComponent(repairListView, "repairsDataGrid");
        assertThat(repairsDataGrid).isNotNull();
        assertThat(repairsDataGrid.isAggregatable()).isTrue();

        assertThat(repairsDataGrid.hasGroups()).isTrue();

        List<GroupInfo> rootGroups = repairsDataGrid.getRootGroups();
        assertThat(rootGroups).isNotEmpty();

        GroupInfo depotGroup = rootGroups.getFirst();
        assertThat(depotGroup.getProperty().is("depot")).isTrue();
        assertThat(repairsDataGrid.hasChildren(depotGroup)).isTrue();

        GroupInfo repairKindGroup = repairsDataGrid.getChildren(depotGroup).getFirst();
        assertThat(repairKindGroup.getProperty().is("repairKind")).isTrue();
    }
}
