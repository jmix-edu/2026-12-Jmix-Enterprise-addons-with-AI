package com.company.wagonrepair.demo;

import com.company.wagonrepair.entity.NetworkStation;
import io.jmix.core.SaveContext;
import io.jmix.core.UnconstrainedDataManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;

/**
 * Справочник станций сети: при старте на пустой таблице читает
 * data/network-stations.csv из ресурсов. Файл собирает офлайн-утилита
 * tools/network-stations/build_network_stations.py (список станций + координаты из OpenStreetMap).
 */
@Component
public class NetworkStationImporter {

    private static final Logger log = LoggerFactory.getLogger(NetworkStationImporter.class);
    static final String RESOURCE = "com/company/wagonrepair/data/network-stations.csv";
    private static final int BATCH = 1000;

    private final UnconstrainedDataManager dataManager;
    private final boolean enabled;

    public NetworkStationImporter(UnconstrainedDataManager dataManager,
                                  @Value("${wr.network-stations.import-enabled:true}") boolean enabled) {
        this.dataManager = dataManager;
        this.enabled = enabled;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onApplicationReady() throws IOException {
        if (!enabled || !dataManager.load(NetworkStation.class).all().maxResults(1).list().isEmpty()) {
            return;
        }
        long start = System.currentTimeMillis();
        try (Reader reader = new InputStreamReader(
                new ClassPathResource(RESOURCE).getInputStream(), StandardCharsets.UTF_8)) {
            int count = importFrom(reader);
            log.info("Справочник станций сети: {} станций за {} мс", count, System.currentTimeMillis() - start);
        }
    }

    /**
     * Читает CSV code;name;railroad;operations;latitude;longitude (первая строка - заголовок),
     * сохраняет пачками. Возвращает число станций.
     */
    public int importFrom(Reader source) throws IOException {
        BufferedReader reader = new BufferedReader(source);
        reader.readLine(); // заголовок
        SaveContext ctx = new SaveContext();
        int count = 0;
        String line;
        while ((line = reader.readLine()) != null) {
            if (line.isBlank()) {
                continue;
            }
            // в названиях и операциях нет «;», кавычки утилита не ставит
            String[] f = line.split(";", -1);
            NetworkStation station = dataManager.create(NetworkStation.class);
            station.setCode(f[0]);
            station.setName(f[1]);
            station.setRailroad(f[2].isEmpty() ? null : f[2]);
            station.setOperations(f[3].isEmpty() ? null : f[3]);
            station.setLatitude(f[4].isEmpty() ? null : Double.valueOf(f[4]));
            station.setLongitude(f[5].isEmpty() ? null : Double.valueOf(f[5]));
            ctx.saving(station);
            if (++count % BATCH == 0) {
                dataManager.save(ctx.setDiscardSaved(true));
                ctx = new SaveContext();
            }
        }
        if (!ctx.getEntitiesToSave().isEmpty()) {
            dataManager.save(ctx.setDiscardSaved(true));
        }
        return count;
    }
}
