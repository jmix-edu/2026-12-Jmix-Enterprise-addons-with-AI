package com.company.wagonrepair.view.contractor;

import com.company.wagonrepair.entity.Contractor;
import com.company.wagonrepair.view.main.MainView;
import com.vaadin.flow.router.Route;
import io.jmix.flowui.view.*;

@Route(value = "contractors/:id", layout = MainView.class)
@ViewController(id = "wr_Contractor.detail")
@ViewDescriptor(path = "contractor-detail-view.xml")
@EditedEntityContainer("contractorDc")
public class ContractorDetailView extends StandardDetailView<Contractor> {
}
