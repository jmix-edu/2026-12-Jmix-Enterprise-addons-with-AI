package com.company.wagonrepair.demo;

import com.company.wagonrepair.entity.*;
import com.company.wagonrepair.security.DepotEmployeeRole;
import com.company.wagonrepair.security.DirectorateRole;
import com.company.wagonrepair.security.LawyerRole;
import com.company.wagonrepair.security.UiMinimalRole;
import io.jmix.core.SaveContext;
import io.jmix.core.UnconstrainedDataManager;
import io.jmix.core.security.SystemAuthenticator;
import io.jmix.security.role.assignment.RoleAssignmentRoleType;
import io.jmix.securitydata.entity.RoleAssignmentEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.*;

/**
 * Учебные данные: 27 станций из справочника, депо с реальными координатами, вагоны,
 * ремонты за полгода, повторные отцепки и претензии по ним.
 * Заполняет пустую базу при старте; повторный старт ничего не меняет.
 */
@Component
public class DemoDataInitializer {

    private static final Logger log = LoggerFactory.getLogger(DemoDataInitializer.class);

    private final UnconstrainedDataManager dataManager;
    private final SystemAuthenticator systemAuthenticator;
    private final PasswordEncoder passwordEncoder;
    private final boolean enabled;

    // Фиксированное зерно: данные одинаковы у всех участников курса
    private final Random random = new Random(20261208L);

    public DemoDataInitializer(UnconstrainedDataManager dataManager,
                               SystemAuthenticator systemAuthenticator,
                               PasswordEncoder passwordEncoder,
                               @Value("${wr.demo-data.enabled:true}") boolean enabled) {
        this.dataManager = dataManager;
        this.systemAuthenticator = systemAuthenticator;
        this.passwordEncoder = passwordEncoder;
        this.enabled = enabled;
    }

    @Order(2)
    @EventListener(ApplicationReadyEvent.class)
    public void onApplicationReady() {
        if (!enabled) {
            return;
        }
        systemAuthenticator.runWithSystem(() -> {
            // признак пустой базы - депо: дороги и станции к этому моменту уже мог создать справочник
            if (dataManager.load(Depot.class).all().maxResults(1).list().isEmpty()) {
                createAll();
            }
        });
    }

    /**
     * Заполняет базу. Публичный, чтобы тесты могли вызвать его на чистой базе.
     */
    public void createAll() {
        LocalDate today = LocalDate.now();
        SaveContext ctx = new SaveContext();

        // --- Дороги и станции: берутся из справочника станций, если он уже загружен.
        // На пустой базе без справочника (в тестах) учебные станции создаются здесь.
        Map<String, Railway> railways = new LinkedHashMap<>();
        for (String[] r : new String[][]{
                {"МСК", "Московская"}, {"ОКТ", "Октябрьская"}, {"СЕВ", "Северная"}, {"ГОР", "Горьковская"}}) {
            Railway railway = dataManager.load(Railway.class)
                    .query("select e from wr_Railway e where e.code = :code")
                    .parameter("code", r[0])
                    .optional()
                    .orElseGet(() -> {
                        Railway created = dataManager.create(Railway.class);
                        created.setCode(r[0]);
                        created.setName(r[1]);
                        ctx.saving(created);
                        return created;
                    });
            railways.put(r[0], railway);
        }

        Map<String, Station> stations = new LinkedHashMap<>();
        Object[][] stationData = {
                // дорога, код ЕСР, название, широта, долгота - как в справочнике станций
                {"МСК", "198813", "Лихоборы", 55.8427, 37.5305},
                {"МСК", "190008", "Люблино-Сортировочное", 55.6716, 37.7301},
                {"МСК", "180006", "Бекасово-Сортировочное", 55.4186, 36.8717},
                {"МСК", "230008", "Орехово-Зуево", 55.7953, 38.9757},
                {"МСК", "220307", "Рязань I", 54.6337, 39.7134},
                {"МСК", "210201", "Тула I-Курская", 54.1999, 37.5773},
                {"МСК", "228900", "Узуново", 54.5451, 38.6201},
                {"МСК", "229706", "Ожерелье", 54.8014, 38.2729},
                {"ОКТ", "030006", "Санкт-Петербург-Сорт. - Московский", 59.8755, 30.4159},
                {"ОКТ", "033004", "Шушары", 59.8058, 30.3885},
                {"ОКТ", "061502", "Тверь", 56.8351, 35.8930},
                {"ОКТ", "050009", "Бологое-Московское", 57.8860, 34.0609},
                {"ОКТ", "040101", "Великий Новгород", 58.5266, 31.2501},
                {"ОКТ", "030203", "Мга", 59.7554, 31.0616},
                {"ОКТ", "040008", "Волховстрой I", 59.9211, 32.3003},
                {"СЕВ", "310005", "Ярославль-Главный", 57.6256, 39.8353},
                {"СЕВ", "300107", "Вологда I", 59.2066, 39.8840},
                {"СЕВ", "311101", "Данилов", 58.1866, 40.1857},
                {"СЕВ", "305007", "Кострома", 57.7509, 40.8931},
                {"СЕВ", "302304", "Череповец I", 59.1409, 37.9267},
                {"СЕВ", "312301", "Рыбинск-Товарный", 58.0411, 38.8775},
                {"ГОР", "260003", "Нижний Новгород-Сортировочный", 56.2862, 43.8533},
                {"ГОР", "264704", "Дзержинск", 56.2282, 43.4545},
                {"ГОР", "240000", "Муром I", 55.5636, 42.0169},
                {"ГОР", "244208", "Арзамас II", 55.4175, 43.8514},
                // в OpenStreetMap у станции Владимир нет кода ЕСР, координаты вокзала заданы здесь
                {"ГОР", "262704", "Владимир", 56.1287, 40.4108},
                {"ГОР", "240902", "Ковров-Грузовой", 56.3045, 41.3848},
        };
        Map<String, Station> directory = new HashMap<>();
        dataManager.load(Station.class)
                .query("select e from wr_Station e where e.code in :codes")
                .parameter("codes", Arrays.stream(stationData).map(s -> (String) s[1]).toList())
                .list()
                .forEach(station -> directory.put(station.getCode(), station));
        for (Object[] s : stationData) {
            Station station = directory.get((String) s[1]);
            if (station == null) {
                station = dataManager.create(Station.class);
                station.setRailway(railways.get((String) s[0]));
                station.setCode((String) s[1]);
                station.setName((String) s[2]);
                ctx.saving(station);
            }
            if (station.getLatitude() == null || station.getLongitude() == null) {
                station.setLatitude((Double) s[3]);
                station.setLongitude((Double) s[4]);
                ctx.saving(station);
            }
            stations.put(station.getCode(), station);
        }
        List<Station> stationList = new ArrayList<>(stations.values());

        // --- Контрагенты
        List<Contractor> contractors = new ArrayList<>();
        for (String[] c : new String[][]{
                {"ООО «ВагонСервис»", "7701000001"},
                {"АО «РемВагонСтрой»", "7702000002"},
                {"ООО «Северная ремонтная компания»", "7603000003"}}) {
            Contractor contractor = dataManager.create(Contractor.class);
            contractor.setName(c[0]);
            contractor.setInn(c[1]);
            contractors.add(contractor);
            ctx.saving(contractor);
        }

        // --- Депо: станция примыкания, координаты рядом со станцией, обслуживаемые станции
        String[][] depotData = {
                // код депо, код ЕСР станции примыкания, название, контрагент
                {"ВЧДр-1", "198813", "Депо Лихоборы", "0"}, {"ВЧДр-2", "190008", "Депо Люблино", "0"},
                {"ВЧДр-3", "220307", "Депо Рязань", "1"}, {"ВЧДр-4", "210201", "Депо Тула", "1"},
                {"ВЧДр-5", "033004", "Депо Шушары", "1"}, {"ВЧДр-6", "050009", "Депо Бологое", "0"},
                {"ВЧДр-7", "310005", "Депо Ярославль", "2"}, {"ВЧДр-8", "300107", "Депо Вологда", "2"},
                {"ВЧДр-9", "260003", "Депо Нижний Новгород", "1"}, {"ВЧДр-10", "240000", "Депо Муром", "0"},
        };
        List<Depot> depots = new ArrayList<>();
        for (String[] d : depotData) {
            Station station = stations.get(d[1]);
            Depot depot = dataManager.create(Depot.class);
            depot.setCode(d[0]);
            depot.setName(d[2]);
            depot.setStation(station);
            depot.setContractor(contractors.get(Integer.parseInt(d[3])));
            depot.setLatitude(station.getLatitude() + 0.006);
            depot.setLongitude(station.getLongitude() + 0.009);
            depot.setServedStations(nearestStations(station, stationList, 3));
            depots.add(depot);
            ctx.saving(depot);
        }

        // --- Договоры: на каждое депо деповской и капитальный, у части ещё ТР-2
        int contractNo = 1;
        for (Depot depot : depots) {
            for (RepairKind kind : RepairKind.values()) {
                if (kind == RepairKind.TR1 || (kind == RepairKind.TR2 && pick(2) == 0)) {
                    continue;
                }
                Contract contract = dataManager.create(Contract.class);
                contract.setNumber(String.format("Д-%03d/2026", contractNo++));
                contract.setDepot(depot);
                contract.setRepairKind(kind);
                contract.setContractDate(LocalDate.of(2025, 12, 1 + pick(20)));
                contract.setValidFrom(LocalDate.of(2026, 1, 1));
                contract.setValidTo(LocalDate.of(2026, 12, 31));
                ctx.saving(contract);
            }
        }

        // --- Вагоны
        WagonType[] types = WagonType.values();
        List<Wagon> wagons = new ArrayList<>();
        for (int i = 0; i < 200; i++) {
            Wagon wagon = dataManager.create(Wagon.class);
            wagon.setNumber(String.valueOf(52000000 + i * 3571 % 1000000));
            wagon.setWagonType(types[pick(types.length)]);
            wagon.setCurrentStation(stationList.get(pick(stationList.size())));
            wagons.add(wagon);
            ctx.saving(wagon);
        }

        // --- Ремонты за полгода с заявками и пакетами документов
        int claimNo = 1;
        int repairNo = 1;
        int packetNo = 1;
        List<Repair> finished = new ArrayList<>();
        for (int i = 0; i < 300; i++) {
            Wagon wagon = wagons.get(pick(wagons.size()));
            Station detachment = stationList.get(pick(stationList.size()));
            Depot depot = nearestDepot(detachment, depots, pick(3) == 0);
            LocalDate start = today.minusDays(5 + pick(175));
            RepairKind kind = repairKind();

            RepairClaim claim = newClaim(claimNo++, wagon, detachment, depot, start.minusDays(1 + pick(3)));
            Repair repair = newRepair(repairNo++, wagon, depot, claim, kind, start, today);
            claim.setStatus(repair.getEndDate() == null ? RepairClaimStatus.IN_WORK : RepairClaimStatus.DONE);
            ctx.saving(claim, repair);
            if (repair.getEndDate() != null) {
                finished.add(repair);
                ctx.saving(newPacket(packetNo++, repair, packetStatus()));
            }
        }

        // --- Повторные отцепки по гарантии: тот же вагон снова в ремонте в течение 60 дней
        finished.sort(Comparator.comparing(Repair::getEndDate));
        List<Repair[]> repeats = new ArrayList<>();
        for (Repair original : finished) {
            if (repeats.size() == 25 || original.getEndDate().isAfter(today.minusDays(20))) {
                continue;
            }
            if (pick(4) != 0) {
                continue;
            }
            LocalDate detachDate = original.getEndDate().plusDays(5 + pick(50));
            if (detachDate.isAfter(today.minusDays(3))) {
                continue;
            }
            Station detachment = stationList.get(pick(stationList.size()));
            Depot depot = nearestDepot(detachment, depots, false);
            RepairClaim claim = newClaim(claimNo++, original.getWagon(), detachment, depot, detachDate);
            claim.setGuarantee(true);
            claim.setPreviousRepair(original);
            Repair repeated = newRepair(repairNo++, original.getWagon(), depot, claim, RepairKind.TR2,
                    detachDate.plusDays(1), today);
            claim.setStatus(repeated.getEndDate() == null ? RepairClaimStatus.IN_WORK : RepairClaimStatus.DONE);
            ctx.saving(claim, repeated);
            repeats.add(new Repair[]{original, repeated});
        }

        // --- Открытые заявки без ремонта (для доски)
        RepairClaimStatus[] open = {RepairClaimStatus.NEW, RepairClaimStatus.NEW, RepairClaimStatus.ACCEPTED,
                RepairClaimStatus.REJECTED};
        for (int i = 0; i < 25; i++) {
            Station detachment = stationList.get(pick(stationList.size()));
            RepairClaim claim = newClaim(claimNo++, wagons.get(pick(wagons.size())), detachment,
                    nearestDepot(detachment, depots, false), today.minusDays(pick(10)));
            claim.setStatus(open[pick(open.length)]);
            ctx.saving(claim);
        }

        // --- Претензии к депо исходного ремонта
        TechClaimStage[] stages = TechClaimStage.values();
        int techNo = 1;
        for (Repair[] pair : repeats.subList(0, Math.min(15, repeats.size()))) {
            Repair original = pair[0];
            Repair repeated = pair[1];
            TechClaim techClaim = dataManager.create(TechClaim.class);
            techClaim.setNumber(String.format("ПР-%04d", techNo++));
            techClaim.setOriginalRepair(original);
            techClaim.setRepeatedRepair(repeated);
            techClaim.setContractor(original.getDepot().getContractor());
            techClaim.setAmount(repeated.getCost() != null ? repeated.getCost() : BigDecimal.valueOf(85000));
            TechClaimStage stage = stages[pick(stages.length)];
            techClaim.setStage(stage);
            if (stage != TechClaimStage.SATISFIED && stage != TechClaimStage.REJECTED) {
                // часть сроков уже просрочена - на этом строятся эскалация и карта просрочек
                techClaim.setStageDeadline(today.plusDays(pick(30) - 10));
            }
            techClaim.setDescription("Повторная отцепка вагона " + original.getWagon().getNumber()
                    + " после ремонта в депо " + original.getDepot().getName() + ".");
            ctx.saving(techClaim);
        }

        dataManager.save(ctx);
        createUsers(depots);
        log.info("Учебные данные созданы: {} ремонтов, {} повторных отцепок", repairNo - 1, repeats.size());
    }

    private void createUsers(List<Depot> depots) {
        SaveContext ctx = new SaveContext();
        // логин = пароль, учебный стенд
        user(ctx, "depot1", "Ирина", "Лебедева", depots.get(0), DepotEmployeeRole.CODE);
        user(ctx, "depot2", "Олег", "Смирнов", depots.get(6), DepotEmployeeRole.CODE);
        user(ctx, "director", "Анна", "Кузнецова", null, DirectorateRole.CODE);
        user(ctx, "lawyer", "Павел", "Орлов", null, LawyerRole.CODE);
        dataManager.save(ctx);
    }

    private void user(SaveContext ctx, String username, String firstName, String lastName,
                      Depot depot, String roleCode) {
        User user = dataManager.create(User.class);
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(username));
        user.setFirstName(firstName);
        user.setLastName(lastName);
        user.setDepot(depot);
        ctx.saving(user);
        for (String code : List.of(roleCode, UiMinimalRole.CODE)) {
            RoleAssignmentEntity assignment = dataManager.create(RoleAssignmentEntity.class);
            assignment.setUsername(username);
            assignment.setRoleCode(code);
            assignment.setRoleType(RoleAssignmentRoleType.RESOURCE);
            ctx.saving(assignment);
        }
        if (depot != null) {
            RoleAssignmentEntity rowLevel = dataManager.create(RoleAssignmentEntity.class);
            rowLevel.setUsername(username);
            rowLevel.setRoleCode(DepotEmployeeRole.ROW_LEVEL_CODE);
            rowLevel.setRoleType(RoleAssignmentRoleType.ROW_LEVEL);
            ctx.saving(rowLevel);
        }
    }

    private RepairClaim newClaim(int no, Wagon wagon, Station detachment, Depot depot, LocalDate date) {
        RepairClaim claim = dataManager.create(RepairClaim.class);
        claim.setNumber(String.format("З-%05d", no));
        claim.setWagon(wagon);
        claim.setDetachmentStation(detachment);
        claim.setDetachmentDate(date);
        claim.setDepot(depot);
        claim.setGuarantee(false);
        return claim;
    }

    private Repair newRepair(int no, Wagon wagon, Depot depot, RepairClaim claim, RepairKind kind,
                             LocalDate start, LocalDate today) {
        Repair repair = dataManager.create(Repair.class);
        repair.setNumber(String.format("Р-%05d", no));
        repair.setWagon(wagon);
        repair.setDepot(depot);
        repair.setRepairClaim(claim);
        repair.setRepairKind(kind);
        repair.setStartDate(start);
        LocalDate end = start.plusDays(duration(kind));
        if (end.isBefore(today)) {
            repair.setEndDate(end);
        }
        repair.setCost(cost(kind));
        return repair;
    }

    private DocumentPacket newPacket(int no, Repair repair, PacketStatus status) {
        DocumentPacket packet = dataManager.create(DocumentPacket.class);
        packet.setNumber(String.format("П-%05d", no));
        packet.setRepair(repair);
        packet.setStatus(status);
        packet.setStatusDate(OffsetDateTime.now().minusHours(pick(240)));
        return packet;
    }

    private RepairKind repairKind() {
        int n = pick(100);
        if (n < 40) return RepairKind.DEP;
        if (n < 55) return RepairKind.KAP;
        if (n < 85) return RepairKind.TR2;
        return RepairKind.TR1;
    }

    private PacketStatus packetStatus() {
        int n = pick(100);
        if (n < 60) return PacketStatus.SIGNED;
        if (n < 75) return PacketStatus.SENT;
        if (n < 87) return PacketStatus.VIOLATIONS;
        if (n < 95) return PacketStatus.CREATED;
        return PacketStatus.REJECTED;
    }

    private int duration(RepairKind kind) {
        return switch (kind) {
            case DEP -> 3 + pick(5);
            case KAP -> 10 + pick(12);
            case TR1 -> 1;
            case TR2 -> 1 + pick(3);
        };
    }

    private BigDecimal cost(RepairKind kind) {
        int base = switch (kind) {
            case DEP -> 180_000;
            case KAP -> 650_000;
            case TR1 -> 15_000;
            case TR2 -> 60_000;
        };
        return BigDecimal.valueOf(base * (80 + pick(41)) / 100.0).setScale(2, RoundingMode.HALF_UP);
    }

    private Depot nearestDepot(Station station, List<Depot> depots, boolean secondNearest) {
        List<Depot> sorted = new ArrayList<>(depots);
        sorted.sort(Comparator.comparingDouble(d -> distance(station, d.getStation())));
        // иногда вагон уходит не в ближайшее депо - это видно на карте как лишний порожний пробег
        return sorted.get(secondNearest ? 1 : 0);
    }

    private List<Station> nearestStations(Station origin, List<Station> all, int count) {
        List<Station> sorted = new ArrayList<>(all);
        sorted.sort(Comparator.comparingDouble(s -> distance(origin, s)));
        return new ArrayList<>(sorted.subList(0, count));
    }

    private static double distance(Station a, Station b) {
        double dLat = a.getLatitude() - b.getLatitude();
        double dLon = (a.getLongitude() - b.getLongitude()) * Math.cos(Math.toRadians(a.getLatitude()));
        return dLat * dLat + dLon * dLon;
    }

    // floorMod вместо nextInt(n): для малых n и степеней двойки nextInt даёт одинаковые первые броски
    private int pick(int n) {
        return Math.floorMod(random.nextInt(), n);
    }
}
