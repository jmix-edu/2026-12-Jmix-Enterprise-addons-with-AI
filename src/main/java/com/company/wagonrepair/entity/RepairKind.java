package com.company.wagonrepair.entity;

import io.jmix.core.metamodel.datatype.EnumClass;
import org.jspecify.annotations.Nullable;

public enum RepairKind implements EnumClass<String> {

    DEP("DEP"),
    KAP("KAP"),
    TR1("TR1"),
    TR2("TR2");

    private final String id;

    RepairKind(final String id) {
        this.id = id;
    }

    @Override
    public String getId() {
        return id;
    }

    @Nullable
    public static RepairKind fromId(final String id) {
        for (RepairKind value : RepairKind.values()) {
            if (value.getId().equals(id)) {
                return value;
            }
        }
        return null;
    }
}
