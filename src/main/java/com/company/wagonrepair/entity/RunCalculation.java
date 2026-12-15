package com.company.wagonrepair.entity;

import io.jmix.core.entity.annotation.JmixGeneratedValue;
import io.jmix.core.metamodel.annotation.DependsOnProperties;
import io.jmix.core.metamodel.annotation.InstanceName;
import io.jmix.core.metamodel.annotation.JmixEntity;
import io.jmix.core.metamodel.annotation.JmixProperty;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import org.jspecify.annotations.Nullable;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Расчёт прогона: пара станций, километры по пути и по прямой. Километры пересчитывает
 * RunCalculationService при сохранении; линию пути не храним - в ней тысячи точек,
 * а пересчёт занимает доли секунды.
 */
@JmixEntity
@Entity(name = "wr_RunCalculation")
@Table(name = "WR_RUN_CALCULATION", indexes = {
        @Index(name = "IDX_WR_RUN_CALCULATION_FROM_STATION", columnList = "FROM_STATION_ID"),
        @Index(name = "IDX_WR_RUN_CALCULATION_TO_STATION", columnList = "TO_STATION_ID")
})
public class RunCalculation {

    @Id
    @Column(name = "ID", nullable = false)
    @JmixGeneratedValue
    private UUID id;

    @Version
    @Column(name = "VERSION", nullable = false)
    private Integer version;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "FROM_STATION_ID", nullable = false)
    private Station fromStation;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "TO_STATION_ID", nullable = false)
    private Station toStation;

    @Column(name = "RAIL_KM")
    private Double railKm;

    @Column(name = "STRAIGHT_KM")
    private Double straightKm;

    @Column(name = "CALCULATED_AT")
    private OffsetDateTime calculatedAt;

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

    public Station getFromStation() {
        return fromStation;
    }

    public void setFromStation(final Station fromStation) {
        this.fromStation = fromStation;
    }

    public Station getToStation() {
        return toStation;
    }

    public void setToStation(final Station toStation) {
        this.toStation = toStation;
    }

    public Double getRailKm() {
        return railKm;
    }

    public void setRailKm(final Double railKm) {
        this.railKm = railKm;
    }

    public Double getStraightKm() {
        return straightKm;
    }

    public void setStraightKm(final Double straightKm) {
        this.straightKm = straightKm;
    }

    public OffsetDateTime getCalculatedAt() {
        return calculatedAt;
    }

    public void setCalculatedAt(final OffsetDateTime calculatedAt) {
        this.calculatedAt = calculatedAt;
    }

    /**
     * Во сколько раз путь по рельсам длиннее прямой (коэффициент непрямолинейности).
     */
    @JmixProperty
    @DependsOnProperties({"railKm", "straightKm"})
    public @Nullable Double getDetourRatio() {
        if (railKm == null || straightKm == null || straightKm == 0) {
            return null;
        }
        return railKm / straightKm;
    }

    @InstanceName
    @DependsOnProperties({"fromStation", "toStation"})
    public String getCaption() {
        return (fromStation == null ? "?" : fromStation.getName())
                + " → " + (toStation == null ? "?" : toStation.getName());
    }
}
