package com.company.wagonrepair.entity;

import io.jmix.core.entity.annotation.JmixId;
import io.jmix.core.metamodel.annotation.InstanceName;
import io.jmix.core.metamodel.annotation.JmixEntity;
import org.locationtech.jts.geom.Point;

import java.util.UUID;

/**
 * Маркер заявки на карте зон: несохраняемый объект, чтобы перетаскивание меняло свою точку,
 * а не координаты станции отцепки (станция одна на несколько заявок). id маркера - id заявки.
 */
@JmixEntity(name = "wr_ClaimMarker")
public class ClaimMarker {

    @JmixId
    private UUID id;

    @InstanceName
    private String number;

    private UUID depotId;

    private Point location;

    public UUID getId() {
        return id;
    }

    public void setId(final UUID id) {
        this.id = id;
    }

    public String getNumber() {
        return number;
    }

    public void setNumber(final String number) {
        this.number = number;
    }

    public UUID getDepotId() {
        return depotId;
    }

    public void setDepotId(final UUID depotId) {
        this.depotId = depotId;
    }

    public Point getLocation() {
        return location;
    }

    public void setLocation(final Point location) {
        this.location = location;
    }
}
