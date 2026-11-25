package com.company.wagonrepair.entity;

import io.jmix.core.metamodel.datatype.EnumClass;
import org.jspecify.annotations.Nullable;

public enum PacketStatus implements EnumClass<String> {

    CREATED("CREATED"),
    SENT("SENT"),
    SIGNED("SIGNED"),
    VIOLATIONS("VIOLATIONS"),
    REJECTED("REJECTED");

    private final String id;

    PacketStatus(final String id) {
        this.id = id;
    }

    @Override
    public String getId() {
        return id;
    }

    @Nullable
    public static PacketStatus fromId(final String id) {
        for (PacketStatus value : PacketStatus.values()) {
            if (value.getId().equals(id)) {
                return value;
            }
        }
        return null;
    }
}
