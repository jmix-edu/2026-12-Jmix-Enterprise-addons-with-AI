package com.company.wagonrepair.view.station;

import com.company.wagonrepair.entity.Station;
import com.company.wagonrepair.view.main.MainView;
import com.vaadin.flow.router.Route;
import io.jmix.flowui.view.*;

@Route(value = "stations/:id", layout = MainView.class)
@ViewController(id = "wr_Station.detail")
@ViewDescriptor(path = "station-detail-view.xml")
@EditedEntityContainer("stationDc")
public class StationDetailView extends StandardDetailView<Station> {
}
