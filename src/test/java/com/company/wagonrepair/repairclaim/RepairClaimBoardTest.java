package com.company.wagonrepair.repairclaim;

import com.company.wagonrepair.WagonRepairApplication;
import com.company.wagonrepair.entity.RepairClaim;
import com.company.wagonrepair.entity.RepairClaimStatus;
import com.company.wagonrepair.view.repairclaim.RepairClaimBoardView;
import com.vaadin.flow.component.Component;
import io.jmix.core.DataManager;
import io.jmix.flowui.model.CollectionContainer;
import io.jmix.flowui.model.DataContext;
import io.jmix.flowui.view.ViewControllerUtils;
import io.jmix.tabbedmode.ViewBuilders;
import io.jmix.tabbedmode.testassist.TabbedModeTestAssistConfiguration;
import io.jmix.tabbedmode.testassist.UiTest;
import io.jmix.tabbedmode.testassist.UiTestUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Доска заявок: экран открывается с данными, смена статуса карточки
 * сохраняется в БД (то, что делает autoSave у kanban).
 */
@UiTest
@SpringBootTest(classes = {WagonRepairApplication.class, TabbedModeTestAssistConfiguration.class})
@ActiveProfiles("test")
public class RepairClaimBoardTest {

    @Autowired
    DataManager dataManager;

    @Autowired
    ViewBuilders viewBuilders;

    private UUID claimId;
    private RepairClaimStatus originalStatus;

    @Test
    void boardOpensWithClaims() {
        RepairClaimBoardView view = openBoard();

        Component kanban = UiTestUtils.getComponent(view, "claimsKanban");
        assertThat(kanban).isNotNull();

        CollectionContainer<RepairClaim> claimsDc = claimsDc(view);
        assertThat(claimsDc.getItems()).isNotEmpty();
    }

    @Test
    void statusChangeIsPersisted() {
        RepairClaimBoardView view = openBoard();

        CollectionContainer<RepairClaim> claimsDc = claimsDc(view);
        RepairClaim claim = claimsDc.getItems().getFirst();

        claimId = claim.getId();
        originalStatus = claim.getStatus();
        RepairClaimStatus newStatus = originalStatus == RepairClaimStatus.IN_WORK
                ? RepairClaimStatus.ACCEPTED
                : RepairClaimStatus.IN_WORK;

        claim.setStatus(newStatus);

        // autoSave у kanban сохраняет DataContext представления
        dataContext(view).save();

        RepairClaim reloaded = dataManager.load(RepairClaim.class).id(claimId).one();
        assertThat(reloaded.getStatus()).isEqualTo(newStatus);
        assertThat(reloaded.getNumber()).isEqualTo(claim.getNumber());
        assertThat(reloaded.getWagon()).isNotNull();
        assertThat(reloaded.getDepot()).isNotNull();
    }

    private RepairClaimBoardView openBoard() {
        viewBuilders.view(UiTestUtils.getCurrentView(), RepairClaimBoardView.class).open();
        return UiTestUtils.getCurrentView();
    }

    @SuppressWarnings("unchecked")
    private CollectionContainer<RepairClaim> claimsDc(RepairClaimBoardView view) {
        return (CollectionContainer<RepairClaim>) ViewControllerUtils.getViewData(view).getContainer("claimsDc");
    }

    private DataContext dataContext(RepairClaimBoardView view) {
        return ViewControllerUtils.getViewData(view).getDataContext();
    }

    @AfterEach
    void tearDown() {
        if (claimId == null) {
            return;
        }
        dataManager.load(RepairClaim.class).id(claimId).optional().ifPresent(claim -> {
            claim.setStatus(originalStatus);
            dataManager.save(claim);
        });
        claimId = null;
        originalStatus = null;
    }
}
