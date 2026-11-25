package com.company.wagonrepair.entity;

import io.jmix.core.DeletePolicy;
import io.jmix.core.entity.annotation.JmixGeneratedValue;
import io.jmix.core.entity.annotation.OnDeleteInverse;
import io.jmix.core.metamodel.annotation.InstanceName;
import io.jmix.core.metamodel.annotation.JmixEntity;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.UUID;

@JmixEntity
@Entity(name = "wr_RepairClaim")
@Table(name = "WR_REPAIR_CLAIM", indexes = {
        @Index(name = "IDX_WR_REPAIR_CLAIM_UNQ_NUMBER", columnList = "NUMBER", unique = true),
        @Index(name = "IDX_WR_REPAIR_CLAIM_WAGON", columnList = "WAGON_ID"),
        @Index(name = "IDX_WR_REPAIR_CLAIM_DETACHMENT_STATION", columnList = "DETACHMENT_STATION_ID"),
        @Index(name = "IDX_WR_REPAIR_CLAIM_DEPOT", columnList = "DEPOT_ID"),
        @Index(name = "IDX_WR_REPAIR_CLAIM_PREVIOUS_REPAIR", columnList = "PREVIOUS_REPAIR_ID")
})
public class RepairClaim {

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
    @JoinColumn(name = "DETACHMENT_STATION_ID", nullable = false)
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Station detachmentStation;

    @NotNull
    @Column(name = "DETACHMENT_DATE", nullable = false)
    private LocalDate detachmentDate;

    @OnDeleteInverse(DeletePolicy.DENY)
    @NotNull
    @JoinColumn(name = "DEPOT_ID", nullable = false)
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Depot depot;

    @Column(name = "GUARANTEE")
    private Boolean guarantee;

    @OnDeleteInverse(DeletePolicy.DENY)
    @JoinColumn(name = "PREVIOUS_REPAIR_ID")
    @ManyToOne(fetch = FetchType.LAZY)
    private Repair previousRepair;

    @NotNull
    @Column(name = "STATUS", nullable = false, length = 50)
    private String status = RepairClaimStatus.NEW.getId();

    @Lob
    @Column(name = "COMMENT")
    private String comment;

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

    public Station getDetachmentStation() {
        return detachmentStation;
    }

    public void setDetachmentStation(final Station detachmentStation) {
        this.detachmentStation = detachmentStation;
    }

    public LocalDate getDetachmentDate() {
        return detachmentDate;
    }

    public void setDetachmentDate(final LocalDate detachmentDate) {
        this.detachmentDate = detachmentDate;
    }

    public Depot getDepot() {
        return depot;
    }

    public void setDepot(final Depot depot) {
        this.depot = depot;
    }

    public Boolean getGuarantee() {
        return guarantee;
    }

    public void setGuarantee(final Boolean guarantee) {
        this.guarantee = guarantee;
    }

    public Repair getPreviousRepair() {
        return previousRepair;
    }

    public void setPreviousRepair(final Repair previousRepair) {
        this.previousRepair = previousRepair;
    }

    public RepairClaimStatus getStatus() {
        return status == null ? null : RepairClaimStatus.fromId(status);
    }

    public void setStatus(final RepairClaimStatus status) {
        this.status = status == null ? null : status.getId();
    }

    public String getComment() {
        return comment;
    }

    public void setComment(final String comment) {
        this.comment = comment;
    }
}
