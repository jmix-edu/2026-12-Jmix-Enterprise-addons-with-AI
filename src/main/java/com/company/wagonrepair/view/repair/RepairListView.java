package com.company.wagonrepair.view.repair;

import com.company.wagonrepair.entity.Repair;
import com.company.wagonrepair.view.main.MainView;
import com.vaadin.flow.router.Route;
import io.jmix.flowui.view.*;


@Route(value = "repairs", layout = MainView.class)
@ViewController(id = "wr_Repair.list")
@ViewDescriptor(path = "repair-list-view.xml")
@LookupComponent("repairsDataGrid")
@DialogMode(width = "64em")
public class RepairListView extends StandardListView<Repair> {
}
