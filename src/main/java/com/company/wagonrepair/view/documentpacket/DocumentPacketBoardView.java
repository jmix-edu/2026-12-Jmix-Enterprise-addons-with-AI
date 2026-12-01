package com.company.wagonrepair.view.documentpacket;

import com.company.wagonrepair.view.main.MainView;
import com.vaadin.flow.router.Route;
import io.jmix.flowui.view.StandardView;
import io.jmix.flowui.view.ViewController;
import io.jmix.flowui.view.ViewDescriptor;

/**
 * Доска пакетов документов: только просмотр, статусы приходят из внешней системы.
 */
@Route(value = "documentPackets/board", layout = MainView.class)
@ViewController(id = "wr_DocumentPacket.board")
@ViewDescriptor(path = "document-packet-board-view.xml")
public class DocumentPacketBoardView extends StandardView {
}
