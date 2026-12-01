package com.company.wagonrepair.stand;

import com.company.wagonrepair.WagonRepairApplication;
import com.company.wagonrepair.entity.*;
import io.jmix.core.DataManager;
import io.jmix.core.Metadata;
import io.jmix.core.security.SystemAuthenticator;
import io.jmix.flowui.kit.component.button.JmixButton;
import io.jmix.flowui.view.StandardDetailView;
import io.jmix.flowui.view.StandardListView;
import io.jmix.flowui.view.View;
import io.jmix.tabbedmode.ViewBuilders;
import io.jmix.tabbedmode.testassist.TabbedModeTestAssistConfiguration;
import io.jmix.tabbedmode.testassist.UiTest;
import io.jmix.tabbedmode.testassist.UiTestUtils;
import com.company.wagonrepair.view.contract.ContractListView;
import com.company.wagonrepair.view.contractor.ContractorListView;
import com.company.wagonrepair.view.depot.DepotListView;
import com.company.wagonrepair.view.documentpacket.DocumentPacketListView;
import com.company.wagonrepair.view.railway.RailwayListView;
import com.company.wagonrepair.view.repair.RepairListView;
import com.company.wagonrepair.view.repairclaim.RepairClaimListView;
import com.company.wagonrepair.view.station.StationListView;
import com.company.wagonrepair.view.techclaim.TechClaimListView;
import com.company.wagonrepair.view.wagon.WagonListView;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Стенд на старте курса: данные на месте, каждый список открывается,
 * форма создания из списка открывается (дескрипторы разбираются при открытии).
 */
@UiTest
@SpringBootTest(classes = {WagonRepairApplication.class, TabbedModeTestAssistConfiguration.class})
@ActiveProfiles("test")
public class StandSmokeTest {

    @Autowired
    DataManager dataManager;
    @Autowired
    SystemAuthenticator systemAuthenticator;
    @Autowired
    ViewBuilders viewBuilders;
    @Autowired
    Metadata metadata;

    @Test
    void demoDataIsLoaded() {
        systemAuthenticator.runWithSystem(() -> {
            assertThat(count(Railway.class)).isEqualTo(4);
            assertThat(count(Station.class)).isEqualTo(27);
            assertThat(count(Depot.class)).isEqualTo(10);
            assertThat(count(Wagon.class)).isEqualTo(200);
            assertThat(count(Repair.class)).isGreaterThan(300);
            assertThat(count(TechClaim.class)).isBetween(5L, 15L);
            assertThat(count(DocumentPacket.class)).isGreaterThan(200);
            List<RepairClaim> guarantee = dataManager.load(RepairClaim.class)
                    .query("select c from wr_RepairClaim c where c.guarantee = true and c.previousRepair is not null")
                    .list();
            assertThat(guarantee).isNotEmpty();
        });
    }

    @Test
    void everyListAndDetailViewOpens() {
        for (Class<? extends StandardListView<?>> listView : List.of(
                RailwayListView.class, StationListView.class, ContractorListView.class, DepotListView.class,
                ContractListView.class, WagonListView.class, RepairClaimListView.class, RepairListView.class,
                TechClaimListView.class, DocumentPacketListView.class)) {
            viewBuilders.view(UiTestUtils.getCurrentView(), listView).open();
            View<?> list = UiTestUtils.getCurrentView();
            assertThat(list).isInstanceOf(listView);

            JmixButton createButton = UiTestUtils.getComponent(list, "createButton");
            createButton.click();
            assertThat((View<?>) UiTestUtils.getCurrentView()).isInstanceOf(StandardDetailView.class);
        }
    }

    private long count(Class<?> entityClass) {
        String entityName = metadata.getClass(entityClass).getName();
        return dataManager.loadValue("select count(e) from " + entityName + " e", Long.class).one();
    }
}
