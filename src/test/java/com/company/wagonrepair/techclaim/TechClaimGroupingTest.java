package com.company.wagonrepair.techclaim;

import com.company.wagonrepair.WagonRepairApplication;
import com.company.wagonrepair.view.techclaim.TechClaimListView;
import io.jmix.flowui.component.groupgrid.GroupInfo;
import io.jmix.flowui.kit.component.button.JmixButton;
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
 * Список претензий показывает группирующую таблицу: строки сгруппированы
 * по контрагенту, внутри контрагента — по этапу. Кнопка выгрузки в Excel есть.
 */
@UiTest
@SpringBootTest(classes = {WagonRepairApplication.class, TabbedModeTestAssistConfiguration.class})
@ActiveProfiles("test")
public class TechClaimGroupingTest {

    @Autowired
    ViewBuilders viewBuilders;

    @Test
    void claimsAreGroupedByContractorAndStage() {
        viewBuilders.view(UiTestUtils.getCurrentView(), TechClaimListView.class).open();
        TechClaimListView techClaimListView = UiTestUtils.getCurrentView();

        GroupDataGrid<?> techClaimsDataGrid = UiTestUtils.getComponent(techClaimListView, "techClaimsDataGrid");
        assertThat(techClaimsDataGrid).isNotNull();
        assertThat(techClaimsDataGrid.isAggregatable()).isTrue();

        assertThat(techClaimsDataGrid.hasGroups()).isTrue();

        List<GroupInfo> rootGroups = techClaimsDataGrid.getRootGroups();
        assertThat(rootGroups).isNotEmpty();

        GroupInfo contractorGroup = rootGroups.getFirst();
        assertThat(contractorGroup.getProperty().is("contractor")).isTrue();
        assertThat(techClaimsDataGrid.hasChildren(contractorGroup)).isTrue();

        GroupInfo stageGroup = techClaimsDataGrid.getChildren(contractorGroup).getFirst();
        assertThat(stageGroup.getProperty().is("stage")).isTrue();
    }

    @Test
    void excelExportButtonIsAvailable() {
        viewBuilders.view(UiTestUtils.getCurrentView(), TechClaimListView.class).open();
        TechClaimListView techClaimListView = UiTestUtils.getCurrentView();

        JmixButton excelExportBtn = UiTestUtils.getComponent(techClaimListView, "excelExportBtn");
        assertThat(excelExportBtn).isNotNull();
        assertThat(excelExportBtn.isEnabled()).isTrue();
        assertThat(excelExportBtn.isVisible()).isTrue();
    }
}
