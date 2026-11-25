package com.company.wagonrepair.view.repairclaim;

import com.company.wagonrepair.entity.RepairClaim;
import com.company.wagonrepair.view.main.MainView;
import com.vaadin.flow.router.Route;
import io.jmix.flowui.view.*;

@Route(value = "repairClaims/:id", layout = MainView.class)
@ViewController(id = "wr_RepairClaim.detail")
@ViewDescriptor(path = "repair-claim-detail-view.xml")
@EditedEntityContainer("repairClaimDc")
public class RepairClaimDetailView extends StandardDetailView<RepairClaim> {
}
