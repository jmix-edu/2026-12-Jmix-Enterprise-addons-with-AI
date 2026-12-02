package com.company.wagonrepair.service;

import io.jmix.core.DataManager;
import io.jmix.core.entity.KeyValueEntity;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Данные для экрана «Карта депо».
 */
@Service
public class DepotMapService {

    private final DataManager dataManager;

    public DepotMapService(DataManager dataManager) {
        this.dataManager = dataManager;
    }

    /**
     * Число ремонтов по депо одним группированным запросом в правах текущего пользователя.
     */
    public Map<UUID, Integer> countRepairsByDepot() {
        List<KeyValueEntity> rows = dataManager.loadValues(
                        "select r.depot.id, count(r) from wr_Repair r group by r.depot.id")
                .properties("depotId", "repairs")
                .list();

        Map<UUID, Integer> counts = new HashMap<>(rows.size());
        for (KeyValueEntity row : rows) {
            UUID depotId = row.getValue("depotId");
            Long repairs = row.getValue("repairs");
            counts.put(depotId, repairs == null ? 0 : repairs.intValue());
        }
        return counts;
    }
}
