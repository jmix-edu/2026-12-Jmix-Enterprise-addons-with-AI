package com.company.wagonrepair.view.repair;

import com.company.wagonrepair.entity.Repair;
import com.company.wagonrepair.view.main.MainView;
import com.vaadin.flow.router.Route;
import io.jmix.flowui.view.*;

@Route(value = "repairs/:id", layout = MainView.class)
@ViewController(id = "wr_Repair.detail")
@ViewDescriptor(path = "repair-detail-view.xml")
@EditedEntityContainer("repairDc")
public class RepairDetailView extends StandardDetailView<Repair> {
}
