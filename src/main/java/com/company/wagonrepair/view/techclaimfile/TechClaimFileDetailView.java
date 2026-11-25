package com.company.wagonrepair.view.techclaimfile;

import com.company.wagonrepair.entity.TechClaimFile;
import com.company.wagonrepair.view.main.MainView;
import com.vaadin.flow.router.Route;
import io.jmix.flowui.view.*;

@Route(value = "techClaimFiles/:id", layout = MainView.class)
@ViewController(id = "wr_TechClaimFile.detail")
@ViewDescriptor(path = "tech-claim-file-detail-view.xml")
@EditedEntityContainer("techClaimFileDc")
public class TechClaimFileDetailView extends StandardDetailView<TechClaimFile> {
}
