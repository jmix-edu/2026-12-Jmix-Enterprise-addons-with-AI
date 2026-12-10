package com.company.wagonrepair.service;

import com.company.wagonrepair.entity.Depot;
import com.company.wagonrepair.entity.RepairClaim;
import com.company.wagonrepair.entity.RepairClaimStatus;
import io.jmix.core.DataManager;
import io.jmix.core.FetchPlan;
import io.jmix.core.Id;
import io.jmix.core.Messages;
import io.jmix.core.Metadata;
import io.jmix.core.metamodel.model.MetaClass;
import io.jmix.security.constraint.PolicyStore;
import io.jmix.security.constraint.SecureOperations;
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
    private final Metadata metadata;
    private final SecureOperations secureOperations;
    private final PolicyStore policyStore;

    public RepairClaimRedirectService(DataManager dataManager, Messages messages, Metadata metadata,
                                      SecureOperations secureOperations, PolicyStore policyStore) {
        this.dataManager = dataManager;
        this.messages = messages;
        this.metadata = metadata;
        this.secureOperations = secureOperations;
        this.policyStore = policyStore;
    }

    /**
     * Может ли текущий пользователь менять депо у заявки. Доска и карта по этому решают,
     * включать ли перетаскивание: у дирекции заявки только на чтение.
     */
    public boolean canRedirect() {
        MetaClass metaClass = metadata.getClass(RepairClaim.class);
        return secureOperations.isEntityUpdatePermitted(metaClass, policyStore)
                && secureOperations.isEntityAttrUpdatePermitted(
                metaClass.getPropertyPath("depot"), policyStore);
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
