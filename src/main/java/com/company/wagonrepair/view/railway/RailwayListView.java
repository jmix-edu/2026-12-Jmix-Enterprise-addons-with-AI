package com.company.wagonrepair.view.railway;

import com.company.wagonrepair.entity.Railway;
import com.company.wagonrepair.view.main.MainView;
import com.vaadin.flow.router.Route;
import io.jmix.flowui.view.*;


@Route(value = "railways", layout = MainView.class)
@ViewController(id = "wr_Railway.list")
@ViewDescriptor(path = "railway-list-view.xml")
@LookupComponent("railwaysDataGrid")
@DialogMode(width = "64em")
public class RailwayListView extends StandardListView<Railway> {
}
