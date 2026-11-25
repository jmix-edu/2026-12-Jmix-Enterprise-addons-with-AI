package com.company.wagonrepair.view.contract;

import com.company.wagonrepair.entity.Contract;
import com.company.wagonrepair.view.main.MainView;
import com.vaadin.flow.router.Route;
import io.jmix.flowui.view.*;


@Route(value = "contracts", layout = MainView.class)
@ViewController(id = "wr_Contract.list")
@ViewDescriptor(path = "contract-list-view.xml")
@LookupComponent("contractsDataGrid")
@DialogMode(width = "64em")
public class ContractListView extends StandardListView<Contract> {
}
