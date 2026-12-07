package com.company.wagonrepair.techclaim;

import com.company.wagonrepair.WagonRepairApplication;
import com.company.wagonrepair.entity.Contractor;
import com.company.wagonrepair.entity.Repair;
import com.company.wagonrepair.entity.TechClaim;
import com.company.wagonrepair.entity.TechClaimStage;
import com.company.wagonrepair.security.DirectorateRole;
import com.company.wagonrepair.security.LawyerRole;
import com.company.wagonrepair.service.TechClaimUserProvider;
import com.company.wagonrepair.test_support.AuthenticatedAsAdmin;
import com.company.wagonrepair.view.techclaim.TechClaimDetailView;
import io.jmix.bpm.data.outcome.Outcome;
import io.jmix.bpm.data.outcome.OutcomesContainer;
import io.jmix.bpmflowui.security.role.BpmProcessActorRole;
import io.jmix.core.DataManager;
import io.jmix.core.security.SystemAuthenticator;
import io.jmix.flowui.kit.component.button.JmixButton;
import io.jmix.tabbedmode.ViewBuilders;
import io.jmix.tabbedmode.testassist.TabbedModeTestAssistConfiguration;
import io.jmix.tabbedmode.testassist.UiTest;
import io.jmix.tabbedmode.testassist.UiTestUtils;
import org.flowable.engine.HistoryService;
import org.flowable.engine.RuntimeService;
import org.flowable.engine.TaskService;
import org.flowable.engine.runtime.ProcessInstance;
import org.flowable.task.api.Task;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Процесс «Претензия депо»: этапы меняет сам процесс, задачи групповые для
 * юристов и дирекции, кнопка запуска блокируется при активном экземпляре.
 */
@UiTest
@SpringBootTest(classes = {WagonRepairApplication.class, TabbedModeTestAssistConfiguration.class})
@ExtendWith(AuthenticatedAsAdmin.class)
@ActiveProfiles("test")
public class TechClaimProcessTest {

    private static final String PROCESS_KEY = "tech-claim";
    private static final AtomicInteger COUNTER = new AtomicInteger();

    @Autowired
    DataManager dataManager;

    @Autowired
    RuntimeService runtimeService;

    @Autowired
    TaskService taskService;

    @Autowired
    HistoryService historyService;

    @Autowired
    SystemAuthenticator systemAuthenticator;

    @Autowired
    TechClaimUserProvider userProvider;

    @Autowired
    ViewBuilders viewBuilders;

    private final List<String> numbers = new ArrayList<>();

    @Test
    void userProviderSplitsLawyersAndDirectors() {
        assertThat(userProvider.lawyers())
                .contains("lawyer")
                .doesNotContain("director");
        assertThat(userProvider.directors())
                .contains("director")
                .doesNotContain("lawyer");
    }

    @Test
    void rolesAllowBpmTasks() {
        assertThat(BpmProcessActorRole.class.isAssignableFrom(LawyerRole.class)).isTrue();
        assertThat(BpmProcessActorRole.class.isAssignableFrom(DirectorateRole.class)).isTrue();
    }

    @Test
    void processGoesThroughStagesAndFinishesSatisfied() {
        TechClaim claim = newClaim();
        String number = claim.getNumber();

        startProcess(claim, "lawyer");

        assertThat(runtimeService.createProcessInstanceQuery()
                .processInstanceBusinessKey(number).count()).isEqualTo(1);
        assertThat(stageOf(claim)).isEqualTo(TechClaimStage.PREPARATION);
        assertActiveTask(number, "prepareClaim", "lawyer");

        complete(number, "prepareClaim", null, "lawyer");
        assertThat(stageOf(claim)).isEqualTo(TechClaimStage.APPROVAL);
        assertActiveTask(number, "approveClaim", "director");

        complete(number, "approveClaim", "return", "director");
        assertThat(stageOf(claim)).isEqualTo(TechClaimStage.PREPARATION);
        assertActiveTask(number, "prepareClaim", "lawyer");

        complete(number, "prepareClaim", null, "lawyer");
        complete(number, "approveClaim", "approve", "director");
        assertThat(stageOf(claim)).isEqualTo(TechClaimStage.SENT);
        assertActiveTask(number, "recordAnswer", "lawyer");

        complete(number, "recordAnswer", "satisfied", "lawyer");
        assertThat(stageOf(claim)).isEqualTo(TechClaimStage.SATISFIED);
        assertThat(runtimeService.createProcessInstanceQuery()
                .processInstanceBusinessKey(number).count()).isZero();
    }

    @Test
    void rejectedAnswerFinishesProcess() {
        TechClaim claim = newClaim();
        String number = claim.getNumber();

        startProcess(claim, "lawyer");
        complete(number, "prepareClaim", null, "lawyer");
        complete(number, "approveClaim", "approve", "director");
        complete(number, "recordAnswer", "rejected", "lawyer");

        assertThat(stageOf(claim)).isEqualTo(TechClaimStage.REJECTED);
        assertThat(runtimeService.createProcessInstanceQuery()
                .processInstanceBusinessKey(number).count()).isZero();
    }

    @Test
    void startButtonIsDisabledWhileProcessIsActive() {
        TechClaim claim = newClaim();
        startProcess(claim, "lawyer");

        TechClaimDetailView view = openDetail(claim);
        JmixButton startProcessButton = UiTestUtils.getComponent(view, "startProcessButton");

        assertThat(startProcessButton).isNotNull();
        assertThat(startProcessButton.isEnabled()).isFalse();
    }

    @Test
    void startButtonIsEnabledWithoutActiveProcess() {
        TechClaim claim = newClaim();

        TechClaimDetailView view = openDetail(claim);
        JmixButton startProcessButton = UiTestUtils.getComponent(view, "startProcessButton");
        assertThat(startProcessButton.isEnabled()).isTrue();

        startProcess(claim, "lawyer");
        complete(claim.getNumber(), "prepareClaim", null, "lawyer");
        complete(claim.getNumber(), "approveClaim", "approve", "director");
        complete(claim.getNumber(), "recordAnswer", "satisfied", "lawyer");

        TechClaimDetailView reopened = openDetail(reload(claim.getId()));
        JmixButton reopenedButton = UiTestUtils.getComponent(reopened, "startProcessButton");
        assertThat(reopenedButton.isEnabled()).isTrue();
    }

    private TechClaimDetailView openDetail(TechClaim claim) {
        viewBuilders.detail(UiTestUtils.getCurrentView(), TechClaim.class, TechClaimDetailView.class)
                .editEntity(claim)
                .open();
        return UiTestUtils.getCurrentView();
    }

    private void startProcess(TechClaim claim, String user) {
        systemAuthenticator.runWithUser(user, () -> runtimeService.startProcessInstanceByKey(
                PROCESS_KEY, claim.getNumber(), Map.of("techClaim", claim)));
    }

    private void complete(String number, String taskKey, String outcome, String user) {
        systemAuthenticator.runWithUser(user, () -> {
            Task task = taskService.createTaskQuery()
                    .processInstanceBusinessKey(number)
                    .taskDefinitionKey(taskKey)
                    .singleResult();
            assertThat(task).as("активная задача %s", taskKey).isNotNull();
            Map<String, Object> variables = outcome == null
                    ? Map.of()
                    : Map.of(taskKey + "_result", outcomes(taskKey, outcome, user));
            taskService.complete(task.getId(), variables);
        });
    }

    /**
     * Так же, как форма задачи: переменная {@code <taskKey>_result} — контейнер
     * исходов, а не строка, иначе условие шлюза не находит метод containsOutcome.
     */
    private OutcomesContainer outcomes(String taskKey, String outcomeId, String user) {
        Outcome outcome = new Outcome();
        outcome.setOutcomeId(outcomeId);
        outcome.setTaskDefinitionKey(taskKey);
        outcome.setUser(user);
        outcome.setDate(new Date());

        OutcomesContainer container = new OutcomesContainer();
        container.setOutcomes(List.of(outcome));
        return container;
    }

    private void assertActiveTask(String number, String taskKey, String candidate) {
        Task task = taskService.createTaskQuery()
                .processInstanceBusinessKey(number)
                .taskDefinitionKey(taskKey)
                .singleResult();
        assertThat(task).as("активная задача %s", taskKey).isNotNull();

        List<String> candidates = taskService.getIdentityLinksForTask(task.getId()).stream()
                .filter(link -> "candidate".equals(link.getType()))
                .map(link -> link.getUserId())
                .toList();
        assertThat(candidates)
                .as("кандидаты задачи %s", taskKey)
                .contains(candidate);
    }

    private TechClaimStage stageOf(TechClaim claim) {
        return reload(claim.getId()).getStage();
    }

    private TechClaim reload(UUID id) {
        return dataManager.load(TechClaim.class).id(id).one();
    }

    private TechClaim newClaim() {
        List<Repair> repairs = dataManager.load(Repair.class).all().maxResults(2).list();
        Contractor contractor = dataManager.load(Contractor.class).all().maxResults(1).list().getFirst();

        TechClaim claim = dataManager.create(TechClaim.class);
        claim.setNumber("Т-" + COUNTER.incrementAndGet() + "-" + System.nanoTime() % 100_000);
        claim.setOriginalRepair(repairs.get(0));
        claim.setRepeatedRepair(repairs.get(1));
        claim.setContractor(contractor);

        TechClaim saved = dataManager.save(claim);
        numbers.add(saved.getNumber());
        return saved;
    }

    @AfterEach
    void tearDown() {
        for (String number : numbers) {
            for (ProcessInstance instance : runtimeService.createProcessInstanceQuery()
                    .processInstanceBusinessKey(number).list()) {
                runtimeService.deleteProcessInstance(instance.getId(), "test cleanup");
            }
            historyService.createHistoricProcessInstanceQuery()
                    .processInstanceBusinessKey(number)
                    .list()
                    .forEach(instance -> historyService.deleteHistoricProcessInstance(instance.getId()));
            dataManager.load(TechClaim.class)
                    .query("e.number = ?1", number)
                    .optional()
                    .ifPresent(dataManager::remove);
        }
        numbers.clear();
    }
}
