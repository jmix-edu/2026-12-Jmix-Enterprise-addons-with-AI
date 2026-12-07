package com.company.wagonrepair.techclaim;

import com.company.wagonrepair.WagonRepairApplication;
import com.company.wagonrepair.entity.Contractor;
import com.company.wagonrepair.entity.Repair;
import com.company.wagonrepair.entity.TechClaim;
import com.company.wagonrepair.entity.TechClaimStage;
import com.company.wagonrepair.service.ClaimApprovalTimeoutProvider;
import com.company.wagonrepair.service.TechClaimUserProvider;
import com.company.wagonrepair.test_support.AuthenticatedAsAdmin;
import io.jmix.bpm.data.outcome.Outcome;
import io.jmix.bpm.data.outcome.OutcomesContainer;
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
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.InputStream;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Напоминание дирекции о просроченном согласовании: срок берётся из свойства,
 * BPMN содержит неразрывающую задачу ветку напоминания, а сработавший таймер
 * не снимает задачу согласования.
 */
@SpringBootTest(classes = {WagonRepairApplication.class, TabbedModeTestAssistConfiguration.class})
@ExtendWith(AuthenticatedAsAdmin.class)
@ActiveProfiles("test")
@TestPropertySource(properties = "flowable.async-executor-activate=false")
public class TechClaimApprovalOverdueTest {

    private static final String PROCESS_KEY = "tech-claim";
    private static final String BPMN_RESOURCE = "processes/tech-claim.bpmn20.xml";
    private static final String BPM_NS = "http://jmix.io/schema/bpm/bpmn";
    private static final String BPMNDI_NS = "http://www.omg.org/spec/BPMN/20100524/DI";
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
    TechClaimUserProvider userProvider;

    @Autowired
    ClaimApprovalTimeoutProvider timeoutProvider;

    @Value("${wr.claim.approval-timeout:P3D}")
    String configuredTimeout;

    private final List<String> numbers = new ArrayList<>();

    @Test
    void providerReturnsConfiguredDuration() {
        String value = timeoutProvider.approvalTimeout();

        assertThat(value).isEqualTo(configuredTimeout);
        assertThat(Duration.parse(value)).isPositive();
    }

    @Test
    void bpmnHasNonInterruptingReminderBranch() throws Exception {
        Document document = readBpmn();

        Element boundary = byId(document, "boundaryEvent", "approvalTimeout");
        assertThat(boundary).as("boundary approvalTimeout").isNotNull();
        assertThat(boundary.getAttribute("attachedToRef")).isEqualTo("approveClaim");
        assertThat(boundary.getAttribute("cancelActivity")).isEqualTo("false");
        assertThat(boundary.getElementsByTagName("timeDuration").item(0).getTextContent().trim())
                .isEqualTo("${claimApprovalTimeoutProvider.approvalTimeout()}");

        Element notify = byId(document, "serviceTask", "notifyApprovalOverdue");
        assertThat(notify).as("serviceTask notifyApprovalOverdue").isNotNull();
        assertThat(notify.getAttribute("flowable:type")).isEqualTo("jmix-send-notification");

        Element notification = (Element) notify.getElementsByTagNameNS(BPM_NS, "notification").item(0);
        assertThat(notification).as("jmix:notification").isNotNull();
        assertThat(notification.getAttribute("channels")).isEqualTo("in-app");
        assertThat(notification.getAttribute("recipientExpression"))
                .isEqualTo("${techClaimUserProvider.directors()}");
        assertThat(notification.getElementsByTagNameNS(BPM_NS, "subject").item(0).getTextContent())
                .contains("${techClaim.number}");
        assertThat(notification.getElementsByTagNameNS(BPM_NS, "body").item(0).getTextContent())
                .contains("${techClaim.number}");

        assertThat(byId(document, "endEvent", "approvalOverdueEnd")).isNotNull();
        assertThat(byId(document, "sequenceFlow", "flowApprovalTimeout")).isNotNull();
        assertThat(byId(document, "sequenceFlow", "flowOverdueNotified")).isNotNull();

        for (String shape : List.of("approvalTimeout", "notifyApprovalOverdue", "approvalOverdueEnd")) {
            assertThat(diElement(document, "BPMNShape", shape))
                    .as("BPMNShape для %s", shape)
                    .isNotNull();
        }
        for (String edge : List.of("flowApprovalTimeout", "flowOverdueNotified")) {
            assertThat(diElement(document, "BPMNEdge", edge))
                    .as("BPMNEdge для %s", edge)
                    .isNotNull();
        }
    }

    @Test
    void timerFiresReminderWithoutInterruptingApproval() {
        TechClaim claim = newClaim();
        String number = claim.getNumber();

        startProcess(claim, "lawyer");
        complete(number, "prepareClaim", null, "lawyer");

        assertThat(stageOf(claim)).isEqualTo(TechClaimStage.APPROVAL);
        assertActiveTask(number, "approveClaim", "director");

        String processInstanceId = runtimeService.createProcessInstanceQuery()
                .processInstanceBusinessKey(number)
                .singleResult()
                .getId();

        List<Job> timerJobs = managementService.createTimerJobQuery()
                .processInstanceId(processInstanceId)
                .list();
        assertThat(timerJobs).as("timer job ветки напоминания").hasSize(1);

        Job executable = managementService.moveTimerToExecutableJob(timerJobs.getFirst().getId());
        managementService.executeJob(executable.getId());

        assertThat(runtimeService.createProcessInstanceQuery()
                .processInstanceBusinessKey(number).count()).isEqualTo(1);
        assertThat(stageOf(claim)).isEqualTo(TechClaimStage.APPROVAL);
        assertActiveTask(number, "approveClaim", "director");

        assertThat(historyService.createHistoricActivityInstanceQuery()
                .processInstanceId(processInstanceId)
                .activityId("notifyApprovalOverdue")
                .finished()
                .singleResult())
                .as("ветка напоминания выполнена")
                .isNotNull();
    }

    private Document readBpmn() throws Exception {
        try (InputStream stream = getClass().getClassLoader().getResourceAsStream(BPMN_RESOURCE)) {
            assertThat(stream).as("BPMN в classpath").isNotNull();
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            return factory.newDocumentBuilder().parse(stream);
        }
    }

    private Element byId(Document document, String tag, String id) {
        NodeList elements = document.getElementsByTagName(tag);
        for (int i = 0; i < elements.getLength(); i++) {
            Element element = (Element) elements.item(i);
            if (id.equals(element.getAttribute("id"))) {
                return element;
            }
        }
        return null;
    }

    /** Элемент DI-секции по bpmnElement: иначе схема в модельере не строится. */
    private Element diElement(Document document, String tag, String bpmnElement) {
        NodeList elements = document.getElementsByTagNameNS(BPMNDI_NS, tag);
        for (int i = 0; i < elements.getLength(); i++) {
            Element element = (Element) elements.item(i);
            if (bpmnElement.equals(element.getAttribute("bpmnElement"))) {
                return element;
            }
        }
        return null;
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
        claim.setNumber("ТО-" + COUNTER.incrementAndGet() + "-" + System.nanoTime() % 100_000);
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
