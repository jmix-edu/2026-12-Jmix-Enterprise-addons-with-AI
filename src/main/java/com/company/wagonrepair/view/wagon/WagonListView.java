package com.company.wagonrepair.view.wagon;

import com.company.wagonrepair.entity.Wagon;
import com.company.wagonrepair.view.main.MainView;
import com.vaadin.flow.router.Route;
import io.jmix.flowui.view.*;


@Route(value = "wagons", layout = MainView.class)
@ViewController(id = "wr_Wagon.list")
@ViewDescriptor(path = "wagon-list-view.xml")
@LookupComponent("wagonsDataGrid")
@DialogMode(width = "64em")
public class WagonListView extends StandardListView<Wagon> {
}
