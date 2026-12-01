package com.company.wagonrepair.stand;

import com.company.wagonrepair.WagonRepairApplication;
import com.company.wagonrepair.view.repair.RepairListView;
import io.jmix.tabbedmode.ViewBuilders;
import io.jmix.tabbedmode.Views;
import io.jmix.tabbedmode.testassist.TabbedModeTestAssistConfiguration;
import io.jmix.tabbedmode.testassist.UiTest;
import io.jmix.tabbedmode.testassist.UiTestUtils;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Главный экран в режиме вкладок: открытый экран попадает в рабочую область
 * главного окна и становится текущим.
 */
@UiTest
@SpringBootTest(classes = {WagonRepairApplication.class, TabbedModeTestAssistConfiguration.class})
@ActiveProfiles("test")
public class MainViewTabsTest {

    @Autowired
    ViewBuilders viewBuilders;

    @Autowired
    Views views;

    @Test
    void listViewOpensInWorkAreaTab() {
        viewBuilders.view(UiTestUtils.getCurrentView(), RepairListView.class).open();

        RepairListView repairListView = UiTestUtils.getCurrentView();

        assertThat(views.getOpenedViews().getOpenedWorkAreaViews())
                .contains(repairListView);
        assertThat(repairListView).isInstanceOf(RepairListView.class);
    }
}
