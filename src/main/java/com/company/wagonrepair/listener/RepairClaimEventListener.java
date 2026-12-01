package com.company.wagonrepair.listener;

import com.company.wagonrepair.entity.RepairClaim;
import com.company.wagonrepair.entity.RepairClaimStatus;
import com.company.wagonrepair.exception.IllegalClaimStatusTransitionException;
import com.company.wagonrepair.service.RepairClaimStatusRules;
import io.jmix.core.DataManager;
import io.jmix.core.Messages;
import io.jmix.core.event.EntityChangedEvent;
import org.jspecify.annotations.Nullable;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Не даёт сохранить заявку с недопустимым переходом статуса. Слушатель
 * срабатывает до коммита транзакции, поэтому исключение откатывает сохранение.
 */
@Component
public class RepairClaimEventListener {

    private static final String ENTITY_GROUP = "com.company.wagonrepair.entity";
    private static final String TRANSITION_KEY = "RepairClaim.status.transition";

    private final DataManager dataManager;
    private final Messages messages;

    public RepairClaimEventListener(DataManager dataManager, Messages messages) {
        this.dataManager = dataManager;
        this.messages = messages;
    }

    @EventListener
    public void onRepairClaimChanged(EntityChangedEvent<RepairClaim> event) {
        if (event.getType() != EntityChangedEvent.Type.UPDATED
                || !event.getChanges().isChanged("status")) {
            return;
        }

        RepairClaimStatus from = toStatus(event.getChanges().getOldValue("status"));
        RepairClaimStatus to = dataManager.load(event.getEntityId()).one().getStatus();

        if (!RepairClaimStatusRules.isAllowed(from, to)) {
            throw new IllegalClaimStatusTransitionException(
                    messages.formatMessage(ENTITY_GROUP, TRANSITION_KEY, caption(from), caption(to)));
        }
    }

    @Nullable
    private RepairClaimStatus toStatus(@Nullable Object oldValue) {
        if (oldValue == null) {
            return null;
        }
        if (oldValue instanceof RepairClaimStatus status) {
            return status;
        }
        return RepairClaimStatus.fromId(oldValue.toString());
    }

    private String caption(@Nullable RepairClaimStatus status) {
        return status == null ? "—" : messages.getMessage(status);
    }
}
