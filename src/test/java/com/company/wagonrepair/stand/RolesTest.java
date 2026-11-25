package com.company.wagonrepair.stand;

import com.company.wagonrepair.entity.Repair;
import com.company.wagonrepair.entity.RepairClaim;
import com.company.wagonrepair.entity.TechClaim;
import com.company.wagonrepair.entity.User;
import io.jmix.core.DataManager;
import io.jmix.core.UnconstrainedDataManager;
import io.jmix.core.security.SystemAuthenticator;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Учебные пользователи: сотрудник депо видит только своё депо, дирекция - всё.
 */
@SpringBootTest
@ActiveProfiles("test")
public class RolesTest {

    @Autowired
    DataManager dataManager;
    @Autowired
    UnconstrainedDataManager unconstrainedDataManager;
    @Autowired
    SystemAuthenticator systemAuthenticator;

    @Test
    void depotEmployeeSeesOnlyOwnDepot() {
        User depot1 = unconstrainedDataManager.load(User.class)
                .query("select u from wr_User u where u.username = 'depot1'")
                .fetchPlan(fp -> fp.addFetchPlan("_base").add("depot"))
                .one();

        List<Repair> repairs = systemAuthenticator.withUser("depot1",
                () -> dataManager.load(Repair.class).all().fetchPlan(fp -> fp.add("depot")).list());
        assertThat(repairs).isNotEmpty();
        assertThat(repairs).allMatch(r -> r.getDepot().getId().equals(depot1.getDepot().getId()));

        long allClaims = unconstrainedDataManager.loadValue("select count(c) from wr_RepairClaim c", Long.class).one();
        List<RepairClaim> ownClaims = systemAuthenticator.withUser("depot1",
                () -> dataManager.load(RepairClaim.class).all().list());
        assertThat(ownClaims.size()).isLessThan((int) allClaims);
    }

    @Test
    void directorateSeesAllClaims() {
        long all = unconstrainedDataManager.loadValue("select count(c) from wr_TechClaim c", Long.class).one();
        List<TechClaim> seen = systemAuthenticator.withUser("director",
                () -> dataManager.load(TechClaim.class).all().list());
        assertThat(seen).hasSize((int) all);
    }
}
