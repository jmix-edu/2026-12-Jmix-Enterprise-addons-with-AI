package com.company.wagonrepair.view.depot;

import com.company.wagonrepair.entity.Depot;
import com.company.wagonrepair.view.main.MainView;
import com.vaadin.flow.router.Route;
import io.jmix.flowui.view.*;

@Route(value = "depots/:id", layout = MainView.class)
@ViewController(id = "wr_Depot.detail")
@ViewDescriptor(path = "depot-detail-view.xml")
@EditedEntityContainer("depotDc")
public class DepotDetailView extends StandardDetailView<Depot> {
}
