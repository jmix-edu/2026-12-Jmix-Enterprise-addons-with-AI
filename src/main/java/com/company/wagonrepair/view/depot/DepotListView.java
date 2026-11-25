package com.company.wagonrepair.view.depot;

import com.company.wagonrepair.entity.Depot;
import com.company.wagonrepair.view.main.MainView;
import com.vaadin.flow.router.Route;
import io.jmix.flowui.view.*;


@Route(value = "depots", layout = MainView.class)
@ViewController(id = "wr_Depot.list")
@ViewDescriptor(path = "depot-list-view.xml")
@LookupComponent("depotsDataGrid")
@DialogMode(width = "64em")
public class DepotListView extends StandardListView<Depot> {
}
