package com.company.wagonrepair.entity;

import io.jmix.core.DeletePolicy;
import io.jmix.core.entity.annotation.JmixGeneratedValue;
import io.jmix.core.entity.annotation.OnDelete;
import io.jmix.core.entity.annotation.OnDeleteInverse;
import io.jmix.core.metamodel.annotation.Composition;
import io.jmix.core.metamodel.annotation.InstanceName;
import io.jmix.core.metamodel.annotation.JmixEntity;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@JmixEntity
@Entity(name = "wr_TechClaim")
@Table(name = "WR_TECH_CLAIM", indexes = {
        @Index(name = "IDX_WR_TECH_CLAIM_UNQ_NUMBER", columnList = "NUMBER", unique = true),
        @Index(name = "IDX_WR_TECH_CLAIM_REPEATED_REPAIR", columnList = "REPEATED_REPAIR_ID"),
        @Index(name = "IDX_WR_TECH_CLAIM_ORIGINAL_REPAIR", columnList = "ORIGINAL_REPAIR_ID"),
        @Index(name = "IDX_WR_TECH_CLAIM_CONTRACTOR", columnList = "CONTRACTOR_ID")
})
public class TechClaim {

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
    @JoinColumn(name = "REPEATED_REPAIR_ID", nullable = false)
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Repair repeatedRepair;

    @OnDeleteInverse(DeletePolicy.DENY)
    @NotNull
    @JoinColumn(name = "ORIGINAL_REPAIR_ID", nullable = false)
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Repair originalRepair;

    @OnDeleteInverse(DeletePolicy.DENY)
    @NotNull
    @JoinColumn(name = "CONTRACTOR_ID", nullable = false)
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Contractor contractor;

    @Column(name = "AMOUNT", precision = 19, scale = 2)
    private BigDecimal amount;

    @NotNull
    @Column(name = "STAGE", nullable = false, length = 50)
    private String stage = TechClaimStage.PREPARATION.getId();

    @Column(name = "STAGE_DEADLINE")
    private LocalDate stageDeadline;

    @Lob
    @Column(name = "DESCRIPTION")
    private String description;

    @OnDelete(DeletePolicy.CASCADE)
    @Composition
    @OneToMany(mappedBy = "techClaim")
    private List<TechClaimFile> files;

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

    public Repair getRepeatedRepair() {
        return repeatedRepair;
    }

    public void setRepeatedRepair(final Repair repeatedRepair) {
        this.repeatedRepair = repeatedRepair;
    }

    public Repair getOriginalRepair() {
        return originalRepair;
    }

    public void setOriginalRepair(final Repair originalRepair) {
        this.originalRepair = originalRepair;
    }

    public Contractor getContractor() {
        return contractor;
    }

    public void setContractor(final Contractor contractor) {
        this.contractor = contractor;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(final BigDecimal amount) {
        this.amount = amount;
    }

    public TechClaimStage getStage() {
        return stage == null ? null : TechClaimStage.fromId(stage);
    }

    public void setStage(final TechClaimStage stage) {
        this.stage = stage == null ? null : stage.getId();
    }

    public LocalDate getStageDeadline() {
        return stageDeadline;
    }

    public void setStageDeadline(final LocalDate stageDeadline) {
        this.stageDeadline = stageDeadline;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(final String description) {
        this.description = description;
    }

    public List<TechClaimFile> getFiles() {
        return files;
    }

    public void setFiles(final List<TechClaimFile> files) {
        this.files = files;
    }
}
