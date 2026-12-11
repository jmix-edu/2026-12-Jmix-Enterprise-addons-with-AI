package com.company.wagonrepair.demo;

import com.company.wagonrepair.entity.Railway;
import com.company.wagonrepair.entity.Station;
import io.jmix.core.SaveContext;
import io.jmix.core.UnconstrainedDataManager;
import io.jmix.core.security.SystemAuthenticator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Справочник станций сети: при старте дополняет дороги и станции из data/network-stations.csv.
 * Файл собирает офлайн-утилита tools/network-stations/build_network_stations.py
 * (список станций с кодами ЕСР + координаты из OpenStreetMap).
 * Станции, чей код уже есть в базе, не трогает, поэтому повторный старт ничего не меняет.
 */
@Component
public class StationDirectoryImporter {

    private static final Logger log = LoggerFactory.getLogger(StationDirectoryImporter.class);
    public static final String RESOURCE = "com/company/wagonrepair/data/network-stations.csv";
    private static final int BATCH = 1000;

    /**
     * Дорога в файле записана названием, в справочнике дорог нужен ещё короткий код.
     * Коды МСК, ОКТ, СЕВ и ГОР совпадают с учебными данными.
     */
    public static final Map<String, String> RAILWAY_CODES = new LinkedHashMap<>();

    static {
        RAILWAY_CODES.put("Московская", "МСК");
        RAILWAY_CODES.put("Октябрьская", "ОКТ");
        RAILWAY_CODES.put("Северная", "СЕВ");
        RAILWAY_CODES.put("Горьковская", "ГОР");
        RAILWAY_CODES.put("Калининградская", "КЛНГ");
        RAILWAY_CODES.put("Приволжская", "ПРИВ");
        RAILWAY_CODES.put("Куйбышевская", "КБШ");
        RAILWAY_CODES.put("Свердловская", "СВЕРД");
        RAILWAY_CODES.put("Южно-Уральская", "ЮУР");
        RAILWAY_CODES.put("Западно-Сибирская", "ЗСИБ");
        RAILWAY_CODES.put("Красноярская", "КРАС");
        RAILWAY_CODES.put("Восточно-Сибирская", "ВСИБ");
        RAILWAY_CODES.put("Забайкальская", "ЗАБ");
        RAILWAY_CODES.put("Дальневосточная", "ДВОСТ");
        RAILWAY_CODES.put("Северо-Кавказская", "СКАВ");
        RAILWAY_CODES.put("Юго-Восточная", "ЮВОСТ");
        RAILWAY_CODES.put("ФГУП «КЖД»", "КЖД");
        RAILWAY_CODES.put("ОАО АК «Железные дороги Якутии»", "ЖДЯ");
        RAILWAY_CODES.put("ООО «Рубикон»", "РУБ");
        RAILWAY_CODES.put("Мелитопольская", "МЕЛ");
    }

    private final UnconstrainedDataManager dataManager;
    private final SystemAuthenticator systemAuthenticator;
    private final boolean enabled;

    public StationDirectoryImporter(UnconstrainedDataManager dataManager,
                                    SystemAuthenticator systemAuthenticator,
                                    @Value("${wr.station-directory.import-enabled:true}") boolean enabled) {
        this.dataManager = dataManager;
        this.systemAuthenticator = systemAuthenticator;
        this.enabled = enabled;
    }

    /**
     * Раньше учебных данных: они берут станции из справочника по коду.
     */
    @Order(1)
    @EventListener(ApplicationReadyEvent.class)
    public void onApplicationReady() {
        if (!enabled) {
            return;
        }
        systemAuthenticator.runWithSystem(() -> {
            long start = System.currentTimeMillis();
            try (Reader reader = new InputStreamReader(
                    new ClassPathResource(RESOURCE).getInputStream(), StandardCharsets.UTF_8)) {
                int added = importFrom(reader);
                if (added > 0) {
                    log.info("Справочник станций: добавлено {} станций за {} мс",
                            added, System.currentTimeMillis() - start);
                }
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
    }

    /**
     * Читает CSV code;name;railroad;operations;latitude;longitude (первая строка - заголовок).
     * Недостающие дороги создаёт, станции с уже известным кодом пропускает.
     * Возвращает число добавленных станций.
     */
    public int importFrom(Reader source) throws IOException {
        Map<String, Railway> railways = ensureRailways();
        Set<String> knownCodes = new HashSet<>(dataManager.loadValue(
                "select e.code from wr_Station e", String.class).list());

        BufferedReader reader = new BufferedReader(source);
        reader.readLine(); // заголовок
        SaveContext ctx = new SaveContext().setDiscardSaved(true);
        int added = 0;
        String line;
        while ((line = reader.readLine()) != null) {
            if (line.isBlank()) {
                continue;
            }
            // в названиях и операциях нет «;», кавычки утилита не ставит
            String[] f = line.split(";", -1);
            if (!knownCodes.add(f[0])) {
                continue;
            }
            Railway railway = railways.get(RAILWAY_CODES.get(f[2]));
            if (railway == null) {
                throw new IllegalStateException("Нет кода для дороги «" + f[2] + "» в RAILWAY_CODES");
            }
            Station station = dataManager.create(Station.class);
            station.setCode(f[0]);
            station.setName(f[1]);
            station.setRailway(railway);
            station.setOperations(f[3].isEmpty() ? null : f[3]);
            station.setLatitude(f[4].isEmpty() ? null : Double.valueOf(f[4]));
            station.setLongitude(f[5].isEmpty() ? null : Double.valueOf(f[5]));
            ctx.saving(station);
            if (++added % BATCH == 0) {
                dataManager.save(ctx);
                ctx = new SaveContext().setDiscardSaved(true);
            }
        }
        if (!ctx.getEntitiesToSave().isEmpty()) {
            dataManager.save(ctx);
        }
        return added;
    }

    /**
     * Дороги справочника по коду: недостающие создаёт одним сохранением до станций,
     * чтобы пачки станций ссылались на уже сохранённые дороги.
     */
    private Map<String, Railway> ensureRailways() {
        Map<String, Railway> railways = new HashMap<>();
        for (Railway railway : dataManager.load(Railway.class).all().list()) {
            railways.put(railway.getCode(), railway);
        }
        SaveContext ctx = new SaveContext();
        RAILWAY_CODES.forEach((name, code) -> {
            if (!railways.containsKey(code)) {
                Railway railway = dataManager.create(Railway.class);
                railway.setCode(code);
                railway.setName(name);
                ctx.saving(railway);
            }
        });
        if (!ctx.getEntitiesToSave().isEmpty()) {
            for (Railway saved : dataManager.save(ctx).getAll(Railway.class)) {
                railways.put(saved.getCode(), saved);
            }
        }
        return railways;
    }
}
