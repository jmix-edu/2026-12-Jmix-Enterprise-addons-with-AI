package com.company.wagonrepair.view.techclaim;

import com.company.wagonrepair.entity.TechClaim;
import com.company.wagonrepair.view.main.MainView;
import com.vaadin.flow.router.Route;
import io.jmix.flowui.view.*;

@Route(value = "techClaims/:id", layout = MainView.class)
@ViewController(id = "wr_TechClaim.detail")
@ViewDescriptor(path = "tech-claim-detail-view.xml")
@EditedEntityContainer("techClaimDc")
public class TechClaimDetailView extends StandardDetailView<TechClaim> {
}
