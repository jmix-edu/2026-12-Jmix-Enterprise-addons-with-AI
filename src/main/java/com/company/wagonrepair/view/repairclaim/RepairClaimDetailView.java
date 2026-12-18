package com.company.wagonrepair.view.repairclaim;

import com.company.wagonrepair.entity.RepairClaim;
import com.company.wagonrepair.service.WarrantyReturnService;
import com.company.wagonrepair.view.main.MainView;
import com.vaadin.flow.component.ClickEvent;
import com.vaadin.flow.router.Route;
import io.jmix.flowui.Notifications;
import io.jmix.flowui.kit.component.button.JmixButton;
import io.jmix.flowui.view.*;
import org.springframework.beans.factory.annotation.Autowired;

@Route(value = "repairClaims/:id", layout = MainView.class)
@ViewController(id = "wr_RepairClaim.detail")
@ViewDescriptor(path = "repair-claim-detail-view.xml")
@EditedEntityContainer("repairClaimDc")
public class RepairClaimDetailView extends StandardDetailView<RepairClaim> {

    @Autowired
    private WarrantyReturnService warrantyReturn;
    @Autowired
    private Notifications notifications;
    @ViewComponent
    private MessageBundle messageBundle;

    @ViewComponent
    private JmixButton startWarrantyButton;

    /**
     * Кнопка «Гарантийный возврат» видна только у гарантийной заявки. Если
     * запустить процесс нельзя, кнопка выключена, причина - в подсказке.
     */
    @Subscribe
    public void onBeforeShow(final BeforeShowEvent event) {
        RepairClaim claim = getEditedEntity();
        boolean guarantee = Boolean.TRUE.equals(claim.getGuarantee()) && claim.getNumber() != null;
        startWarrantyButton.setVisible(guarantee);
        if (!guarantee) {
            return;
        }
        String reason = warrantyReturn.whyCannotStart(claim);
        startWarrantyButton.setEnabled(reason == null);
        startWarrantyButton.setTooltipText(reason);
    }

    @Subscribe("startWarrantyButton")
    public void onStartWarrantyButtonClick(final ClickEvent<JmixButton> event) {
        RepairClaim claim = getEditedEntity();
        if (hasUnsavedChanges()) {
            closeWithSave().then(() -> start(claim));
        } else {
            start(claim);
            close(StandardOutcome.CLOSE);
        }
    }

    private void start(RepairClaim claim) {
        warrantyReturn.start(claim);
        notifications.create(messageBundle.formatMessage("warrantyStarted", claim.getNumber()))
                .withType(Notifications.Type.SUCCESS)
                .show();
    }
}
