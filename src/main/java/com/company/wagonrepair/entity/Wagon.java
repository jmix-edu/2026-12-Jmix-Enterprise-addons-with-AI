package com.company.wagonrepair.entity;

import io.jmix.core.DeletePolicy;
import io.jmix.core.entity.annotation.JmixGeneratedValue;
import io.jmix.core.entity.annotation.OnDeleteInverse;
import io.jmix.core.metamodel.annotation.InstanceName;
import io.jmix.core.metamodel.annotation.JmixEntity;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

@JmixEntity
@Entity(name = "wr_Wagon")
@Table(name = "WR_WAGON", indexes = {
        @Index(name = "IDX_WR_WAGON_UNQ_NUMBER", columnList = "NUMBER", unique = true),
        @Index(name = "IDX_WR_WAGON_CURRENT_STATION", columnList = "CURRENT_STATION_ID")
})
public class Wagon {

    @Id
    @Column(name = "ID", nullable = false)
    @JmixGeneratedValue
    private UUID id;

    @Version
    @Column(name = "VERSION", nullable = false)
    private Integer version;

    @InstanceName
    @NotNull
    @Column(name = "NUMBER", nullable = false, length = 8)
    private String number;

    @NotNull
    @Column(name = "WAGON_TYPE", nullable = false, length = 50)
    private String wagonType;

    @OnDeleteInverse(DeletePolicy.DENY)
    @JoinColumn(name = "CURRENT_STATION_ID")
    @ManyToOne(fetch = FetchType.LAZY)
    private Station currentStation;

    public UUID getId() {
        return id;
    }

    public void setId(final UUID id) {
        this.id = id;
    }

    public Integer getVersion() {
        return version;
    }

    public void setVersion(final Integer version) {
        this.version = version;
    }

    public String getNumber() {
        return number;
    }

    public void setNumber(final String number) {
        this.number = number;
    }

    public WagonType getWagonType() {
        return wagonType == null ? null : WagonType.fromId(wagonType);
    }

    public void setWagonType(final WagonType wagonType) {
        this.wagonType = wagonType == null ? null : wagonType.getId();
    }

    public Station getCurrentStation() {
        return currentStation;
    }

    public void setCurrentStation(final Station currentStation) {
        this.currentStation = currentStation;
    }
}
