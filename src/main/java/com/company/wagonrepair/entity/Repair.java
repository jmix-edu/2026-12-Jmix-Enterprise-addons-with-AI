package com.company.wagonrepair.entity;

import com.company.wagonrepair.entity.validation.ValidRepairDates;
import io.jmix.core.DeletePolicy;
import io.jmix.core.entity.annotation.JmixGeneratedValue;
import io.jmix.core.entity.annotation.OnDeleteInverse;
import io.jmix.core.metamodel.annotation.InstanceName;
import io.jmix.core.metamodel.annotation.JmixEntity;
import io.jmix.core.validation.group.UiCrossFieldChecks;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.groups.Default;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@ValidRepairDates(groups = {Default.class, UiCrossFieldChecks.class})
@JmixEntity
@Entity(name = "wr_Repair")
@Table(name = "WR_REPAIR", indexes = {
        @Index(name = "IDX_WR_REPAIR_UNQ_NUMBER", columnList = "NUMBER", unique = true),
        @Index(name = "IDX_WR_REPAIR_WAGON", columnList = "WAGON_ID"),
        @Index(name = "IDX_WR_REPAIR_DEPOT", columnList = "DEPOT_ID"),
        @Index(name = "IDX_WR_REPAIR_REPAIR_CLAIM", columnList = "REPAIR_CLAIM_ID")
})
public class Repair {

    @Id
    @Column(name = "ID", nullable = false)
    @JmixGeneratedValue
    private UUID id;

    @Version
    @Column(name = "VERSION", nullable = false)
    private Integer version;

    @InstanceName
    @NotNull
    @Column(name = "NUMBER", nullable = false, length = 20)
    private String number;

    @OnDeleteInverse(DeletePolicy.DENY)
    @NotNull
    @JoinColumn(name = "WAGON_ID", nullable = false)
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Wagon wagon;

    @OnDeleteInverse(DeletePolicy.DENY)
    @NotNull
    @JoinColumn(name = "DEPOT_ID", nullable = false)
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Depot depot;

    @OnDeleteInverse(DeletePolicy.DENY)
    @JoinColumn(name = "REPAIR_CLAIM_ID")
    @ManyToOne(fetch = FetchType.LAZY)
    private RepairClaim repairClaim;

    @NotNull
    @Column(name = "REPAIR_KIND", nullable = false, length = 50)
    private String repairKind;

    @NotNull
    @Column(name = "START_DATE", nullable = false)
    private LocalDate startDate;

    @Column(name = "END_DATE")
    private LocalDate endDate;

    @Column(name = "COST", precision = 19, scale = 2)
    private BigDecimal cost;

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

    public Wagon getWagon() {
        return wagon;
    }

    public void setWagon(final Wagon wagon) {
        this.wagon = wagon;
    }

    public Depot getDepot() {
        return depot;
    }

    public void setDepot(final Depot depot) {
        this.depot = depot;
    }

    public RepairClaim getRepairClaim() {
        return repairClaim;
    }

    public void setRepairClaim(final RepairClaim repairClaim) {
        this.repairClaim = repairClaim;
    }

    public RepairKind getRepairKind() {
        return repairKind == null ? null : RepairKind.fromId(repairKind);
    }

    public void setRepairKind(final RepairKind repairKind) {
        this.repairKind = repairKind == null ? null : repairKind.getId();
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public void setStartDate(final LocalDate startDate) {
        this.startDate = startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public void setEndDate(final LocalDate endDate) {
        this.endDate = endDate;
    }

    public BigDecimal getCost() {
        return cost;
    }

    public void setCost(final BigDecimal cost) {
        this.cost = cost;
    }
}
