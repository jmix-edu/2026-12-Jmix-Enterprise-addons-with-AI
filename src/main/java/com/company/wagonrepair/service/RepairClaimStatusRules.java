package com.company.wagonrepair.service;

import com.company.wagonrepair.entity.RepairClaimStatus;
import org.jspecify.annotations.Nullable;

import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Допустимые переходы статуса заявки на ремонт:
 * NEW -> ACCEPTED | REJECTED, ACCEPTED -> IN_WORK | REJECTED, IN_WORK -> DONE.
 * DONE и REJECTED — терминальные.
 */
public final class RepairClaimStatusRules {

    private static final Map<RepairClaimStatus, Set<RepairClaimStatus>> TRANSITIONS = buildTransitions();

    private RepairClaimStatusRules() {
    }

    private static Map<RepairClaimStatus, Set<RepairClaimStatus>> buildTransitions() {
        Map<RepairClaimStatus, Set<RepairClaimStatus>> map = new EnumMap<>(RepairClaimStatus.class);
        map.put(RepairClaimStatus.NEW,
                Collections.unmodifiableSet(EnumSet.of(RepairClaimStatus.ACCEPTED, RepairClaimStatus.REJECTED)));
        map.put(RepairClaimStatus.ACCEPTED,
                Collections.unmodifiableSet(EnumSet.of(RepairClaimStatus.IN_WORK, RepairClaimStatus.REJECTED)));
        map.put(RepairClaimStatus.IN_WORK,
                Collections.unmodifiableSet(EnumSet.of(RepairClaimStatus.DONE)));
        map.put(RepairClaimStatus.DONE, Collections.emptySet());
        map.put(RepairClaimStatus.REJECTED, Collections.emptySet());
        return Collections.unmodifiableMap(map);
    }

    public static boolean isAllowed(@Nullable RepairClaimStatus from, @Nullable RepairClaimStatus to) {
        if (from == null || to == null) {
            return false;
        }
        return TRANSITIONS.getOrDefault(from, Collections.emptySet()).contains(to);
    }
}
