package com.company.wagonrepair.view.documentpacket;

import com.company.wagonrepair.entity.DocumentPacket;
import com.company.wagonrepair.view.main.MainView;
import com.vaadin.flow.router.Route;
import io.jmix.flowui.view.*;


@Route(value = "documentPackets", layout = MainView.class)
@ViewController(id = "wr_DocumentPacket.list")
@ViewDescriptor(path = "document-packet-list-view.xml")
@LookupComponent("documentPacketsDataGrid")
@DialogMode(width = "64em")
public class DocumentPacketListView extends StandardListView<DocumentPacket> {
}
