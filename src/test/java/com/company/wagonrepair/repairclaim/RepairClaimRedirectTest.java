package com.company.wagonrepair.repairclaim;

import com.company.wagonrepair.entity.Depot;
import com.company.wagonrepair.entity.RepairClaim;
import com.company.wagonrepair.entity.RepairClaimStatus;
import com.company.wagonrepair.entity.Station;
import com.company.wagonrepair.entity.Wagon;
import com.company.wagonrepair.service.RepairClaimRedirectService;
import com.company.wagonrepair.test_support.AuthenticatedAsAdmin;
import io.jmix.core.DataManager;
import io.jmix.core.security.SystemAuthenticator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Перенаправление заявки в другое депо: новую и принятую можно, взятую в работу нельзя,
 * в то же депо - нельзя.
 */
@SpringBootTest
@ActiveProfiles("test")
@ExtendWith(AuthenticatedAsAdmin.class)
public class RepairClaimRedirectTest {

    @Autowired
    DataManager dataManager;

    @Autowired
    RepairClaimRedirectService redirectService;

    @Autowired
    SystemAuthenticator systemAuthenticator;

    private UUID claimId;

    @Test
    void newClaimIsRedirected() {
        List<Depot> depots = depots();
        RepairClaim claim = createClaim(depots.get(0), RepairClaimStatus.NEW);

        assertThat(redirectService.checkRedirect(claim, depots.get(1))).isNull();
        redirectService.redirect(claim, depots.get(1));

        RepairClaim reloaded = dataManager.load(RepairClaim.class).id(claimId).one();
        assertThat(reloaded.getDepot()).isEqualTo(depots.get(1));
    }

    @Test
    void claimInWorkIsNotRedirected() {
        List<Depot> depots = depots();
        RepairClaim claim = createClaim(depots.get(0), RepairClaimStatus.IN_WORK);

        assertThat(redirectService.checkRedirect(claim, depots.get(1))).contains("В работе");
        assertThatThrownBy(() -> redirectService.redirect(claim, depots.get(1)))
                .isInstanceOf(IllegalStateException.class);

        RepairClaim reloaded = dataManager.load(RepairClaim.class).id(claimId).one();
        assertThat(reloaded.getDepot()).isEqualTo(depots.get(0));
    }

    @Test
    void sameDepotIsRejected() {
        List<Depot> depots = depots();
        RepairClaim claim = createClaim(depots.get(0), RepairClaimStatus.ACCEPTED);

        assertThat(redirectService.checkRedirect(claim, depots.get(0))).isNotNull();
        assertThat(redirectService.checkRedirect(claim, null)).isNotNull();
    }

    @Test
    void onlyUsersWhoMayUpdateClaimsCanRedirect() {
        assertThat(redirectService.canRedirect()).isTrue();
        // у дирекции заявки только на чтение
        assertThat(systemAuthenticator.withUser("director", redirectService::canRedirect)).isFalse();
    }

    private List<Depot> depots() {
        return dataManager.load(Depot.class).query("select d from wr_Depot d order by d.code")
                .maxResults(2).list();
    }

    private RepairClaim createClaim(Depot depot, RepairClaimStatus status) {
        RepairClaim claim = dataManager.create(RepairClaim.class);
        claim.setNumber("ТП-" + System.nanoTime());
        claim.setWagon(dataManager.load(Wagon.class).all().maxResults(1).list().getFirst());
        claim.setDetachmentStation(dataManager.load(Station.class).all().maxResults(1).list().getFirst());
        claim.setDetachmentDate(LocalDate.now().minusDays(1));
        claim.setDepot(depot);
        claim.setGuarantee(false);
        claim.setStatus(status);
        RepairClaim saved = dataManager.save(claim);
        claimId = saved.getId();
        return saved;
    }

    @AfterEach
    void tearDown() {
        if (claimId != null) {
            dataManager.load(RepairClaim.class).id(claimId).optional().ifPresent(dataManager::remove);
            claimId = null;
        }
    }
}
