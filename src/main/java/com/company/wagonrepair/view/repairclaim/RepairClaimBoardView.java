package com.company.wagonrepair.view.repairclaim;

import com.company.wagonrepair.view.main.MainView;
import com.vaadin.flow.router.Route;
import io.jmix.flowui.view.StandardView;
import io.jmix.flowui.view.ViewController;
import io.jmix.flowui.view.ViewDescriptor;

@Route(value = "repairClaims/board", layout = MainView.class)
@ViewController(id = "wr_RepairClaim.board")
@ViewDescriptor(path = "repair-claim-board-view.xml")
public class RepairClaimBoardView extends StandardView {
}
