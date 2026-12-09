package com.company.wagonrepair.entity;

import io.jmix.core.DeletePolicy;
import io.jmix.core.entity.annotation.JmixGeneratedValue;
import io.jmix.core.entity.annotation.OnDeleteInverse;
import io.jmix.core.metamodel.annotation.DependsOnProperties;
import io.jmix.core.metamodel.annotation.InstanceName;
import io.jmix.core.metamodel.annotation.JmixEntity;
import io.jmix.core.metamodel.annotation.JmixProperty;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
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

    /**
     * Дорожка карточки на доске заявок - код депо. Свойство заявки, а не путь depot.code: Kanban
     * разрешает перенос карточек, только если свойство дорожки можно менять по правам, а у
     * сотрудника депо и дирекции на Depot есть только просмотр. Код, а не id или название:
     * клиент Kanban подставляет ключ дорожки в CSS-селектор без кавычек.
     */
    @JmixProperty
    @DependsOnProperties({"depot"})
    public String getBoardLane() {
        return depot == null ? null : depot.getCode();
    }

    /**
     * Метки карточки на доске: вагон, станция отцепки, дата отцепки.
     */
    @JmixProperty
    @DependsOnProperties({"wagon", "detachmentStation", "detachmentDate"})
    public String getBoardTags() {
        StringBuilder sb = new StringBuilder();
        if (wagon != null && wagon.getNumber() != null) {
            sb.append("вагон ").append(wagon.getNumber());
        }
        if (detachmentStation != null && detachmentStation.getName() != null) {
            sb.append(sb.isEmpty() ? "" : ",").append(detachmentStation.getName());
        }
        if (detachmentDate != null) {
            sb.append(sb.isEmpty() ? "" : ",")
                    .append("отцеплен ").append(detachmentDate.format(DateTimeFormatter.ofPattern("dd.MM")));
        }
        return sb.isEmpty() ? null : sb.toString();
    }

    /**
     * Цвет карточки на доске - сколько дней вагон ждёт с отцепки. Только для открытых заявок
     * (новая, принята): до 2 дней - зелёный, 3-6 - оранжевый, от 7 - красный.
     */
    @JmixProperty
    @DependsOnProperties({"status", "detachmentDate"})
    public String getBoardColor() {
        RepairClaimStatus st = getStatus();
        if (detachmentDate == null || (st != RepairClaimStatus.NEW && st != RepairClaimStatus.ACCEPTED)) {
            return null;
        }
        long days = ChronoUnit.DAYS.between(detachmentDate, LocalDate.now());
        if (days <= 2) {
            return "#2e7d32";
        }
        return days <= 6 ? "#ef6c00" : "#c62828";
    }
}
