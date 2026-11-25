package com.company.wagonrepair.view.repairclaim;

import com.company.wagonrepair.entity.RepairClaim;
import com.company.wagonrepair.view.main.MainView;
import com.vaadin.flow.router.Route;
import io.jmix.flowui.view.*;


@Route(value = "repairClaims", layout = MainView.class)
@ViewController(id = "wr_RepairClaim.list")
@ViewDescriptor(path = "repair-claim-list-view.xml")
@LookupComponent("repairClaimsDataGrid")
@DialogMode(width = "64em")
public class RepairClaimListView extends StandardListView<RepairClaim> {
}
