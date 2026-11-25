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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.*;

/**
 * Учебные данные: дороги, станции и депо с реальными координатами, вагоны,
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

    @EventListener(ApplicationReadyEvent.class)
    public void onApplicationReady() {
        if (!enabled) {
            return;
        }
        systemAuthenticator.runWithSystem(() -> {
            if (dataManager.load(Railway.class).all().maxResults(1).list().isEmpty()) {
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

        // --- Дороги и станции
        Map<String, Railway> railways = new LinkedHashMap<>();
        for (String[] r : new String[][]{
                {"МСК", "Московская"}, {"ОКТ", "Октябрьская"}, {"СЕВ", "Северная"}, {"ГОР", "Горьковская"}}) {
            Railway railway = dataManager.create(Railway.class);
            railway.setCode(r[0]);
            railway.setName(r[1]);
            railways.put(r[0], railway);
            ctx.saving(railway);
        }

        Map<String, Station> stations = new LinkedHashMap<>();
        Object[][] stationData = {
                // дорога, код ЕСР, название, широта, долгота
                {"МСК", "190000", "Лихоборы", 55.8476, 37.5532},
                {"МСК", "190105", "Люблино-Сортировочное", 55.6750, 37.7420},
                {"МСК", "190210", "Бекасово-Сортировочное", 55.4110, 36.8440},
                {"МСК", "190315", "Орехово-Зуево", 55.8040, 38.9790},
                {"МСК", "190420", "Рязань-1", 54.6370, 39.7360},
                {"МСК", "190525", "Тула-1", 54.1950, 37.6080},
                {"МСК", "190630", "Узуново", 54.5620, 38.6400},
                {"МСК", "190735", "Ожерелье", 54.7930, 38.2710},
                {"ОКТ", "030000", "Санкт-Петербург-Сортировочный-Московский", 59.8960, 30.3880},
                {"ОКТ", "030105", "Шушары", 59.8150, 30.4040},
                {"ОКТ", "030210", "Тверь", 56.8350, 35.8930},
                {"ОКТ", "030315", "Бологое", 57.8870, 34.0540},
                {"ОКТ", "030420", "Великий Новгород", 58.5410, 31.2620},
                {"ОКТ", "030525", "Мга", 59.7550, 31.0650},
                {"ОКТ", "030630", "Волховстрой", 59.9220, 32.3160},
                {"СЕВ", "310000", "Ярославль-Главный", 57.6260, 39.8530},
                {"СЕВ", "310105", "Вологда-1", 59.2100, 39.8790},
                {"СЕВ", "310210", "Данилов", 58.1870, 40.1720},
                {"СЕВ", "310315", "Кострома", 57.7550, 40.9350},
                {"СЕВ", "310420", "Череповец", 59.1230, 37.9410},
                {"СЕВ", "310525", "Рыбинск", 58.0520, 38.8440},
                {"ГОР", "240000", "Нижний Новгород-Московский", 56.3220, 43.9470},
                {"ГОР", "240105", "Дзержинск", 56.2440, 43.4590},
                {"ГОР", "240210", "Муром", 55.5710, 42.0360},
                {"ГОР", "240315", "Арзамас", 55.3940, 43.8380},
                {"ГОР", "240420", "Владимир", 56.1290, 40.4090},
                {"ГОР", "240525", "Ковров", 56.3670, 41.3180},
        };
        for (Object[] s : stationData) {
            Station station = dataManager.create(Station.class);
            station.setRailway(railways.get((String) s[0]));
            station.setCode((String) s[1]);
            station.setName((String) s[2]);
            station.setLatitude((Double) s[3]);
            station.setLongitude((Double) s[4]);
            stations.put(station.getName(), station);
            ctx.saving(station);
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
                {"ВЧДр-1", "Лихоборы", "0"}, {"ВЧДр-2", "Люблино-Сортировочное", "0"},
                {"ВЧДр-3", "Рязань-1", "1"}, {"ВЧДр-4", "Тула-1", "1"},
                {"ВЧДр-5", "Шушары", "1"}, {"ВЧДр-6", "Бологое", "0"},
                {"ВЧДр-7", "Ярославль-Главный", "2"}, {"ВЧДр-8", "Вологда-1", "2"},
                {"ВЧДр-9", "Нижний Новгород-Московский", "1"}, {"ВЧДр-10", "Муром", "0"},
        };
        List<Depot> depots = new ArrayList<>();
        for (String[] d : depotData) {
            Station station = stations.get(d[1]);
            Depot depot = dataManager.create(Depot.class);
            depot.setCode(d[0]);
            depot.setName("Депо " + shortName(d[1]));
            depot.setStation(station);
            depot.setContractor(contractors.get(Integer.parseInt(d[2])));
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

    private static String shortName(String stationName) {
        return stationName.replace("-Сортировочное", "").replace("-Главный", "")
                .replace("-Московский", "").replace("-1", "");
    }

    // floorMod вместо nextInt(n): для малых n и степеней двойки nextInt даёт одинаковые первые броски
    private int pick(int n) {
        return Math.floorMod(random.nextInt(), n);
    }
}
