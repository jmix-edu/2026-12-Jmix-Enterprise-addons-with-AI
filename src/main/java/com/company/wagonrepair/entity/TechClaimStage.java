package com.company.wagonrepair.entity;

import io.jmix.core.metamodel.datatype.EnumClass;
import org.jspecify.annotations.Nullable;

public enum TechClaimStage implements EnumClass<String> {

    PREPARATION("PREPARATION"),
    APPROVAL("APPROVAL"),
    SENT("SENT"),
    REVIEW("REVIEW"),
    SATISFIED("SATISFIED"),
    REJECTED("REJECTED");

    private final String id;

    TechClaimStage(final String id) {
        this.id = id;
    }

    @Override
    public String getId() {
        return id;
    }

    @Nullable
    public static TechClaimStage fromId(final String id) {
        for (TechClaimStage value : TechClaimStage.values()) {
            if (value.getId().equals(id)) {
                return value;
            }
        }
        return null;
    }
}
