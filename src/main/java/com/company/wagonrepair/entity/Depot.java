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
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.MultiPoint;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.Polygon;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@JmixEntity
@Entity(name = "wr_Depot")
@Table(name = "WR_DEPOT", indexes = {
        @Index(name = "IDX_WR_DEPOT_UNQ_CODE", columnList = "CODE", unique = true),
        @Index(name = "IDX_WR_DEPOT_CONTRACTOR", columnList = "CONTRACTOR_ID"),
        @Index(name = "IDX_WR_DEPOT_STATION", columnList = "STATION_ID")
})
public class Depot {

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
    @Column(name = "CODE", nullable = false, length = 10)
    private String code;

    @OnDeleteInverse(DeletePolicy.DENY)
    @NotNull
    @JoinColumn(name = "CONTRACTOR_ID", nullable = false)
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Contractor contractor;

    @OnDeleteInverse(DeletePolicy.DENY)
    @NotNull
    @JoinColumn(name = "STATION_ID", nullable = false)
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Station station;

    @Column(name = "LATITUDE")
    private Double latitude;

    @Column(name = "LONGITUDE")
    private Double longitude;

    @JoinTable(name = "WR_DEPOT_STATION_LINK",
                joinColumns = @JoinColumn(name = "DEPOT_ID", referencedColumnName = "ID"),
                inverseJoinColumns = @JoinColumn(name = "STATION_ID", referencedColumnName = "ID"))
    @ManyToMany
    private List<Station> servedStations;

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

    public Contractor getContractor() {
        return contractor;
    }

    public void setContractor(final Contractor contractor) {
        this.contractor = contractor;
    }

    public Station getStation() {
        return station;
    }

    public void setStation(final Station station) {
        this.station = station;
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

    public List<Station> getServedStations() {
        return servedStations;
    }

    public void setServedStations(final List<Station> servedStations) {
        this.servedStations = servedStations;
    }

    /**
     * Точка депо для карты: долгота — X, широта — Y. Без координат — null.
     */
    /**
     * Зона, проведённая вручную на карте. Хранится строкой WKT (конвертер дополнения Maps).
     * Пусто - на карте расчётная зона по обслуживаемым станциям.
     */
    @Column(name = "MANUAL_ZONE", length = 8000)
    private Polygon manualZone;

    public Polygon getManualZone() {
        return manualZone;
    }

    public void setManualZone(Polygon manualZone) {
        this.manualZone = manualZone;
    }

    @JmixProperty
    @DependsOnProperties({"latitude", "longitude"})
    public Point getLocation() {
        if (latitude == null || longitude == null) {
            return null;
        }
        return GeometryUtils.createPoint(longitude, latitude);
    }

    /**
     * Зона обслуживания для карты: проведённая вручную, если есть, иначе расчётная.
     */
    @JmixProperty
    @DependsOnProperties({"latitude", "longitude", "servedStations", "manualZone"})
    public Polygon getServiceZone() {
        if (manualZone != null) {
            return manualZone;
        }
        return getCalculatedZone();
    }

    /**
     * Расчётная зона: выпуклый многоугольник вокруг депо и его обслуживаемых станций
     * с координатами. Без координат депо - null.
     */
    @JmixProperty
    @DependsOnProperties({"latitude", "longitude", "servedStations"})
    public Polygon getCalculatedZone() {
        if (latitude == null || longitude == null) {
            return null;
        }
        GeometryFactory factory = GeometryUtils.getGeometryFactory();

        List<Point> points = new ArrayList<>();
        points.add(factory.createPoint(new Coordinate(longitude, latitude)));
        if (servedStations != null) {
            for (Station station : servedStations) {
                if (station.getLatitude() != null && station.getLongitude() != null) {
                    points.add(factory.createPoint(
                            new Coordinate(station.getLongitude(), station.getLatitude())));
                }
            }
        }

        MultiPoint multiPoint = factory.createMultiPoint(points.toArray(new Point[0]));
        Geometry zone = multiPoint.convexHull().buffer(0.1);
        return zone instanceof Polygon polygon ? polygon : null;
    }
}
