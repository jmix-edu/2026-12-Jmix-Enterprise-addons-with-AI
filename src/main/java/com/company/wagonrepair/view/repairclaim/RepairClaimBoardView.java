package com.company.wagonrepair.view.repairclaim;

import com.company.wagonrepair.entity.Depot;
import com.company.wagonrepair.entity.RepairClaim;
import com.company.wagonrepair.entity.RepairClaimStatus;
import com.company.wagonrepair.exception.IllegalClaimStatusTransitionException;
import com.company.wagonrepair.view.main.MainView;
import com.vaadin.flow.router.Route;
import io.jmix.core.DataManager;
import io.jmix.flowui.DialogWindows;
import io.jmix.flowui.Notifications;
import io.jmix.flowui.model.CollectionContainer;
import io.jmix.flowui.model.CollectionLoader;
import io.jmix.flowui.model.DataContext;
import io.jmix.flowui.view.Install;
import io.jmix.flowui.view.StandardOutcome;
import io.jmix.flowui.view.StandardView;
import io.jmix.flowui.view.Subscribe;
import io.jmix.flowui.view.Target;
import io.jmix.flowui.view.ViewComponent;
import io.jmix.flowui.view.ViewController;
import io.jmix.flowui.view.ViewDescriptor;
import io.jmix.kanbanflowui.component.Kanban;
import io.jmix.kanbanflowui.kit.component.KanbanSwimlane;
import io.jmix.kanbanflowui.kit.component.event.KanbanDragEndEvent;
import io.jmix.kanbanflowui.kit.component.event.KanbanTaskClickEvent;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Доска заявок. Перенос карточки сохраняется через DataManager, а не через
 * DataContext: при недопустимом переходе карточка возвращается в прежнюю колонку.
 * Дорожки - депо, только для чтения: перенос между дорожками в Kanban 3.1.1 до сервера не
 * доходит, поэтому карточка возвращается на место. Щелчок по карточке открывает заявку в диалоге.
 */
@Route(value = "repairClaims/board", layout = MainView.class)
@ViewController(id = "wr_RepairClaim.board")
@ViewDescriptor(path = "repair-claim-board-view.xml")
public class RepairClaimBoardView extends StandardView {

    private static final String LANE_COLOR = "#5b6b82";
    private static final int LANE_HEIGHT_PX = 260;
    private static final int CLOSED_DAYS = 30;

    @Autowired
    private DataManager dataManager;
    @Autowired
    private Notifications notifications;
    @Autowired
    private DialogWindows dialogWindows;

    @ViewComponent
    private CollectionContainer<RepairClaim> claimsDc;
    @ViewComponent
    private CollectionLoader<RepairClaim> claimsDl;
    @ViewComponent
    private DataContext dataContext;
    @ViewComponent
    private Kanban<RepairClaim> claimsKanban;

    @Subscribe
    public void onInit(final InitEvent event) {
        // Доска - рабочая: открытые заявки и закрытые за последние дни. Все 350 заявок с
        // дорожками дают ~10 тысяч DOM-элементов, и доска открывается секундами.
        claimsDl.setParameter("openStatuses", List.of(RepairClaimStatus.NEW.getId(),
                RepairClaimStatus.ACCEPTED.getId(), RepairClaimStatus.IN_WORK.getId()));
        claimsDl.setParameter("closedSince", LocalDate.now().minusDays(CLOSED_DAYS));
        claimsKanban.addTaskClickListener(this::onTaskClick);
        claimsKanban.addDragEndListener(this::onDragEnd);
    }

    /**
     * Дорожки строятся по депо загруженных заявок: сотрудник депо видит одну свою.
     * Ключ дорожки - код депо, как его отдаёт RepairClaim.getBoardLane().
     */
    /**
     * Загрузка явно, а не dataLoadCoordinator auto: у запроса параметры, которые координатор
     * не связывает ни с контейнером, ни с компонентом, и сам загрузчик он не запускает.
     */
    @Subscribe
    public void onBeforeShow(final BeforeShowEvent event) {
        claimsDl.load();
    }

    @Subscribe(id = "claimsDl", target = Target.DATA_LOADER)
    public void onClaimsDlPostLoad(final CollectionLoader.PostLoadEvent<RepairClaim> event) {
        List<Depot> depots = claimsDc.getItems().stream()
                .map(RepairClaim::getDepot)
                .filter(Objects::nonNull)
                .distinct()
                .sorted(Comparator.comparing(Depot::getName))
                .toList();
        claimsKanban.setSwimlanes(depots.stream()
                .map(d -> new KanbanSwimlane(d.getCode()).withLabel(d.getName()).withColor(LANE_COLOR))
                .toList());
        fitHeight();
    }

    @Install(to = "claimsKanban", subject = "saveDelegate")
    public void onClaimSave(final RepairClaim claim) {
        save(claim);
    }

    /**
     * Перенос между дорожками в 3.1.1 остаётся на клиенте: taskUpdate уходит на сервер только
     * при смене статуса, а dragEnd несёт лишь id карточки. Чтобы доска не показывала заявку в
     * чужом депо, после любого переноса карточка заново отправляется с сервера. Если статус
     * тоже сменился, следом придёт taskUpdate и сохранение.
     */
    private void onDragEnd(final KanbanDragEndEvent<RepairClaim> event) {
        RepairClaim claim = event.getItem();
        if (claim != null) {
            refreshCard(claim.getId());
        }
    }

    private void onTaskClick(final KanbanTaskClickEvent<RepairClaim> event) {
        RepairClaim claim = event.getItem();
        if (claim == null) {
            return;
        }
        dialogWindows.detail(this, RepairClaim.class)
                .editEntity(claim)
                .withAfterCloseListener(e -> {
                    if (e.closedWith(StandardOutcome.SAVE)) {
                        claimsDl.load();
                    }
                })
                .open();
    }

    private void save(RepairClaim claim) {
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

    /**
     * Kanban делит свою высоту между дорожками поровну: при height="100%" и десяти депо на
     * дорожку остаётся пара десятков пикселей и карточек не видно. Высота доски - по числу
     * дорожек, прокрутку даёт scroller вокруг неё.
     */
    private void fitHeight() {
        int lanes = Math.max(1, claimsKanban.getSwimlanes().size());
        claimsKanban.setHeight((LANE_HEIGHT_PX * lanes + 60) + "px");
    }
}
