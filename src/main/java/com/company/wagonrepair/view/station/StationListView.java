package com.company.wagonrepair.view.station;

import com.company.wagonrepair.entity.Station;
import com.company.wagonrepair.view.main.MainView;
import com.vaadin.flow.router.Route;
import io.jmix.flowui.view.*;


@Route(value = "stations", layout = MainView.class)
@ViewController(id = "wr_Station.list")
@ViewDescriptor(path = "station-list-view.xml")
@LookupComponent("stationsDataGrid")
@DialogMode(width = "64em")
public class StationListView extends StandardListView<Station> {
}
