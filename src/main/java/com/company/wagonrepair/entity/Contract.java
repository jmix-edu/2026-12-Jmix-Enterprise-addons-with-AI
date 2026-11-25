package com.company.wagonrepair.entity;

import io.jmix.core.DeletePolicy;
import io.jmix.core.FileRef;
import io.jmix.core.entity.annotation.JmixGeneratedValue;
import io.jmix.core.entity.annotation.OnDeleteInverse;
import io.jmix.core.metamodel.annotation.InstanceName;
import io.jmix.core.metamodel.annotation.JmixEntity;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.UUID;

@JmixEntity
@Entity(name = "wr_Contract")
@Table(name = "WR_CONTRACT", indexes = {
        @Index(name = "IDX_WR_CONTRACT_UNQ_NUMBER", columnList = "NUMBER", unique = true),
        @Index(name = "IDX_WR_CONTRACT_DEPOT", columnList = "DEPOT_ID")
})
public class Contract {

    @Id
    @Column(name = "ID", nullable = false)
    @JmixGeneratedValue
    private UUID id;

    @Version
    @Column(name = "VERSION", nullable = false)
    private Integer version;

    @InstanceName
    @NotNull
    @Column(name = "NUMBER", nullable = false, length = 50)
    private String number;

    @NotNull
    @Column(name = "CONTRACT_DATE", nullable = false)
    private LocalDate contractDate;

    @OnDeleteInverse(DeletePolicy.DENY)
    @NotNull
    @JoinColumn(name = "DEPOT_ID", nullable = false)
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Depot depot;

    @NotNull
    @Column(name = "REPAIR_KIND", nullable = false, length = 50)
    private String repairKind;

    @Column(name = "VALID_FROM")
    private LocalDate validFrom;

    @Column(name = "VALID_TO")
    private LocalDate validTo;

    @Column(name = "DOCUMENT", length = 1024)
    private FileRef document;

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

    public LocalDate getContractDate() {
        return contractDate;
    }

    public void setContractDate(final LocalDate contractDate) {
        this.contractDate = contractDate;
    }

    public Depot getDepot() {
        return depot;
    }

    public void setDepot(final Depot depot) {
        this.depot = depot;
    }

    public RepairKind getRepairKind() {
        return repairKind == null ? null : RepairKind.fromId(repairKind);
    }

    public void setRepairKind(final RepairKind repairKind) {
        this.repairKind = repairKind == null ? null : repairKind.getId();
    }

    public LocalDate getValidFrom() {
        return validFrom;
    }

    public void setValidFrom(final LocalDate validFrom) {
        this.validFrom = validFrom;
    }

    public LocalDate getValidTo() {
        return validTo;
    }

    public void setValidTo(final LocalDate validTo) {
        this.validTo = validTo;
    }

    public FileRef getDocument() {
        return document;
    }

    public void setDocument(final FileRef document) {
        this.document = document;
    }
}
