package com.company.wagonrepair.ai;

import com.company.wagonrepair.WagonRepairApplication;
import com.company.wagonrepair.ai.links.EntityLinks;
import com.company.wagonrepair.ai.rag.ClaimContextBuilder;
import com.company.wagonrepair.ai.rag.KnowledgeHit;
import com.company.wagonrepair.ai.rag.KnowledgeIndex;
import com.company.wagonrepair.entity.KnowledgeArticle;
import com.company.wagonrepair.entity.Repair;
import com.company.wagonrepair.entity.TechClaim;
import com.company.wagonrepair.entity.TechClaimStage;
import com.company.wagonrepair.entity.User;
import com.company.wagonrepair.service.KnowledgeBaseService;
import io.jmix.core.AccessManager;
import io.jmix.core.UnconstrainedDataManager;
import io.jmix.core.security.SystemAuthenticator;
import io.jmix.flowui.accesscontext.UiShowViewContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * ИИ поверх базы знаний: учебные статьи на месте и находятся, инструменты ассистента
 * отвечают со ссылками, ссылки ставятся только на записи, которые пользователь видит,
 * экраны ИИ открыты дирекции, юристу и администратору.
 */
@SpringBootTest(classes = WagonRepairApplication.class)
@ActiveProfiles("test")
public class AiKnowledgeIntegrationTest {

    @Autowired
    KnowledgeBaseService knowledgeBaseService;
    @Autowired
    KnowledgeIndex knowledgeIndex;
    @Autowired
    KnowledgeSearchTool knowledgeSearchTool;
    @Autowired
    TechClaimStageDeadlineTool deadlineTool;
    @Autowired
    EntityLinks entityLinks;
    @Autowired
    ClaimContextBuilder claimContextBuilder;
    @Autowired
    UnconstrainedDataManager dataManager;
    @Autowired
    SystemAuthenticator systemAuthenticator;
    @Autowired
    AccessManager accessManager;

    private final List<UUID> createdClaims = new ArrayList<>();
    private TechClaim ownClaim;
    private TechClaim foreignClaim;

    @BeforeEach
    void setUp() {
        systemAuthenticator.runWithSystem(() -> {
            knowledgeBaseService.seedIfEmpty();
            knowledgeBaseService.rebuildIndex();
            ownClaim = createClaim("ПР-9901", depotIdOf("depot1"));
            foreignClaim = createClaim("ПР-9902", depotIdOf("depot2"));
        });
    }

    @AfterEach
    void tearDown() {
        systemAuthenticator.runWithSystem(() -> createdClaims.forEach(id ->
                dataManager.load(TechClaim.class).id(id).optional().ifPresent(dataManager::remove)));
        createdClaims.clear();
    }

    @Test
    void seededArticlesAreIndexedAndFound() {
        long articles = dataManager.loadValue("select count(a) from wr_KnowledgeArticle a", Long.class).one();
        assertThat(articles).isGreaterThanOrEqualTo(8);
        // в тестах эмбеддинги выключены: индекс ищет по словам
        assertThat(knowledgeIndex.getMode()).isEqualTo(KnowledgeIndex.Mode.KEYWORD);

        List<KnowledgeHit> hits = knowledgeIndex.search("сколько дней длится согласование претензии дирекцией", 3);

        assertThat(hits).extracting(KnowledgeHit::title).contains("Регламент претензионной работы с депо");
    }

    @Test
    void knowledgeToolAnswersWithArticleLinks() {
        String answer = systemAuthenticator.withUser("lawyer",
                () -> knowledgeSearchTool.searchKnowledgeBase("гарантийный срок после деповского ремонта",
                        new ToolContext(Map.of())));

        assertThat(answer).contains("[Гарантия на деповской ремонт](/knowledgeArticles/");
    }

    @Test
    void deadlineToolAnswerLinksClaims() {
        String answer = systemAuthenticator.withUser("lawyer",
                () -> deadlineTool.findClaimsWithDueStage(7, new ToolContext(Map.of())));

        assertThat(answer).contains("[ПР-9901](/techClaims/" + ownClaim.getId() + ")");
    }

    @Test
    void linksAreBuiltOnlyForRecordsTheUserCanSee() {
        Map<String, String> depotLinks = systemAuthenticator.withUser("depot1", entityLinks::visibleLinks);
        Map<String, String> lawyerLinks = systemAuthenticator.withUser("lawyer", entityLinks::visibleLinks);

        assertThat(depotLinks).containsEntry("ПР-9901", "/techClaims/" + ownClaim.getId());
        assertThat(depotLinks).as("претензия чужого депо").doesNotContainKey("ПР-9902");
        assertThat(lawyerLinks).containsKeys("ПР-9901", "ПР-9902");
    }

    @Test
    void claimContextHasClaimDataForTheModel() {
        String context = systemAuthenticator.withUser("lawyer", () -> claimContextBuilder.describe(ownClaim.getId()));

        assertThat(context).contains("ПР-9901", "Согласование", "12345.00", "Исходный ремонт");
    }

    @Test
    void aiViewsAreOpenOnlyToDirectorLawyerAndAdmin() {
        for (String viewId : new String[]{"wr_KnowledgeAssistantView", "wr_KnowledgeArticle.list", "wr_KnowledgeArticle.detail"}) {
            for (String username : new String[]{"director", "lawyer", "admin"}) {
                assertThat(canOpen(username, viewId)).as("%s: %s", username, viewId).isTrue();
            }
            for (String username : new String[]{"depot1", "depot2"}) {
                assertThat(canOpen(username, viewId)).as("%s: %s", username, viewId).isFalse();
            }
        }
    }

    private boolean canOpen(String username, String viewId) {
        return systemAuthenticator.withUser(username, () -> {
            UiShowViewContext context = new UiShowViewContext(viewId);
            accessManager.applyRegisteredConstraints(context);
            return context.isPermitted();
        });
    }

    private TechClaim createClaim(String number, UUID depotId) {
        List<Repair> repairs = dataManager.load(Repair.class)
                .query("select r from wr_Repair r where r.depot.id = :depotId")
                .parameter("depotId", depotId)
                .fetchPlan(fp -> fp.addFetchPlan("_base").add("depot", d -> d.add("contractor")))
                .maxResults(2)
                .list();
        assertThat(repairs).as("ремонты депо").isNotEmpty();
        TechClaim claim = dataManager.create(TechClaim.class);
        claim.setNumber(number);
        claim.setOriginalRepair(repairs.get(0));
        claim.setRepeatedRepair(repairs.get(repairs.size() - 1));
        claim.setContractor(repairs.get(0).getDepot().getContractor());
        claim.setStage(TechClaimStage.APPROVAL);
        claim.setStageDeadline(LocalDate.now().plusDays(2));
        claim.setAmount(new BigDecimal("12345"));
        TechClaim saved = dataManager.save(claim);
        createdClaims.add(saved.getId());
        return saved;
    }

    private UUID depotIdOf(String username) {
        return dataManager.load(User.class)
                .query("select u from wr_User u where u.username = :username")
                .parameter("username", username)
                .fetchPlan(fp -> fp.add("depot"))
                .one()
                .getDepot()
                .getId();
    }
}
