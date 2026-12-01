package com.company.wagonrepair.repair;

import com.company.wagonrepair.entity.Contractor;
import com.company.wagonrepair.entity.Depot;
import com.company.wagonrepair.entity.Railway;
import com.company.wagonrepair.entity.Repair;
import com.company.wagonrepair.entity.RepairKind;
import com.company.wagonrepair.entity.Station;
import com.company.wagonrepair.entity.Wagon;
import com.company.wagonrepair.entity.WagonType;
import com.company.wagonrepair.test_support.AuthenticatedAsAdmin;
import io.jmix.core.DataManager;
import io.jmix.core.Id;
import jakarta.validation.ConstraintViolationException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

/**
 * Проверка правила «дата окончания ремонта не раньше даты начала» через DataManager,
 * то есть на уровне персистентности, а не только в карточке.
 */
@SpringBootTest
@ExtendWith(AuthenticatedAsAdmin.class)
@ActiveProfiles("test")
public class RepairDatesTest {

    private static final String DATES_MESSAGE = "Дата окончания ремонта не может быть раньше даты начала";

    @Autowired
    DataManager dataManager;

    // Очистка в FK-безопасном порядке: ремонты, вагоны, депо, станции, контрагенты, дороги
    private final List<Repair> repairs = new ArrayList<>();
    private final List<Wagon> wagons = new ArrayList<>();
    private final List<Depot> depots = new ArrayList<>();
    private final List<Station> stations = new ArrayList<>();
    private final List<Contractor> contractors = new ArrayList<>();
    private final List<Railway> railways = new ArrayList<>();

    @Test
    void endDateBeforeStartDateIsRejected() {
        Repair repair = newRepair(LocalDate.now(), LocalDate.now().minusDays(1));

        Throwable thrown = catchThrowable(() -> dataManager.save(repair));

        assertThat(thrown).isInstanceOf(ConstraintViolationException.class);
        ConstraintViolationException violationException = (ConstraintViolationException) thrown;
        assertThat(violationException.getConstraintViolations())
                .extracting(violation -> violation.getMessage())
                .anyMatch(message -> message.contains(DATES_MESSAGE));

        assertThat(countRepairs(repair.getNumber())).isZero();
    }

    @Test
    void endDateEqualToStartDateIsAllowed() {
        LocalDate today = LocalDate.now();
        Repair saved = saveRepair(newRepair(today, today));

        Repair loaded = dataManager.load(Repair.class).id(saved.getId()).one();
        assertThat(loaded.getStartDate()).isEqualTo(today);
        assertThat(loaded.getEndDate()).isEqualTo(today);
    }

    @Test
    void nullEndDateIsAllowed() {
        Repair saved = saveRepair(newRepair(LocalDate.now(), null));

        Repair loaded = dataManager.load(Repair.class).id(saved.getId()).one();
        assertThat(loaded.getEndDate()).isNull();
    }

    @Test
    void endDateAfterStartDateIsAllowed() {
        LocalDate today = LocalDate.now();
        Repair saved = saveRepair(newRepair(today, today.plusDays(3)));

        Repair loaded = dataManager.load(Repair.class).id(saved.getId()).one();
        assertThat(loaded.getEndDate()).isEqualTo(today.plusDays(3));
    }

    private Repair saveRepair(Repair repair) {
        Repair saved = dataManager.save(repair);
        repairs.add(saved);
        return saved;
    }

    private Repair newRepair(LocalDate startDate, LocalDate endDate) {
        Repair repair = dataManager.create(Repair.class);
        repair.setNumber("ТЕСТ-" + System.nanoTime());
        repair.setWagon(createWagon());
        repair.setDepot(createDepot());
        repair.setRepairKind(RepairKind.TR1);
        repair.setStartDate(startDate);
        repair.setEndDate(endDate);
        return repair;
    }

    private Wagon createWagon() {
        Wagon wagon = dataManager.create(Wagon.class);
        wagon.setNumber(String.format("%08d", System.nanoTime() % 100_000_000L));
        wagon.setWagonType(WagonType.GONDOLA);
        Wagon saved = dataManager.save(wagon);
        wagons.add(saved);
        return saved;
    }

    private Depot createDepot() {
        String suffix = String.format("%06d", System.nanoTime() % 1_000_000L);

        Railway railway = dataManager.create(Railway.class);
        railway.setName("Тестовая дорога " + suffix);
        railway.setCode("TR" + suffix);
        railways.add(dataManager.save(railway));

        Station station = dataManager.create(Station.class);
        station.setName("Тестовая станция " + suffix);
        station.setCode(suffix);
        station.setRailway(railway);
        stations.add(dataManager.save(station));

        Contractor contractor = dataManager.create(Contractor.class);
        contractor.setName("Тестовый контрагент " + suffix);
        contractor.setInn(String.format("%012d", System.nanoTime() % 1_000_000_000_000L));
        contractors.add(dataManager.save(contractor));

        Depot depot = dataManager.create(Depot.class);
        depot.setName("Тестовое депо " + suffix);
        depot.setCode("TD" + suffix);
        depot.setStation(station);
        depot.setContractor(contractor);
        Depot saved = dataManager.save(depot);
        depots.add(saved);
        return saved;
    }

    private long countRepairs(String number) {
        return dataManager.loadValue(
                        "select count(r) from wr_Repair r where r.number = :number", Long.class)
                .parameter("number", number)
                .one();
    }

    @AfterEach
    void tearDown() {
        repairs.forEach(this::remove);
        wagons.forEach(this::remove);
        depots.forEach(this::remove);
        stations.forEach(this::remove);
        contractors.forEach(this::remove);
        railways.forEach(this::remove);
        repairs.clear();
        wagons.clear();
        depots.clear();
        stations.clear();
        contractors.clear();
        railways.clear();
    }

    private void remove(Object entity) {
        Id<?> id = Id.of(entity);
        dataManager.load(id).optional().ifPresent(dataManager::remove);
    }
}
