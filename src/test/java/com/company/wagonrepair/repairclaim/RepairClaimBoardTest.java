package com.company.wagonrepair.repairclaim;

import com.company.wagonrepair.WagonRepairApplication;
import com.company.wagonrepair.entity.Depot;
import com.company.wagonrepair.entity.RepairClaim;
import com.company.wagonrepair.entity.RepairClaimStatus;
import com.company.wagonrepair.entity.Station;
import com.company.wagonrepair.entity.Wagon;
import com.company.wagonrepair.view.repairclaim.RepairClaimBoardView;
import com.vaadin.flow.component.Component;
import io.jmix.core.DataManager;
import io.jmix.flowui.model.CollectionContainer;
import io.jmix.flowui.model.CollectionLoader;
import io.jmix.flowui.view.ViewControllerUtils;
import io.jmix.kanbanflowui.component.Kanban;
import io.jmix.kanbanflowui.kit.component.KanbanSwimlane;
import io.jmix.tabbedmode.ViewBuilders;
import io.jmix.tabbedmode.testassist.TabbedModeTestAssistConfiguration;
import io.jmix.tabbedmode.testassist.UiTest;
import io.jmix.tabbedmode.testassist.UiTestUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Доска заявок: экран открывается с данными и дорожками по депо, допустимый перенос карточки
 * сохраняется в БД, недопустимый — возвращает карточку в прежнюю колонку.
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

    @Test
    void boardOpensWithClaims() {
        RepairClaimBoardView view = openBoard();

        Component kanban = UiTestUtils.getComponent(view, "claimsKanban");
        assertThat(kanban).isNotNull();

        CollectionContainer<RepairClaim> claimsDc = claimsDc(view);
        assertThat(claimsDc.getItems()).isNotEmpty();

        // дорожки - депо загруженных заявок, ключ дорожки - код депо
        List<String> expected = claimsDc.getItems().stream()
                .map(c -> c.getDepot().getCode())
                .distinct()
                .sorted()
                .toList();
        List<String> lanes = ((Kanban<?>) kanban).getSwimlanes().stream()
                .map(KanbanSwimlane::getDataField)
                .sorted()
                .toList();
        assertThat(lanes).isEqualTo(expected);
        assertThat(claimsDc.getItems())
                .allSatisfy(c -> assertThat(c.getBoardLane()).isEqualTo(c.getDepot().getCode()));
    }

    @Test
    void statusChangeIsPersisted() {
        RepairClaimBoardView view = openBoard();
        RepairClaim claim = createClaim();
        reloadClaims(view);

        RepairClaim card = claimsDc(view).getItemOrNull(claimId);
        assertThat(card).isNotNull();

        card.setStatus(RepairClaimStatus.ACCEPTED);
        view.onClaimSave(card);

        RepairClaim reloaded = dataManager.load(RepairClaim.class).id(claimId).one();
        assertThat(reloaded.getStatus()).isEqualTo(RepairClaimStatus.ACCEPTED);
        assertThat(reloaded.getNumber()).isEqualTo(claim.getNumber());
        assertThat(reloaded.getWagon()).isNotNull();
        assertThat(reloaded.getDepot()).isNotNull();
    }

    @Test
    void invalidTransitionReturnsCard() {
        RepairClaimBoardView view = openBoard();
        createClaim();
        reloadClaims(view);

        RepairClaim card = claimsDc(view).getItemOrNull(claimId);
        assertThat(card).isNotNull();

        // NEW -> DONE недопустим
        card.setStatus(RepairClaimStatus.DONE);
        view.onClaimSave(card);

        RepairClaim reloaded = dataManager.load(RepairClaim.class).id(claimId).one();
        assertThat(reloaded.getStatus()).isEqualTo(RepairClaimStatus.NEW);

        RepairClaim cardAfterReload = claimsDc(view).getItemOrNull(claimId);
        assertThat(cardAfterReload).isNotNull();
        assertThat(cardAfterReload.getStatus()).isEqualTo(RepairClaimStatus.NEW);
    }

    private RepairClaim createClaim() {
        RepairClaim claim = dataManager.create(RepairClaim.class);
        claim.setNumber("ТД-" + System.nanoTime());
        claim.setWagon(dataManager.load(Wagon.class).all().maxResults(1).list().getFirst());
        claim.setDetachmentStation(dataManager.load(Station.class).all().maxResults(1).list().getFirst());
        claim.setDetachmentDate(LocalDate.now().minusDays(2));
        claim.setDepot(dataManager.load(Depot.class).all().maxResults(1).list().getFirst());
        claim.setGuarantee(false);
        claim.setStatus(RepairClaimStatus.NEW);
        RepairClaim saved = dataManager.save(claim);
        claimId = saved.getId();
        return saved;
    }

    private RepairClaimBoardView openBoard() {
        viewBuilders.view(UiTestUtils.getCurrentView(), RepairClaimBoardView.class).open();
        return UiTestUtils.getCurrentView();
    }

    private void reloadClaims(RepairClaimBoardView view) {
        ViewControllerUtils.getViewData(view).<CollectionLoader<RepairClaim>>getLoader("claimsDl").load();
    }

    private CollectionContainer<RepairClaim> claimsDc(RepairClaimBoardView view) {
        return ViewControllerUtils.getViewData(view).getContainer("claimsDc");
    }

    @AfterEach
    void tearDown() {
        if (claimId == null) {
            return;
        }
        dataManager.load(RepairClaim.class).id(claimId).optional().ifPresent(dataManager::remove);
        claimId = null;
    }
}
