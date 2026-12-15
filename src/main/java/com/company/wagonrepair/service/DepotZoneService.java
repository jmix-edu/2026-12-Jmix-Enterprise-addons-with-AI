package com.company.wagonrepair.service;

import com.company.wagonrepair.entity.Depot;
import io.jmix.core.DataManager;
import io.jmix.core.FetchPlan;
import io.jmix.core.Metadata;
import io.jmix.core.metamodel.model.MetaClass;
import io.jmix.security.constraint.PolicyStore;
import io.jmix.security.constraint.SecureOperations;
import org.jspecify.annotations.Nullable;
import org.locationtech.jts.geom.Polygon;
import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * Зона обслуживания депо, проведённая вручную: сохранить с карты и вернуть расчётную.
 */
@Service
public class DepotZoneService {

    private final DataManager dataManager;
    private final Metadata metadata;
    private final SecureOperations secureOperations;
    private final PolicyStore policyStore;

    public DepotZoneService(DataManager dataManager, Metadata metadata,
                            SecureOperations secureOperations, PolicyStore policyStore) {
        this.dataManager = dataManager;
        this.metadata = metadata;
        this.secureOperations = secureOperations;
        this.policyStore = policyStore;
    }

    /**
     * Может ли текущий пользователь проводить зоны: право менять депо и атрибут manualZone.
     * Карта по этому решает, показывать ли кнопки правки.
     */
    public boolean canEditZones() {
        MetaClass metaClass = metadata.getClass(Depot.class);
        return secureOperations.isEntityUpdatePermitted(metaClass, policyStore)
                && secureOperations.isEntityAttrUpdatePermitted(
                metaClass.getPropertyPath("manualZone"), policyStore);
    }

    /**
     * Сохраняет зону, проведённую вручную. null - вернуть расчётную зону.
     */
    public Depot saveManualZone(UUID depotId, @Nullable Polygon zone) {
        if (!canEditZones()) {
            throw new IllegalStateException("Нет права менять зоны обслуживания");
        }
        if (zone != null && !zone.isValid()) {
            throw new IllegalArgumentException("Граница зоны пересекает сама себя");
        }
        Depot depot = dataManager.load(Depot.class).id(depotId)
                .fetchPlan(fp -> fp.addFetchPlan(FetchPlan.BASE))
                .one();
        depot.setManualZone(zone);
        return dataManager.save(depot);
    }
}
