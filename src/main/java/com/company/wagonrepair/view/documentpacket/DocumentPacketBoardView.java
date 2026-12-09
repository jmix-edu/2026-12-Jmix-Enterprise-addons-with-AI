package com.company.wagonrepair.view.documentpacket;

import com.company.wagonrepair.entity.Depot;
import com.company.wagonrepair.entity.DocumentPacket;
import com.company.wagonrepair.entity.PacketStatus;
import com.company.wagonrepair.view.main.MainView;
import com.vaadin.flow.router.Route;
import io.jmix.flowui.DialogWindows;
import io.jmix.flowui.model.CollectionContainer;
import io.jmix.flowui.model.CollectionLoader;
import io.jmix.flowui.view.StandardView;
import io.jmix.flowui.view.Subscribe;
import io.jmix.flowui.view.Target;
import io.jmix.flowui.view.ViewComponent;
import io.jmix.flowui.view.ViewController;
import io.jmix.flowui.view.ViewDescriptor;
import io.jmix.kanbanflowui.component.Kanban;
import io.jmix.kanbanflowui.kit.component.KanbanSwimlane;
import io.jmix.kanbanflowui.kit.component.event.KanbanTaskClickEvent;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Доска пакетов документов: только просмотр, статусы приходят из внешней системы.
 * Дорожки - депо ремонта; щелчок по карточке открывает пакет в диалоге только для чтения.
 */
@Route(value = "documentPackets/board", layout = MainView.class)
@ViewController(id = "wr_DocumentPacket.board")
@ViewDescriptor(path = "document-packet-board-view.xml")
public class DocumentPacketBoardView extends StandardView {

    private static final String LANE_COLOR = "#5b6b82";
    private static final int LANE_HEIGHT_PX = 260;
    private static final int CLOSED_DAYS = 2;

    @Autowired
    private DialogWindows dialogWindows;

    @ViewComponent
    private CollectionContainer<DocumentPacket> packetsDc;
    @ViewComponent
    private CollectionLoader<DocumentPacket> packetsDl;
    @ViewComponent
    private Kanban<DocumentPacket> packetsKanban;

    @Subscribe
    public void onInit(final InitEvent event) {
        // Незакрытые пакеты и подписанные/отклонённые за последние дни: все пакеты с дорожками
        // дают тяжёлую страницу.
        packetsDl.setParameter("activeStatuses", List.of(PacketStatus.CREATED.getId(),
                PacketStatus.SENT.getId(), PacketStatus.VIOLATIONS.getId()));
        packetsDl.setParameter("closedSince", OffsetDateTime.now().minusDays(CLOSED_DAYS));
        packetsKanban.addTaskClickListener(this::onTaskClick);
    }

    /**
     * Перенос выключен, поэтому дорожку можно привязать прямо к repair.depot.code:
     * Kanban ничего в неё не запишет. Ключ - код, а не название: клиент Kanban подставляет
     * ключ в CSS-селектор без кавычек, пробелы в названии ломают отрисовку.
     */
    /**
     * Загрузка явно, а не dataLoadCoordinator auto: у запроса параметры, которые координатор
     * не связывает ни с контейнером, ни с компонентом, и сам загрузчик он не запускает.
     */
    @Subscribe
    public void onBeforeShow(final BeforeShowEvent event) {
        packetsDl.load();
    }

    @Subscribe(id = "packetsDl", target = Target.DATA_LOADER)
    public void onPacketsDlPostLoad(final CollectionLoader.PostLoadEvent<DocumentPacket> event) {
        packetsKanban.setSwimlanes(packetsDc.getItems().stream()
                .map(p -> p.getRepair() == null ? null : p.getRepair().getDepot())
                .filter(Objects::nonNull)
                .distinct()
                .sorted(Comparator.comparing(Depot::getName))
                .map(d -> new KanbanSwimlane(d.getCode()).withLabel(d.getName()).withColor(LANE_COLOR))
                .toList());
        fitHeight();
    }

    private void onTaskClick(final KanbanTaskClickEvent<DocumentPacket> event) {
        DocumentPacket packet = event.getItem();
        if (packet == null) {
            return;
        }
        dialogWindows.detail(this, DocumentPacket.class)
                .withViewClass(DocumentPacketDetailView.class)
                .editEntity(packet)
                .withViewConfigurer(view -> view.setReadOnly(true))
                .open();
    }

    /**
     * Kanban делит свою высоту между дорожками поровну: при height="100%" и десяти депо на
     * дорожку остаётся пара десятков пикселей и карточек не видно. Высота доски - по числу
     * дорожек, прокрутку даёт scroller вокруг неё.
     */
    private void fitHeight() {
        int lanes = Math.max(1, packetsKanban.getSwimlanes().size());
        packetsKanban.setHeight((LANE_HEIGHT_PX * lanes + 60) + "px");
    }
}
