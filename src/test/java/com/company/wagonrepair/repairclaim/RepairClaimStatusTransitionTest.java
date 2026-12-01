package com.company.wagonrepair.repairclaim;

import com.company.wagonrepair.entity.Depot;
import com.company.wagonrepair.entity.RepairClaim;
import com.company.wagonrepair.entity.RepairClaimStatus;
import com.company.wagonrepair.entity.Station;
import com.company.wagonrepair.entity.Wagon;
import com.company.wagonrepair.exception.IllegalClaimStatusTransitionException;
import com.company.wagonrepair.test_support.AuthenticatedAsAdmin;
import io.jmix.core.DataManager;
import org.jspecify.annotations.Nullable;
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
 * Допустимые переходы статуса заявки проверяются на уровне персистентности:
 * правило действует для любого сохранения через DataManager, а не только для доски.
 */
@SpringBootTest
@ExtendWith(AuthenticatedAsAdmin.class)
@ActiveProfiles("test")
public class RepairClaimStatusTransitionTest {

    private static final String TRANSITION_MESSAGE = "Недопустимый переход статуса заявки";

    @Autowired
    DataManager dataManager;

    private final List<RepairClaim> claims = new ArrayList<>();

    @Test
    void creationInAnyStatusIsAllowed() {
        for (RepairClaimStatus status : RepairClaimStatus.values()) {
            RepairClaim saved = save(newClaim(status));

            RepairClaim reloaded = dataManager.load(RepairClaim.class).id(saved.getId()).one();
            assertThat(reloaded.getStatus()).isEqualTo(status);
        }
    }

    @Test
    void allowedTransitionsArePersisted() {
        RepairClaim claim = save(newClaim(RepairClaimStatus.NEW));

        changeStatus(claim, RepairClaimStatus.ACCEPTED);
        changeStatus(claim, RepairClaimStatus.IN_WORK);
        changeStatus(claim, RepairClaimStatus.DONE);

        RepairClaim rejectedFromNew = save(newClaim(RepairClaimStatus.NEW));
        changeStatus(rejectedFromNew, RepairClaimStatus.REJECTED);

        RepairClaim rejectedFromAccepted = save(newClaim(RepairClaimStatus.NEW));
        changeStatus(rejectedFromAccepted, RepairClaimStatus.ACCEPTED);
        changeStatus(rejectedFromAccepted, RepairClaimStatus.REJECTED);
    }

    @Test
    void forbiddenTransitionsAreRejected() {
        for (RepairClaimStatus from : RepairClaimStatus.values()) {
            for (RepairClaimStatus to : RepairClaimStatus.values()) {
                // сохранение того же статуса — не переход, изменений нет
                if (from == to || isAllowed(from, to)) {
                    continue;
                }
                RepairClaim claim = save(newClaim(from));

                Throwable thrown = catchThrowable(() -> changeStatus(claim, to));

                IllegalClaimStatusTransitionException transition = findTransition(thrown);
                assertThat(transition)
                        .as("%s -> %s", from, to)
                        .isNotNull();
                assertThat(transition.getMessage())
                        .as("%s -> %s", from, to)
                        .contains(TRANSITION_MESSAGE);

                RepairClaim reloaded = dataManager.load(RepairClaim.class).id(claim.getId()).one();
                assertThat(reloaded.getStatus())
                        .as("статус в БД после отказа %s -> %s", from, to)
                        .isEqualTo(from);
            }
        }
    }

    private boolean isAllowed(RepairClaimStatus from, RepairClaimStatus to) {
        return switch (from) {
            case NEW -> to == RepairClaimStatus.ACCEPTED || to == RepairClaimStatus.REJECTED;
            case ACCEPTED -> to == RepairClaimStatus.IN_WORK || to == RepairClaimStatus.REJECTED;
            case IN_WORK -> to == RepairClaimStatus.DONE;
            case DONE, REJECTED -> false;
        };
    }

    @Nullable
    private IllegalClaimStatusTransitionException findTransition(@Nullable Throwable throwable) {
        for (Throwable current = throwable; current != null; current = current.getCause()) {
            if (current instanceof IllegalClaimStatusTransitionException exception) {
                return exception;
            }
            if (current.getCause() == current) {
                return null;
            }
        }
        return null;
    }

    private void changeStatus(RepairClaim claim, RepairClaimStatus status) {
        RepairClaim loaded = dataManager.load(RepairClaim.class).id(claim.getId()).one();
        loaded.setStatus(status);
        dataManager.saveWithoutReload(loaded);

        RepairClaim reloaded = dataManager.load(RepairClaim.class).id(claim.getId()).one();
        assertThat(reloaded.getStatus()).isEqualTo(status);
    }

    private RepairClaim save(RepairClaim claim) {
        RepairClaim saved = dataManager.save(claim);
        claims.add(saved);
        return saved;
    }

    private RepairClaim newClaim(RepairClaimStatus status) {
        RepairClaim claim = dataManager.create(RepairClaim.class);
        claim.setNumber("ТЗ-" + System.nanoTime());
        claim.setWagon(anyWagon());
        claim.setDetachmentStation(anyStation());
        claim.setDetachmentDate(LocalDate.now().minusDays(1));
        claim.setDepot(anyDepot());
        claim.setGuarantee(false);
        claim.setStatus(status);
        return claim;
    }

    private Wagon anyWagon() {
        return dataManager.load(Wagon.class).all().maxResults(1).list().getFirst();
    }

    private Station anyStation() {
        return dataManager.load(Station.class).all().maxResults(1).list().getFirst();
    }

    private Depot anyDepot() {
        return dataManager.load(Depot.class).all().maxResults(1).list().getFirst();
    }

    @AfterEach
    void tearDown() {
        claims.forEach(claim -> dataManager.load(RepairClaim.class)
                .id(claim.getId())
                .optional()
                .ifPresent(dataManager::remove));
        claims.clear();
    }
}
