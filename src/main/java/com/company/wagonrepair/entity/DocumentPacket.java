package com.company.wagonrepair.entity;

import io.jmix.core.DeletePolicy;
import io.jmix.core.entity.annotation.JmixGeneratedValue;
import io.jmix.core.entity.annotation.OnDeleteInverse;
import io.jmix.core.metamodel.annotation.InstanceName;
import io.jmix.core.metamodel.annotation.JmixEntity;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import java.time.OffsetDateTime;
import java.util.UUID;

@JmixEntity
@Entity(name = "wr_DocumentPacket")
@Table(name = "WR_DOCUMENT_PACKET", indexes = {
        @Index(name = "IDX_WR_DOCUMENT_PACKET_UNQ_NUMBER", columnList = "NUMBER", unique = true),
        @Index(name = "IDX_WR_DOCUMENT_PACKET_REPAIR", columnList = "REPAIR_ID")
})
public class DocumentPacket {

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
    @JoinColumn(name = "REPAIR_ID", nullable = false)
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Repair repair;

    @NotNull
    @Column(name = "STATUS", nullable = false, length = 50)
    private String status = PacketStatus.CREATED.getId();

    @Column(name = "STATUS_DATE")
    private OffsetDateTime statusDate;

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

    public Repair getRepair() {
        return repair;
    }

    public void setRepair(final Repair repair) {
        this.repair = repair;
    }

    public PacketStatus getStatus() {
        return status == null ? null : PacketStatus.fromId(status);
    }

    public void setStatus(final PacketStatus status) {
        this.status = status == null ? null : status.getId();
    }

    public OffsetDateTime getStatusDate() {
        return statusDate;
    }

    public void setStatusDate(final OffsetDateTime statusDate) {
        this.statusDate = statusDate;
    }
}
