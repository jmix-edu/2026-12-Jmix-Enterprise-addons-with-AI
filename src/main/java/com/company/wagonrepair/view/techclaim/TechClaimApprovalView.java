package com.company.wagonrepair.view.techclaim;

import com.company.wagonrepair.entity.TechClaim;
import com.vaadin.flow.component.ClickEvent;
import io.jmix.bpmflowui.processform.ProcessFormContext;
import io.jmix.bpmflowui.processform.annotation.Outcome;
import io.jmix.bpmflowui.processform.annotation.ProcessForm;
import io.jmix.bpmflowui.processform.annotation.ProcessVariable;
import io.jmix.core.DataManager;
import io.jmix.core.FetchPlan;
import io.jmix.core.FetchPlans;
import io.jmix.flowui.kit.component.button.JmixButton;
import io.jmix.flowui.model.InstanceContainer;
import io.jmix.flowui.view.*;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Форма задачи «Согласовать претензию»: дирекция видит претензию только для
 * чтения и выбирает один из двух исходов процесса.
 */
@ViewController(id = "wr_TechClaim.approval")
@ViewDescriptor(path = "tech-claim-approval-view.xml")
@ProcessForm(outcomes = {@Outcome(id = "approve"), @Outcome(id = "return")})
public class TechClaimApprovalView extends StandardView {

    @ProcessVariable
    private TechClaim techClaim;

    @Autowired
    private DataManager dataManager;

    @Autowired
    private FetchPlans fetchPlans;

    @Autowired
    private ProcessFormContext processFormContext;

    @ViewComponent
    private InstanceContainer<TechClaim> techClaimDc;

    @Subscribe
    public void onBeforeShow(final BeforeShowEvent event) {
        if (techClaim == null || techClaim.getId() == null) {
            return;
        }
        FetchPlan fetchPlan = fetchPlans.builder(TechClaim.class)
                .addFetchPlan(FetchPlan.BASE)
                .add("contractor")
                .build();
        TechClaim loaded = dataManager.load(TechClaim.class)
                .id(techClaim.getId())
                .fetchPlan(fetchPlan)
                .one();
        techClaimDc.setItem(loaded);
    }

    @Subscribe("approveBtn")
    public void onApproveBtnClick(final ClickEvent<JmixButton> event) {
        processFormContext.taskCompletion()
                .withOutcome("approve")
                .complete();
        closeWithDefaultAction();
    }

    @Subscribe("returnBtn")
    public void onReturnBtnClick(final ClickEvent<JmixButton> event) {
        processFormContext.taskCompletion()
                .withOutcome("return")
                .complete();
        closeWithDefaultAction();
    }
}
