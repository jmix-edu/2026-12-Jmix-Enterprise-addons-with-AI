package com.company.wagonrepair.process;

import com.company.wagonrepair.WagonRepairApplication;
import com.company.wagonrepair.entity.Depot;
import com.company.wagonrepair.entity.Repair;
import com.company.wagonrepair.entity.RepairClaim;
import com.company.wagonrepair.entity.RepairKind;
import com.company.wagonrepair.entity.Station;
import com.company.wagonrepair.entity.TechClaim;
import com.company.wagonrepair.entity.TechClaimStage;
import com.company.wagonrepair.entity.User;
import com.company.wagonrepair.entity.Wagon;
import com.company.wagonrepair.service.WarrantyReturnService;
import com.company.wagonrepair.test_support.AuthenticatedAsAdmin;
import com.company.wagonrepair.test_support.BpmOutcomes;
import com.company.wagonrepair.view.repairclaim.RepairClaimDetailView;
import io.jmix.core.DataManager;
import io.jmix.core.Id;
import io.jmix.core.security.SystemAuthenticator;
import io.jmix.flowui.kit.component.button.JmixButton;
import io.jmix.tabbedmode.ViewBuilders;
import io.jmix.tabbedmode.testassist.TabbedModeTestAssistConfiguration;
import io.jmix.tabbedmode.testassist.UiTest;
import io.jmix.tabbedmode.testassist.UiTestUtils;
import org.flowable.engine.HistoryService;
import org.flowable.engine.ManagementService;
import org.flowable.engine.RuntimeService;
import org.flowable.engine.TaskService;
import org.flowable.engine.runtime.ProcessInstance;
import org.flowable.job.api.Job;
import org.flowable.task.api.Task;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static com.company.wagonrepair.service.WarrantyReturnService.PROCESS_KEY;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * «Гарантийный возврат»: параллельно депо подтверждает дефект и процесс ищет
 * договор (асинхронно); нет договора - ошибка процесса обрывает обе ветки;
 * дефект подтверждён - претензия и вызов процесса «Претензия депо».
 * <p>
 * Исполнитель заданий выключен: асинхронную проверку договора тест выполняет
 * сам, как это сделал бы исполнитель.
 */
@UiTest
@SpringBootTest(classes = {WagonRepairApplication.class, TabbedModeTestAssistConfiguration.class})
@ExtendWith(AuthenticatedAsAdmin.class)
@ActiveProfiles("test")
@TestPropertySource(properties = "flowable.async-executor-activate=false")
public class WarrantyReturnProcessTest {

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
    ManagementService managementService;
    @Autowired
    SystemAuthenticator systemAuthenticator;
    @Autowired
    WarrantyReturnService warrantyReturn;
    @Autowired
    ViewBuilders viewBuilders;

    private final List<Object> created = new ArrayList<>();
    private final List<String> businessKeys = new ArrayList<>();

    @Test
    void confirmedDefectWithContractStartsClaimProcess() {
        RepairClaim claim = guaranteeClaim(RepairKind.DEP);
        warrantyReturn.start(claim);

        Task confirm = task(claim.getNumber(), "confirmDefect");
        assertThat(confirm.getName()).contains(claim.getNumber());
        assertThat(candidates(confirm)).contains("depot1");

        runContractCheck(claim);
        assertThat(variable(claim, "contractNumber")).as("номер договора").isNotNull();

        complete(confirm, "confirm", "depot1");

        TechClaim techClaim = dataManager.load(TechClaim.class)
                .query("e.number = ?1", WarrantyReturnService.CLAIM_NUMBER_PREFIX + claim.getNumber())
                .fetchPlan(plan -> plan.addFetchPlan("_base").add("originalRepair").add("repeatedRepair"))
                .one();
        created.addFirst(techClaim);
        businessKeys.add(techClaim.getNumber());
        assertThat(techClaim.getStage()).isEqualTo(TechClaimStage.PREPARATION);
        assertThat(techClaim.getOriginalRepair()).isEqualTo(claim.getPreviousRepair());
        assertThat(techClaim.getAmount()).isEqualByComparingTo("120000");

        ProcessInstance subProcess = runtimeService.createProcessInstanceQuery()
                .processDefinitionKey("tech-claim")
                .processInstanceBusinessKey(techClaim.getNumber())
                .singleResult();
        assertThat(subProcess).as("вызванный процесс претензии").isNotNull();
        assertThat(subProcess.getSuperExecutionId()).isNotNull();
        assertThat(candidates(task(techClaim.getNumber(), "prepareClaim"))).contains("lawyer");

        complete(task(techClaim.getNumber(), "prepareClaim"), null, "lawyer");
        Task approve = taskService.createTaskQuery()
                .processInstanceBusinessKey(techClaim.getNumber())
                .taskDefinitionKey("approveClaim")
                .singleResult();
        if (approve != null) {
            complete(approve, "approve", "director");
        }
        complete(task(techClaim.getNumber(), "recordAnswer"), "satisfied", "lawyer");

        assertThat(instances(claim)).as("после претензии гарантийный возврат завершён").isZero();
        assertFinished(claim, "claimClosedEnd");
    }

    @Test
    void deniedDefectEndsWithoutClaim() {
        RepairClaim claim = guaranteeClaim(RepairKind.DEP);
        warrantyReturn.start(claim);
        runContractCheck(claim);

        complete(task(claim.getNumber(), "confirmDefect"), "deny", "depot1");

        assertThat(instances(claim)).isZero();
        assertFinished(claim, "defectDeniedEnd");
        assertThat(techClaimOf(claim)).isEmpty();
    }

    @Test
    void missingContractStopsBothBranches() {
        RepairClaim claim = guaranteeClaim(RepairKind.TR1);
        warrantyReturn.start(claim);
        assertThat(task(claim.getNumber(), "confirmDefect")).isNotNull();

        runContractCheck(claim);

        assertThat(instances(claim)).isZero();
        assertFinished(claim, "noContractEnd");
        assertThat(taskService.createTaskQuery().processInstanceBusinessKey(claim.getNumber()).count())
                .as("задача депо снята вместе с подпроцессом")
                .isZero();
        assertThat(techClaimOf(claim)).isEmpty();
    }

    @Test
    void cannotStartTwiceOrForPlainClaim() {
        RepairClaim claim = guaranteeClaim(RepairKind.DEP);
        assertThat(warrantyReturn.whyCannotStart(claim)).isNull();

        warrantyReturn.start(claim);
        assertThat(warrantyReturn.whyCannotStart(claim)).isEqualTo("Гарантийный возврат уже идёт");

        RepairClaim plain = guaranteeClaim(RepairKind.DEP);
        plain.setGuarantee(false);
        plain = dataManager.save(plain);
        assertThat(warrantyReturn.whyCannotStart(plain)).isEqualTo("Заявка не гарантийная");
    }

    @Test
    void buttonVisibleOnlyForGuaranteeClaim() {
        RepairClaim claim = guaranteeClaim(RepairKind.DEP);
        JmixButton button = startButton(claim);
        assertThat(button.isVisible()).isTrue();
        assertThat(button.isEnabled()).isTrue();

        warrantyReturn.start(claim);
        JmixButton afterStart = startButton(claim);
        assertThat(afterStart.isEnabled()).isFalse();

        claim = dataManager.load(RepairClaim.class).id(claim.getId()).one();
        claim.setGuarantee(false);
        claim = dataManager.save(claim);
        assertThat(startButton(claim).isVisible()).isFalse();
    }

    // --- данные и шаги

    /** Гарантийная заявка в депо пользователя depot1: прошлый ремонт там же, повторный ремонт по заявке. */
    private RepairClaim guaranteeClaim(RepairKind previousKind) {
        Depot depot = dataManager.load(User.class)
                .query("e.username = ?1", "depot1")
                .fetchPlan(plan -> plan.add("depot"))
                .one()
                .getDepot();
        Wagon wagon = dataManager.load(Wagon.class).all().maxResults(1).one();
        Station station = dataManager.load(Station.class).all().maxResults(1).one();
        String suffix = COUNTER.incrementAndGet() + "-" + System.nanoTime() % 10_000;

        Repair previous = dataManager.create(Repair.class);
        previous.setNumber("ГР-" + suffix);
        previous.setWagon(wagon);
        previous.setDepot(depot);
        previous.setRepairKind(previousKind);
        previous.setStartDate(LocalDate.of(2026, 6, 1));
        previous.setEndDate(LocalDate.of(2026, 6, 10));
        previous = dataManager.save(previous);

        RepairClaim claim = dataManager.create(RepairClaim.class);
        claim.setNumber("ГВ-" + suffix);
        claim.setWagon(wagon);
        claim.setDetachmentStation(station);
        claim.setDetachmentDate(LocalDate.of(2026, 7, 1));
        claim.setDepot(depot);
        claim.setGuarantee(true);
        claim.setPreviousRepair(previous);
        claim = dataManager.save(claim);

        Repair repeated = dataManager.create(Repair.class);
        repeated.setNumber("ГРП-" + suffix);
        repeated.setWagon(wagon);
        repeated.setDepot(depot);
        repeated.setRepairClaim(claim);
        repeated.setRepairKind(RepairKind.TR2);
        repeated.setStartDate(LocalDate.of(2026, 7, 2));
        repeated.setCost(new BigDecimal("120000"));
        repeated = dataManager.save(repeated);

        created.addFirst(previous);
        created.addFirst(claim);
        created.addFirst(repeated);
        businessKeys.add(claim.getNumber());
        return claim;
    }

    private JmixButton startButton(RepairClaim claim) {
        viewBuilders.detail(UiTestUtils.getCurrentView(), RepairClaim.class, RepairClaimDetailView.class)
                .editEntity(dataManager.load(RepairClaim.class).id(claim.getId()).one())
                .open();
        RepairClaimDetailView view = UiTestUtils.getCurrentView();
        return UiTestUtils.getComponent(view, "startWarrantyButton");
    }

    private void runContractCheck(RepairClaim claim) {
        ProcessInstance instance = instance(claim);
        Job job = managementService.createJobQuery().processInstanceId(instance.getId()).singleResult();
        assertThat(job).as("асинхронная проверка договора").isNotNull();
        managementService.executeJob(job.getId());
    }

    private ProcessInstance instance(RepairClaim claim) {
        return runtimeService.createProcessInstanceQuery()
                .processDefinitionKey(PROCESS_KEY)
                .processInstanceBusinessKey(claim.getNumber())
                .singleResult();
    }

    private Object variable(RepairClaim claim, String name) {
        return runtimeService.getVariable(instance(claim).getId(), name);
    }

    private long instances(RepairClaim claim) {
        return runtimeService.createProcessInstanceQuery()
                .processDefinitionKey(PROCESS_KEY)
                .processInstanceBusinessKey(claim.getNumber())
                .count();
    }

    private List<TechClaim> techClaimOf(RepairClaim claim) {
        return dataManager.load(TechClaim.class)
                .query("e.number = ?1", WarrantyReturnService.CLAIM_NUMBER_PREFIX + claim.getNumber())
                .list();
    }

    private void assertFinished(RepairClaim claim, String activityId) {
        String instanceId = historyService.createHistoricProcessInstanceQuery()
                .processDefinitionKey(PROCESS_KEY)
                .processInstanceBusinessKey(claim.getNumber())
                .singleResult()
                .getId();
        assertThat(historyService.createHistoricActivityInstanceQuery()
                .processInstanceId(instanceId)
                .activityId(activityId)
                .finished()
                .count())
                .as("пройден элемент %s", activityId)
                .isPositive();
    }

    private Task task(String businessKey, String taskKey) {
        Task task = taskService.createTaskQuery()
                .processInstanceBusinessKey(businessKey)
                .taskDefinitionKey(taskKey)
                .singleResult();
        assertThat(task).as("активная задача %s", taskKey).isNotNull();
        return task;
    }

    private List<String> candidates(Task task) {
        return taskService.getIdentityLinksForTask(task.getId()).stream()
                .filter(link -> "candidate".equals(link.getType()))
                .map(link -> link.getUserId())
                .toList();
    }

    private void complete(Task task, String outcome, String user) {
        systemAuthenticator.runWithUser(user, () -> taskService.complete(task.getId(), outcome == null
                ? Map.of()
                : BpmOutcomes.of(task.getTaskDefinitionKey(), outcome, user)));
    }

    @AfterEach
    void tearDown() {
        for (String key : businessKeys) {
            for (ProcessInstance instance : runtimeService.createProcessInstanceQuery()
                    .processInstanceBusinessKey(key).list()) {
                if (instance.getSuperExecutionId() == null) {
                    runtimeService.deleteProcessInstance(instance.getId(), "test cleanup");
                }
            }
        }
        for (String key : businessKeys) {
            historyService.createHistoricProcessInstanceQuery()
                    .processInstanceBusinessKey(key)
                    .list()
                    .forEach(instance -> historyService.deleteHistoricProcessInstance(instance.getId()));
        }
        // по идентификатору: процесс мог поменять претензию, версия в тесте устарела
        for (Object entity : created) {
            dataManager.remove(Id.of(entity));
        }
        created.clear();
        businessKeys.clear();
    }
}
