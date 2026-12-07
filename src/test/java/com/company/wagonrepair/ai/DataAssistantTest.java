package com.company.wagonrepair.ai;

import com.company.wagonrepair.WagonRepairApplication;
import com.company.wagonrepair.entity.Repair;
import com.company.wagonrepair.entity.TechClaim;
import com.company.wagonrepair.entity.TechClaimStage;
import com.company.wagonrepair.entity.User;
import io.jmix.aitools.tool.AiToolRegistry;
import io.jmix.aitoolsflowui.view.chathub.AiChatHubView;
import io.jmix.core.AccessManager;
import io.jmix.core.UnconstrainedDataManager;
import io.jmix.core.security.SystemAuthenticator;
import io.jmix.flowui.accesscontext.UiShowViewContext;
import io.jmix.flowui.view.ViewInfo;
import io.jmix.flowui.view.ViewRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Ассистент по данным: инструмент по срокам этапа претензий работает в правах
 * пользователя (включая ограничение по своему депо), а экран чата открыт только
 * дирекции, юристу и администратору.
 */
@SpringBootTest(classes = WagonRepairApplication.class)
@ActiveProfiles("test")
public class DataAssistantTest {

    private static final String TOOL_NAME = "findClaimsWithDueStage";

    @Autowired
    AiToolRegistry aiToolRegistry;

    @Autowired
    TechClaimStageDeadlineTool tool;

    @Autowired
    UnconstrainedDataManager unconstrainedDataManager;

    @Autowired
    SystemAuthenticator systemAuthenticator;

    @Autowired
    ViewRegistry viewRegistry;

    @Autowired
    AccessManager accessManager;

    private final List<UUID> createdClaimIds = new ArrayList<>();

    private String overdueNumber;
    private String soonNumber;
    private String laterNumber;
    private String satisfiedNumber;
    private String foreignNumber;

    @BeforeEach
    void setUp() {
        systemAuthenticator.runWithSystem(this::prepareData);
    }

    @AfterEach
    void tearDown() {
        systemAuthenticator.runWithSystem(this::removeData);
    }

    @Test
    void toolIsRegistered() {
        assertThat(aiToolRegistry.findByName(TOOL_NAME)).isPresent();
    }

    @Test
    void lawyerAndDirectorSeeOverdueAndSoonClaims() {
        for (String username : new String[]{"lawyer", "director"}) {
            String answer = ask(username, null);

            assertThat(answer).as("%s: просроченная претензия", username).contains(overdueNumber);
            assertThat(answer).as("%s: срок через 5 дней", username).contains(soonNumber);
            assertThat(answer).as("%s: срок через 10 дней", username).doesNotContain(laterNumber);
            assertThat(answer).as("%s: удовлетворённая претензия", username).doesNotContain(satisfiedNumber);
            assertThat(answer).as("%s: порядок по сроку", username)
                    .containsSubsequence(overdueNumber, soonNumber);
        }
    }

    @Test
    void horizonWidensTheResult() {
        String answer = ask("lawyer", 30);
        assertThat(answer).contains(overdueNumber, soonNumber, laterNumber);
        assertThat(answer).doesNotContain(satisfiedNumber);
        assertThat(answer).containsSubsequence(overdueNumber, soonNumber, laterNumber);
    }

    @Test
    void negativeDaysBehavesAsDefault() {
        String defaultAnswer = ask("lawyer", null);
        String negativeAnswer = ask("lawyer", -1);
        assertThat(negativeAnswer).isEqualTo(defaultAnswer);
        assertThat(negativeAnswer).doesNotContain(laterNumber);
    }

    @Test
    void depotEmployeeDoesNotSeeForeignClaim() {
        String answer = ask("depot1", null);
        assertThat(answer).contains(overdueNumber, soonNumber);
        assertThat(answer).as("претензия чужого депо").doesNotContain(foreignNumber);
    }

    @Test
    void chatViewIsAllowedOnlyToDirectorLawyerAndAdmin() {
        String hubViewId = viewRegistry.getViewInfos().stream()
                .filter(info -> AiChatHubView.class.equals(info.getControllerClass()))
                .map(ViewInfo::getId)
                .findFirst()
                .orElseThrow(() -> new AssertionError("экран чата не зарегистрирован"));

        for (String username : new String[]{"director", "lawyer", "admin"}) {
            assertThat(canOpen(username, hubViewId)).as("%s: экран чата", username).isTrue();
        }
        for (String username : new String[]{"depot1", "depot2"}) {
            assertThat(canOpen(username, hubViewId)).as("%s: экран чата", username).isFalse();
        }
    }

    private String ask(String username, Integer days) {
        return systemAuthenticator.withUser(username,
                () -> tool.findClaimsWithDueStage(days, new ToolContext(Map.of())));
    }

    private boolean canOpen(String username, String viewId) {
        return systemAuthenticator.withUser(username, () -> {
            UiShowViewContext context = new UiShowViewContext(viewId);
            accessManager.applyRegisteredConstraints(context);
            return context.isPermitted();
        });
    }

    private void prepareData() {
        UUID depot1Id = depotIdOf("depot1");
        UUID depot2Id = depotIdOf("depot2");

        List<Repair> ownRepairs = repairsOfDepot(depot1Id, 2);
        List<Repair> foreignRepairs = repairsOfDepot(depot2Id, 2);
        assertThat(ownRepairs).as("ремонты депо depot1").isNotEmpty();
        assertThat(foreignRepairs).as("ремонты депо depot2").isNotEmpty();

        LocalDate today = LocalDate.now();
        overdueNumber = createClaim("Т-001", ownRepairs, TechClaimStage.APPROVAL, today.minusDays(3));
        soonNumber = createClaim("Т-002", ownRepairs, TechClaimStage.APPROVAL, today.plusDays(5));
        laterNumber = createClaim("Т-003", ownRepairs, TechClaimStage.APPROVAL, today.plusDays(10));
        satisfiedNumber = createClaim("Т-004", ownRepairs, TechClaimStage.SATISFIED, today.minusDays(3));
        foreignNumber = createClaim("Т-005", foreignRepairs, TechClaimStage.APPROVAL, today.plusDays(5));
    }

    private String createClaim(String number, List<Repair> repairs, TechClaimStage stage, LocalDate deadline) {
        Repair original = repairs.get(0);
        Repair repeated = repairs.size() > 1 ? repairs.get(1) : original;

        TechClaim claim = unconstrainedDataManager.create(TechClaim.class);
        claim.setNumber(number);
        claim.setOriginalRepair(original);
        claim.setRepeatedRepair(repeated);
        claim.setContractor(original.getDepot().getContractor());
        claim.setStage(stage);
        claim.setStageDeadline(deadline);
        UUID id = unconstrainedDataManager.save(claim).getId();
        createdClaimIds.add(id);
        return number;
    }

    private void removeData() {
        for (UUID id : createdClaimIds) {
            unconstrainedDataManager.load(TechClaim.class).id(id).optional()
                    .ifPresent(unconstrainedDataManager::remove);
        }
        createdClaimIds.clear();
    }

    private UUID depotIdOf(String username) {
        return unconstrainedDataManager.load(User.class)
                .query("select u from wr_User u where u.username = :username")
                .parameter("username", username)
                .fetchPlan(fp -> fp.add("depot"))
                .one()
                .getDepot()
                .getId();
    }

    private List<Repair> repairsOfDepot(UUID depotId, int maxResults) {
        return unconstrainedDataManager.load(Repair.class)
                .query("select r from wr_Repair r where r.depot.id = :depotId")
                .parameter("depotId", depotId)
                .maxResults(maxResults)
                .list();
    }
}
