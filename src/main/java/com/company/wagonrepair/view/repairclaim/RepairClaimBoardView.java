package com.company.wagonrepair.view.repairclaim;

import com.company.wagonrepair.entity.RepairClaim;
import com.company.wagonrepair.exception.IllegalClaimStatusTransitionException;
import com.company.wagonrepair.view.main.MainView;
import com.vaadin.flow.router.Route;
import io.jmix.core.DataManager;
import io.jmix.flowui.Notifications;
import io.jmix.flowui.model.CollectionContainer;
import io.jmix.flowui.model.CollectionLoader;
import io.jmix.flowui.model.DataContext;
import io.jmix.flowui.view.Install;
import io.jmix.flowui.view.StandardView;
import io.jmix.flowui.view.ViewComponent;
import io.jmix.flowui.view.ViewController;
import io.jmix.flowui.view.ViewDescriptor;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.UUID;

/**
 * Доска заявок. Перенос карточки сохраняется через DataManager, а не через
 * DataContext: при недопустимом переходе карточка возвращается в прежнюю колонку.
 */
@Route(value = "repairClaims/board", layout = MainView.class)
@ViewController(id = "wr_RepairClaim.board")
@ViewDescriptor(path = "repair-claim-board-view.xml")
public class RepairClaimBoardView extends StandardView {

    @Autowired
    private DataManager dataManager;
    @Autowired
    private Notifications notifications;

    @ViewComponent
    private CollectionContainer<RepairClaim> claimsDc;
    @ViewComponent
    private CollectionLoader<RepairClaim> claimsDl;
    @ViewComponent
    private DataContext dataContext;

    @Install(to = "claimsKanban", subject = "saveDelegate")
    public void onClaimSave(final RepairClaim claim) {
        boolean rejected = false;
        try {
            dataManager.saveWithoutReload(claim);
        } catch (IllegalClaimStatusTransitionException e) {
            notifications.create(e.getMessage())
                    .withType(Notifications.Type.ERROR)
                    .show();
            rejected = true;
        } finally {
            dataContext.evictModified();
            claimsDl.load();
        }
        if (rejected) {
            refreshCard(claim.getId());
        }
    }

    /**
     * Перезагрузки контейнера недостаточно: после отката сериализованный набор
     * карточек совпадает с прежним, свойство dataSource не меняется и клиент его
     * не получает. replaceItem отправляет карточку отдельным обновлением всегда.
     */
    private void refreshCard(UUID id) {
        RepairClaim card = claimsDc.getItemOrNull(id);
        if (card != null) {
            claimsDc.replaceItem(card);
        }
    }
}
