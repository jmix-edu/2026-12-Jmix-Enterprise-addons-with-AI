package com.company.wagonrepair.view.techclaim;

import com.company.wagonrepair.entity.TechClaim;
import com.company.wagonrepair.view.main.MainView;
import com.vaadin.flow.router.Route;
import io.jmix.flowui.view.*;


@Route(value = "techClaims", layout = MainView.class)
@ViewController(id = "wr_TechClaim.list")
@ViewDescriptor(path = "tech-claim-list-view.xml")
@LookupComponent("techClaimsDataGrid")
@DialogMode(width = "64em")
public class TechClaimListView extends StandardListView<TechClaim> {
}
