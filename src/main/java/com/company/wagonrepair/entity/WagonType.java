package com.company.wagonrepair.entity;

import io.jmix.core.metamodel.datatype.EnumClass;
import org.jspecify.annotations.Nullable;

public enum WagonType implements EnumClass<String> {

    GONDOLA("GONDOLA"),
    TANK("TANK"),
    BOXCAR("BOXCAR"),
    FLATCAR("FLATCAR"),
    HOPPER("HOPPER");

    private final String id;

    WagonType(final String id) {
        this.id = id;
    }

    @Override
    public String getId() {
        return id;
    }

    @Nullable
    public static WagonType fromId(final String id) {
        for (WagonType value : WagonType.values()) {
            if (value.getId().equals(id)) {
                return value;
            }
        }
        return null;
    }
}
