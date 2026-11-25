package com.company.wagonrepair.view.wagon;

import com.company.wagonrepair.entity.Wagon;
import com.company.wagonrepair.view.main.MainView;
import com.vaadin.flow.router.Route;
import io.jmix.flowui.view.*;

@Route(value = "wagons/:id", layout = MainView.class)
@ViewController(id = "wr_Wagon.detail")
@ViewDescriptor(path = "wagon-detail-view.xml")
@EditedEntityContainer("wagonDc")
public class WagonDetailView extends StandardDetailView<Wagon> {
}
