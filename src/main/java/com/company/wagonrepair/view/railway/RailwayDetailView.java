package com.company.wagonrepair.view.railway;

import com.company.wagonrepair.entity.Railway;
import com.company.wagonrepair.view.main.MainView;
import com.vaadin.flow.router.Route;
import io.jmix.flowui.view.*;

@Route(value = "railways/:id", layout = MainView.class)
@ViewController(id = "wr_Railway.detail")
@ViewDescriptor(path = "railway-detail-view.xml")
@EditedEntityContainer("railwayDc")
public class RailwayDetailView extends StandardDetailView<Railway> {
}
