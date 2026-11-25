package com.company.wagonrepair.entity;

import io.jmix.core.metamodel.datatype.EnumClass;
import org.jspecify.annotations.Nullable;

public enum RepairClaimStatus implements EnumClass<String> {

    NEW("NEW"),
    ACCEPTED("ACCEPTED"),
    IN_WORK("IN_WORK"),
    DONE("DONE"),
    REJECTED("REJECTED");

    private final String id;

    RepairClaimStatus(final String id) {
        this.id = id;
    }

    @Override
    public String getId() {
        return id;
    }

    @Nullable
    public static RepairClaimStatus fromId(final String id) {
        for (RepairClaimStatus value : RepairClaimStatus.values()) {
            if (value.getId().equals(id)) {
                return value;
            }
        }
        return null;
    }
}
