package com.company.wagonrepair.view.contract;

import com.company.wagonrepair.entity.Contract;
import com.company.wagonrepair.view.main.MainView;
import com.vaadin.flow.router.Route;
import io.jmix.flowui.view.*;

@Route(value = "contracts/:id", layout = MainView.class)
@ViewController(id = "wr_Contract.detail")
@ViewDescriptor(path = "contract-detail-view.xml")
@EditedEntityContainer("contractDc")
public class ContractDetailView extends StandardDetailView<Contract> {
}
