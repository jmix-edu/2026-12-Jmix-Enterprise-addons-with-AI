package com.company.wagonrepair.view.runcalculation;

import com.company.wagonrepair.entity.RunCalculation;
import com.company.wagonrepair.view.main.MainView;
import com.vaadin.flow.router.Route;
import io.jmix.flowui.view.*;

/**
 * Новая пара станций; километры посчитает RunCalculationService при сохранении.
 */
@Route(value = "runCalculations/:id", layout = MainView.class)
@ViewController(id = "wr_RunCalculation.detail")
@ViewDescriptor(path = "run-calculation-detail-view.xml")
@EditedEntityContainer("runCalculationDc")
@DialogMode(width = "40em")
public class RunCalculationDetailView extends StandardDetailView<RunCalculation> {
}
