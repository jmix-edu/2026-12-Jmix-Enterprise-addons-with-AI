package com.company.wagonrepair.documentpacket;

import com.company.wagonrepair.WagonRepairApplication;
import com.company.wagonrepair.entity.DocumentPacket;
import com.company.wagonrepair.entity.PacketStatus;
import com.company.wagonrepair.view.documentpacket.DocumentPacketBoardView;
import io.jmix.core.DataManager;
import io.jmix.flowui.model.CollectionContainer;
import io.jmix.flowui.view.ViewControllerUtils;
import io.jmix.kanbanflowui.component.Kanban;
import io.jmix.kanbanflowui.kit.component.KanbanColumn;
import io.jmix.tabbedmode.ViewBuilders;
import io.jmix.tabbedmode.testassist.TabbedModeTestAssistConfiguration;
import io.jmix.tabbedmode.testassist.UiTest;
import io.jmix.tabbedmode.testassist.UiTestUtils;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Доска пакетов: экран открывается с данными, колонки - константы PacketStatus,
 * карточки не перетаскиваются и изменения не сохраняются.
 */
@UiTest
@SpringBootTest(classes = {WagonRepairApplication.class, TabbedModeTestAssistConfiguration.class})
@ActiveProfiles("test")
public class DocumentPacketBoardTest {

    @Autowired
    DataManager dataManager;

    @Autowired
    ViewBuilders viewBuilders;

    @Test
    void boardOpensWithPackets() {
        DocumentPacketBoardView view = openBoard();

        Kanban<DocumentPacket> kanban = UiTestUtils.getComponent(view, "packetsKanban");
        assertThat(kanban).isNotNull();
        assertThat(kanban.isDragAllowed()).isFalse();
        assertThat(kanban.isDropAllowed()).isFalse();

        CollectionContainer<DocumentPacket> packetsDc = packetsDc(view);
        assertThat(packetsDc.getItems()).isNotEmpty();

        List<String> expectedColumns = Arrays.stream(PacketStatus.values())
                .map(PacketStatus::getId)
                .toList();
        List<String> actualColumns = kanban.getColumns().stream()
                .map(KanbanColumn::getDataField)
                .toList();
        assertThat(actualColumns).containsExactlyElementsOf(expectedColumns);
    }

    @Test
    void statusChangeIsNotPersisted() {
        DocumentPacketBoardView view = openBoard();

        CollectionContainer<DocumentPacket> packetsDc = packetsDc(view);
        DocumentPacket packet = packetsDc.getItems().getFirst();
        UUID packetId = packet.getId();
        PacketStatus originalStatus = packet.getStatus();
        PacketStatus otherStatus = originalStatus == PacketStatus.CREATED
                ? PacketStatus.SENT
                : PacketStatus.CREATED;

        packet.setStatus(otherStatus);

        // data readOnly="true" -> no-op DataContext: save() только пишет в лог
        ViewControllerUtils.getViewData(view).getDataContext().save();

        String storedStatus = dataManager.loadValue(
                        "select p.status from wr_DocumentPacket p where p.id = :id", String.class)
                .parameter("id", packetId)
                .one();
        assertThat(storedStatus).isEqualTo(originalStatus.getId());
    }

    private DocumentPacketBoardView openBoard() {
        viewBuilders.view(UiTestUtils.getCurrentView(), DocumentPacketBoardView.class).open();
        return UiTestUtils.getCurrentView();
    }

    @SuppressWarnings("unchecked")
    private CollectionContainer<DocumentPacket> packetsDc(DocumentPacketBoardView view) {
        return (CollectionContainer<DocumentPacket>) ViewControllerUtils.getViewData(view).getContainer("packetsDc");
    }
}
