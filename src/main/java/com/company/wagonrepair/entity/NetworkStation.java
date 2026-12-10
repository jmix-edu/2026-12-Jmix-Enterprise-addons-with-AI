package com.company.wagonrepair.entity;

import io.jmix.core.entity.annotation.JmixGeneratedValue;
import io.jmix.core.metamodel.annotation.DependsOnProperties;
import io.jmix.core.metamodel.annotation.InstanceName;
import io.jmix.core.metamodel.annotation.JmixEntity;
import io.jmix.core.metamodel.annotation.JmixProperty;
import io.jmix.maps.utils.GeometryUtils;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import org.locationtech.jts.geom.Point;

import java.util.UUID;

/**
 * Станция сети РЖД из справочника: код ЕСР, дорога, операции, координаты из OpenStreetMap.
 * Отдельно от wr_Station: тысячи записей не должны попадать в выбор станции отцепки.
 */
@JmixEntity
@Entity(name = "wr_NetworkStation")
@Table(name = "WR_NETWORK_STATION", indexes = {
        @Index(name = "IDX_WR_NETWORK_STATION_UNQ_CODE", columnList = "CODE", unique = true)
})
public class NetworkStation {

    @Id
    @Column(name = "ID", nullable = false)
    @JmixGeneratedValue
    private UUID id;

    @NotNull
    @Column(name = "CODE", nullable = false, length = 6)
    private String code;

    @InstanceName
    @NotNull
    @Column(name = "NAME", nullable = false)
    private String name;

    @Column(name = "RAILROAD", length = 100)
    private String railroad;

    @Column(name = "OPERATIONS")
    private String operations;

    @Column(name = "LATITUDE")
    private Double latitude;

    @Column(name = "LONGITUDE")
    private Double longitude;

    public UUID getId() {
        return id;
    }

    public void setId(final UUID id) {
        this.id = id;
    }

    public String getCode() {
        return code;
    }

    public void setCode(final String code) {
        this.code = code;
    }

    public String getName() {
        return name;
    }

    public void setName(final String name) {
        this.name = name;
    }

    public String getRailroad() {
        return railroad;
    }

    public void setRailroad(final String railroad) {
        this.railroad = railroad;
    }

    public String getOperations() {
        return operations;
    }

    public void setOperations(final String operations) {
        this.operations = operations;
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
     * Точка для карты: долгота - X, широта - Y. Без координат - null.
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
