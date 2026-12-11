package com.company.wagonrepair.entity;

import io.jmix.core.DeletePolicy;
import io.jmix.core.entity.annotation.JmixGeneratedValue;
import io.jmix.core.entity.annotation.OnDeleteInverse;
import io.jmix.core.metamodel.annotation.DependsOnProperties;
import io.jmix.core.metamodel.annotation.InstanceName;
import io.jmix.core.metamodel.annotation.JmixEntity;
import io.jmix.core.metamodel.annotation.JmixProperty;
import io.jmix.maps.utils.GeometryUtils;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import org.locationtech.jts.geom.Point;

import java.util.UUID;

@JmixEntity
@Entity(name = "wr_Station")
@Table(name = "WR_STATION", indexes = {
        @Index(name = "IDX_WR_STATION_UNQ_CODE", columnList = "CODE", unique = true),
        @Index(name = "IDX_WR_STATION_RAILWAY", columnList = "RAILWAY_ID")
})
public class Station {

    @Id
    @Column(name = "ID", nullable = false)
    @JmixGeneratedValue
    private UUID id;

    @Version
    @Column(name = "VERSION", nullable = false)
    private Integer version;

    @InstanceName
    @NotNull
    @Column(name = "NAME", nullable = false)
    private String name;

    @NotNull
    @Column(name = "CODE", nullable = false, length = 6)
    private String code;

    @OnDeleteInverse(DeletePolicy.DENY)
    @NotNull
    @JoinColumn(name = "RAILWAY_ID", nullable = false)
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Railway railway;

    @Column(name = "LATITUDE")
    private Double latitude;

    @Column(name = "LONGITUDE")
    private Double longitude;

    /**
     * Коды выполняемых операций из тарифного руководства («§ 3», «Б», «О»...), как в исходном списке.
     */
    @Column(name = "OPERATIONS", length = 100)
    private String operations;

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

    public String getOperations() {
        return operations;
    }

    public void setOperations(final String operations) {
        this.operations = operations;
    }

    public String getName() {
        return name;
    }

    public void setName(final String name) {
        this.name = name;
    }

    public String getCode() {
        return code;
    }

    public void setCode(final String code) {
        this.code = code;
    }

    public Railway getRailway() {
        return railway;
    }

    public void setRailway(final Railway railway) {
        this.railway = railway;
    }

    public Double getLatitude() {
        return latitude;
    }

    public void setLatitude(final Double latitude) {
        this.latitude = latitude;
    }

    public Double getLongitude() {
        return longitude;
    }

    public void setLongitude(final Double longitude) {
        this.longitude = longitude;
    }

    /**
     * Точка станции для карты: долгота — X, широта — Y. Без координат — null.
     */
    @JmixProperty
    @DependsOnProperties({"latitude", "longitude"})
    public Point getLocation() {
        if (latitude == null || longitude == null) {
            return null;
        }
        return GeometryUtils.createPoint(longitude, latitude);
    }
}
