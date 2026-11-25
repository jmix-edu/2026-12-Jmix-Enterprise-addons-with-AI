package com.company.wagonrepair.view.contractor;

import com.company.wagonrepair.entity.Contractor;
import com.company.wagonrepair.view.main.MainView;
import com.vaadin.flow.router.Route;
import io.jmix.flowui.view.*;


@Route(value = "contractors", layout = MainView.class)
@ViewController(id = "wr_Contractor.list")
@ViewDescriptor(path = "contractor-list-view.xml")
@LookupComponent("contractorsDataGrid")
@DialogMode(width = "64em")
public class ContractorListView extends StandardListView<Contractor> {
}
