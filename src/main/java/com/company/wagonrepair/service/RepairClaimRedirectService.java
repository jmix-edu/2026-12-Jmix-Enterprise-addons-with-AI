package com.company.wagonrepair.service;

import com.company.wagonrepair.entity.Depot;
import com.company.wagonrepair.entity.RepairClaim;
import com.company.wagonrepair.entity.RepairClaimStatus;
import io.jmix.core.DataManager;
import io.jmix.core.FetchPlan;
import io.jmix.core.Id;
import io.jmix.core.Messages;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

/**
 * Перенаправление заявки в другое депо: общее правило для доски и карты.
 * Перенаправить можно только заявку, которую депо ещё не взяло в работу.
 */
@Service
public class RepairClaimRedirectService {

    public static final Set<RepairClaimStatus> REDIRECTABLE =
            EnumSet.of(RepairClaimStatus.NEW, RepairClaimStatus.ACCEPTED);

    private final DataManager dataManager;
    private final Messages messages;

    public RepairClaimRedirectService(DataManager dataManager, Messages messages) {
        this.dataManager = dataManager;
        this.messages = messages;
    }

    /**
     * Почему заявку нельзя перенаправить в это депо, или null, если можно.
     */
    @Nullable
    public String checkRedirect(RepairClaim claim, @Nullable Depot target) {
        if (target == null) {
            return messages.getMessage(getClass(), "noTargetDepot");
        }
        if (claim.getDepot() != null && Objects.equals(claim.getDepot().getId(), target.getId())) {
            return messages.formatMessage(getClass(), "sameDepot", target.getName());
        }
        if (!REDIRECTABLE.contains(claim.getStatus())) {
            return messages.formatMessage(getClass(), "statusNotRedirectable",
                    claim.getNumber(), messages.getMessage(claim.getStatus()));
        }
        return null;
    }

    /**
     * Перечитывает заявку, проверяет правило ещё раз (за время диалога её могли взять в работу)
     * и сохраняет новое депо. Нарушение правила - IllegalStateException с текстом для пользователя.
     */
    public RepairClaim redirect(RepairClaim claim, Depot target) {
        RepairClaim fresh = dataManager.load(Id.of(claim))
                .fetchPlan(fp -> fp.addFetchPlan(FetchPlan.BASE)
                        .add("depot", FetchPlan.BASE))
                .one();
        String reason = checkRedirect(fresh, target);
        if (reason != null) {
            throw new IllegalStateException(reason);
        }
        fresh.setDepot(target);
        return dataManager.save(fresh);
    }
}
