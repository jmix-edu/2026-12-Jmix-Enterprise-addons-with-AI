package com.company.wagonrepair.view.documentpacket;

import com.company.wagonrepair.entity.DocumentPacket;
import com.company.wagonrepair.view.main.MainView;
import com.vaadin.flow.router.Route;
import io.jmix.flowui.view.*;

@Route(value = "documentPackets/:id", layout = MainView.class)
@ViewController(id = "wr_DocumentPacket.detail")
@ViewDescriptor(path = "document-packet-detail-view.xml")
@EditedEntityContainer("documentPacketDc")
public class DocumentPacketDetailView extends StandardDetailView<DocumentPacket> {
}
