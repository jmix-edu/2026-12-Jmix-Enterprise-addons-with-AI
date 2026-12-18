package com.company.wagonrepair.process;

import com.company.wagonrepair.WagonRepairApplication;
import com.company.wagonrepair.entity.Depot;
import com.company.wagonrepair.entity.DocumentPacket;
import com.company.wagonrepair.entity.PacketStatus;
import com.company.wagonrepair.entity.Repair;
import com.company.wagonrepair.entity.User;
import com.company.wagonrepair.security.DepotEmployeeRole;
import com.company.wagonrepair.service.DepotUserProvider;
import com.company.wagonrepair.service.PacketControlService;
import com.company.wagonrepair.service.TechClaimUserProvider;
import com.company.wagonrepair.test_support.AuthenticatedAsAdmin;
import com.company.wagonrepair.test_support.BpmOutcomes;
import io.jmix.bpmflowui.security.role.BpmProcessActorRole;
import io.jmix.core.DataManager;
import io.jmix.core.security.SystemAuthenticator;
import io.jmix.tabbedmode.testassist.TabbedModeTestAssistConfiguration;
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

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static com.company.wagonrepair.service.PacketControlService.PROCESS_KEY;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * «Контроль пакета документов»: процесс стартует сообщением, когда внешняя
 * система переводит пакет в «Отправлен», и ждёт, что придёт раньше - подпись,
 * нарушения или срок. Сообщения шлёт слушатель смены статуса.
 */
@SpringBootTest(classes = {WagonRepairApplication.class, TabbedModeTestAssistConfiguration.class})
@ExtendWith(AuthenticatedAsAdmin.class)
@ActiveProfiles("test")
@TestPropertySource(properties = "flowable.async-executor-activate=false")
public class PacketControlProcessTest {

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
    DepotUserProvider depotUserProvider;
    @Autowired
    TechClaimUserProvider techClaimUserProvider;

    private final List<DocumentPacket> packets = new ArrayList<>();

    @Test
    void depotRoleCanWorkWithTasks() {
        assertThat(BpmProcessActorRole.class.isAssignableFrom(DepotEmployeeRole.class)).isTrue();
    }

    @Test
    void createdAsSentDoesNotStartProcess() {
        DocumentPacket packet = newPacket(PacketStatus.SENT);

        assertThat(instances(packet)).isZero();
    }

    @Test
    void sentStartsProcessThatWaitsForAnswer() {
        DocumentPacket packet = newPacket(PacketStatus.CREATED);

        setStatus(packet, PacketStatus.SENT);

        assertThat(instances(packet)).isEqualTo(1);
        assertWaitsFor(packet, PacketControlService.MSG_SIGNED);
        assertWaitsFor(packet, PacketControlService.MSG_VIOLATIONS);
        assertThat(timerJobs(packet)).hasSize(1);
    }

    @Test
    void signedFinishesProcess() {
        DocumentPacket packet = sentPacket();

        setStatus(packet, PacketStatus.SIGNED);

        assertThat(instances(packet)).isZero();
        assertFinished(packet, "signedEnd");
    }

    @Test
    void violationsGoToDepotAndResendWaitsAgain() {
        DocumentPacket packet = sentPacket();

        setStatus(packet, PacketStatus.VIOLATIONS);

        Task task = task(packet, "fixViolations");
        assertThat(task.getName()).contains(packet.getNumber());
        assertThat(candidates(task)).contains("depot1").doesNotContain("depot2");

        complete(task, "resend", "depot1");

        assertThat(reload(packet).getStatus()).isEqualTo(PacketStatus.SENT);
        assertThat(instances(packet)).as("повторная отправка не запускает второй процесс").isEqualTo(1);
        assertWaitsFor(packet, PacketControlService.MSG_SIGNED);

        setStatus(packet, PacketStatus.SIGNED);

        assertThat(instances(packet)).isZero();
        assertThat(historyService.createHistoricProcessInstanceQuery()
                .processDefinitionKey(PROCESS_KEY)
                .processInstanceBusinessKey(packet.getNumber())
                .count()).isEqualTo(1);
    }

    @Test
    void withdrawEndsProcessAndRejectsPacket() {
        DocumentPacket packet = sentPacket();
        setStatus(packet, PacketStatus.VIOLATIONS);

        complete(task(packet, "fixViolations"), "withdraw", "depot1");

        assertThat(reload(packet).getStatus()).isEqualTo(PacketStatus.REJECTED);
        assertThat(instances(packet)).isZero();
        assertFinished(packet, "withdrawnEnd");
    }

    @Test
    void timeoutRemindsDirectorsAndKeepsWaiting() {
        DocumentPacket packet = sentPacket();

        List<Job> timers = timerJobs(packet);
        assertThat(timers).hasSize(1);
        Job executable = managementService.moveTimerToExecutableJob(timers.getFirst().getId());
        managementService.executeJob(executable.getId());

        assertThat(instances(packet)).isEqualTo(1);
        assertFinished(packet, "notifyNoAnswer");
        assertWaitsFor(packet, PacketControlService.MSG_SIGNED);
        assertThat(timerJobs(packet)).as("новый срок после напоминания").hasSize(1);
    }

    @Test
    void answerWithoutProcessIsIgnored() {
        DocumentPacket packet = newPacket(PacketStatus.SENT);

        setStatus(packet, PacketStatus.SIGNED);

        assertThat(reload(packet).getStatus()).isEqualTo(PacketStatus.SIGNED);
        assertThat(instances(packet)).isZero();
    }

    @Test
    void depotWithoutEmployeesFallsBackToDirectors() {
        List<Depot> depots = dataManager.load(Depot.class).all().list();
        Depot empty = depots.stream()
                .filter(depot -> depotUserProvider.employeesOf(depot).isEmpty())
                .filter(depot -> dataManager.load(Repair.class).query("e.depot = ?1", depot)
                        .maxResults(1).optional().isPresent())
                .findFirst()
                .orElseThrow();

        DocumentPacket packet = newPacket(PacketStatus.CREATED, repairAt(empty));

        assertThat(depotUserProvider.forPacket(packet))
                .containsExactlyInAnyOrderElementsOf(techClaimUserProvider.directors());
    }

    // --- данные и шаги

    private DocumentPacket sentPacket() {
        DocumentPacket packet = newPacket(PacketStatus.CREATED);
        setStatus(packet, PacketStatus.SENT);
        assertThat(instances(packet)).isEqualTo(1);
        return packet;
    }

    private DocumentPacket newPacket(PacketStatus status) {
        Depot depot = dataManager.load(User.class)
                .query("e.username = ?1", "depot1")
                .fetchPlan(plan -> plan.add("depot"))
                .one()
                .getDepot();
        return newPacket(status, repairAt(depot));
    }

    private DocumentPacket newPacket(PacketStatus status, Repair repair) {
        DocumentPacket packet = dataManager.create(DocumentPacket.class);
        packet.setNumber("ПК-" + COUNTER.incrementAndGet() + "-" + System.nanoTime() % 100_000);
        packet.setRepair(repair);
        packet.setStatus(status);
        DocumentPacket saved = dataManager.save(packet);
        packets.add(saved);
        return saved;
    }

    private Repair repairAt(Depot depot) {
        return dataManager.load(Repair.class)
                .query("e.depot = ?1", depot)
                .maxResults(1)
                .one();
    }

    private void setStatus(DocumentPacket packet, PacketStatus status) {
        DocumentPacket fresh = reload(packet);
        fresh.setStatus(status);
        dataManager.save(fresh);
    }

    private DocumentPacket reload(DocumentPacket packet) {
        return dataManager.load(DocumentPacket.class).id(packet.getId()).one();
    }

    private long instances(DocumentPacket packet) {
        return runtimeService.createProcessInstanceQuery()
                .processDefinitionKey(PROCESS_KEY)
                .processInstanceBusinessKey(packet.getNumber())
                .count();
    }

    private void assertWaitsFor(DocumentPacket packet, String message) {
        ProcessInstance instance = runtimeService.createProcessInstanceQuery()
                .processDefinitionKey(PROCESS_KEY)
                .processInstanceBusinessKey(packet.getNumber())
                .singleResult();
        assertThat(instance).as("активный экземпляр").isNotNull();
        assertThat(runtimeService.createExecutionQuery()
                .processInstanceId(instance.getId())
                .messageEventSubscriptionName(message)
                .count())
                .as("ждёт сообщения %s", message)
                .isEqualTo(1);
    }

    private List<Job> timerJobs(DocumentPacket packet) {
        ProcessInstance instance = runtimeService.createProcessInstanceQuery()
                .processDefinitionKey(PROCESS_KEY)
                .processInstanceBusinessKey(packet.getNumber())
                .singleResult();
        return managementService.createTimerJobQuery().processInstanceId(instance.getId()).list();
    }

    private void assertFinished(DocumentPacket packet, String activityId) {
        String instanceId = historyService.createHistoricProcessInstanceQuery()
                .processDefinitionKey(PROCESS_KEY)
                .processInstanceBusinessKey(packet.getNumber())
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

    private Task task(DocumentPacket packet, String taskKey) {
        Task task = taskService.createTaskQuery()
                .processInstanceBusinessKey(packet.getNumber())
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
        systemAuthenticator.runWithUser(user, () ->
                taskService.complete(task.getId(), BpmOutcomes.of(task.getTaskDefinitionKey(), outcome, user)));
    }

    @AfterEach
    void tearDown() {
        for (DocumentPacket packet : packets) {
            for (ProcessInstance instance : runtimeService.createProcessInstanceQuery()
                    .processInstanceBusinessKey(packet.getNumber()).list()) {
                runtimeService.deleteProcessInstance(instance.getId(), "test cleanup");
            }
            historyService.createHistoricProcessInstanceQuery()
                    .processInstanceBusinessKey(packet.getNumber())
                    .list()
                    .forEach(instance -> historyService.deleteHistoricProcessInstance(instance.getId()));
            dataManager.load(DocumentPacket.class).id(packet.getId()).optional().ifPresent(dataManager::remove);
        }
        packets.clear();
    }
}
