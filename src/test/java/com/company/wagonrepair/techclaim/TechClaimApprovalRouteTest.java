package com.company.wagonrepair.techclaim;

import com.company.wagonrepair.WagonRepairApplication;
import com.company.wagonrepair.entity.Contractor;
import com.company.wagonrepair.entity.Repair;
import com.company.wagonrepair.entity.TechClaim;
import com.company.wagonrepair.entity.TechClaimStage;
import com.company.wagonrepair.test_support.AuthenticatedAsAdmin;
import io.jmix.bpm.data.outcome.Outcome;
import io.jmix.bpm.data.outcome.OutcomesContainer;
import io.jmix.core.DataManager;
import io.jmix.core.security.SystemAuthenticator;
import io.jmix.tabbedmode.testassist.TabbedModeTestAssistConfiguration;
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
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.InputStream;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Маршрут согласования претензии по сумме: мелкую претензию дирекция не
 * согласует, порог живёт только в DMN-таблице {@code claim-approval-route}.
 */
@SpringBootTest(classes = {WagonRepairApplication.class, TabbedModeTestAssistConfiguration.class})
@ExtendWith(AuthenticatedAsAdmin.class)
@ActiveProfiles("test")
public class TechClaimApprovalRouteTest {

    private static final String PROCESS_KEY = "tech-claim";
    private static final String BPMN_RESOURCE = "processes/tech-claim.bpmn20.xml";
    private static final String DMN_RESOURCE = "dmn/claim-approval-route.dmn";
    private static final String DECISION_KEY = "claim-approval-route";
    private static final String BPMN_DI_NS = "http://www.omg.org/spec/BPMN/20100524/DI";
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

    private final List<String> numbers = new ArrayList<>();

    @Test
    void bpmnEvaluatesRouteThroughDecisionTable() throws Exception {
        Document document = readXml(BPMN_RESOURCE);

        Element evaluate = byId(document, "serviceTask", "evaluateApprovalRoute");
        assertThat(evaluate).as("serviceTask evaluateApprovalRoute").isNotNull();
        assertThat(evaluate.getAttribute("flowable:type")).isEqualTo("dmn");

        Element key = (Element) evaluate.getElementsByTagName("flowable:field").item(0);
        assertThat(key.getAttribute("name")).isEqualTo("decisionTableReferenceKey");
        assertThat(key.getElementsByTagName("flowable:string").item(0).getTextContent().trim())
                .isEqualTo(DECISION_KEY);

        Element gateway = byId(document, "exclusiveGateway", "approvalRouteGateway");
        assertThat(gateway).as("exclusiveGateway approvalRouteGateway").isNotNull();
        assertThat(gateway.getAttribute("default")).isEqualTo("flowRouteAuto");

        Element auto = byId(document, "sequenceFlow", "flowRouteAuto");
        assertThat(auto).as("sequenceFlow flowRouteAuto").isNotNull();
        assertThat(auto.getAttribute("sourceRef")).isEqualTo("approvalRouteGateway");
        assertThat(auto.getAttribute("targetRef")).isEqualTo("toSentStage");
        assertThat(auto.getElementsByTagName("conditionExpression").getLength()).isZero();

        Element directorate = byId(document, "sequenceFlow", "flowRouteDirectorate");
        assertThat(directorate).as("sequenceFlow flowRouteDirectorate").isNotNull();
        assertThat(directorate.getAttribute("targetRef")).isEqualTo("toApprovalStage");
        assertThat(directorate.getElementsByTagName("conditionExpression").item(0).getTextContent().trim())
                .isEqualTo("${approvalRoute == 'DIRECTORATE'}");

        Element prepared = byId(document, "sequenceFlow", "flowPrepared");
        assertThat(prepared.getAttribute("targetRef")).isEqualTo("evaluateApprovalRoute");

        Element route = byId(document, "sequenceFlow", "flowRoute");
        assertThat(route.getAttribute("sourceRef")).isEqualTo("evaluateApprovalRoute");
        assertThat(route.getAttribute("targetRef")).isEqualTo("approvalRouteGateway");

        for (String shape : List.of("evaluateApprovalRoute", "approvalRouteGateway")) {
            assertThat(diElement(document, "BPMNShape", shape))
                    .as("BPMNShape для %s", shape)
                    .isNotNull();
        }
        for (String edge : List.of("flowRoute", "flowRouteDirectorate", "flowRouteAuto")) {
            assertThat(diElement(document, "BPMNEdge", edge))
                    .as("BPMNEdge для %s", edge)
                    .isNotNull();
        }
    }

    @Test
    void decisionTableRoutesByAmountThreshold() throws Exception {
        Document document = readXml(DMN_RESOURCE);

        Element decision = byId(document, "decision", DECISION_KEY);
        assertThat(decision).as("decision %s", DECISION_KEY).isNotNull();

        Element table = (Element) decision.getElementsByTagName("decisionTable").item(0);
        assertThat(table.getAttribute("hitPolicy")).isEqualTo("FIRST");

        Element inputExpression = (Element) table.getElementsByTagName("inputExpression").item(0);
        assertThat(inputExpression.getAttribute("typeRef")).isEqualTo("number");
        assertThat(inputExpression.getElementsByTagName("text").item(0).getTextContent().trim())
                .isEqualTo("techClaim.amount");

        Element output = (Element) table.getElementsByTagName("output").item(0);
        assertThat(output.getAttribute("name")).isEqualTo("approvalRoute");
        assertThat(output.getAttribute("typeRef")).isEqualTo("string");

        NodeList rules = table.getElementsByTagName("rule");
        assertThat(rules.getLength()).isEqualTo(2);

        Element first = (Element) rules.item(0);
        assertThat(first.getElementsByTagName("inputEntry").item(0).getTextContent().trim())
                .isEqualTo("<60000");
        assertThat(first.getElementsByTagName("outputEntry").item(0).getTextContent().trim())
                .isEqualTo("\"AUTO\"");

        Element second = (Element) rules.item(1);
        assertThat(second.getElementsByTagName("inputEntry").item(0).getTextContent().trim())
                .isEqualTo("-");
        assertThat(second.getElementsByTagName("outputEntry").item(0).getTextContent().trim())
                .isEqualTo("\"DIRECTORATE\"");
    }

    @Test
    void smallClaimGoesStraightToSentStage() {
        TechClaim claim = newClaim(new BigDecimal("59999.99"));
        String number = claim.getNumber();

        startProcess(claim, "lawyer");
        complete(number, "prepareClaim", null, "lawyer");

        assertThat(stageOf(claim)).isEqualTo(TechClaimStage.SENT);
        assertActiveTask(number, "recordAnswer", "lawyer");
        assertThat(taskService.createTaskQuery()
                .processInstanceBusinessKey(number)
                .taskDefinitionKey("approveClaim")
                .count()).isZero();
        assertThat(historicActivities(number, "toApprovalStage")).isZero();

        complete(number, "recordAnswer", "satisfied", "lawyer");

        assertThat(stageOf(claim)).isEqualTo(TechClaimStage.SATISFIED);
        assertThat(runtimeService.createProcessInstanceQuery()
                .processInstanceBusinessKey(number).count()).isZero();
    }

    @Test
    void claimAtThresholdGoesToDirectorateApproval() {
        assertDirectorateRoute(new BigDecimal("60000"));
    }

    @Test
    void largeClaimGoesToDirectorateApproval() {
        assertDirectorateRoute(new BigDecimal("120000"));
    }

    @Test
    void claimWithoutAmountGoesToDirectorateApproval() {
        assertDirectorateRoute(null);
    }

    private void assertDirectorateRoute(BigDecimal amount) {
        TechClaim claim = newClaim(amount);
        String number = claim.getNumber();

        startProcess(claim, "lawyer");
        complete(number, "prepareClaim", null, "lawyer");

        assertThat(stageOf(claim)).isEqualTo(TechClaimStage.APPROVAL);
        assertActiveTask(number, "approveClaim", "director");

        complete(number, "approveClaim", "approve", "director");

        assertThat(stageOf(claim)).isEqualTo(TechClaimStage.SENT);
        assertActiveTask(number, "recordAnswer", "lawyer");
    }

    private Document readXml(String resource) throws Exception {
        try (InputStream stream = getClass().getClassLoader().getResourceAsStream(resource)) {
            assertThat(stream).as("%s в classpath", resource).isNotNull();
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

    private Element diElement(Document document, String tag, String bpmnElement) {
        NodeList elements = document.getElementsByTagNameNS(BPMN_DI_NS, tag);
        for (int i = 0; i < elements.getLength(); i++) {
            Element element = (Element) elements.item(i);
            if (bpmnElement.equals(element.getAttribute("bpmnElement"))) {
                return element;
            }
        }
        return null;
    }

    private long historicActivities(String number, String activityId) {
        ProcessInstance instance = runtimeService.createProcessInstanceQuery()
                .processInstanceBusinessKey(number)
                .singleResult();
        String processInstanceId = instance != null
                ? instance.getId()
                : historyService.createHistoricProcessInstanceQuery()
                        .processInstanceBusinessKey(number)
                        .singleResult()
                        .getId();
        return historyService.createHistoricActivityInstanceQuery()
                .processInstanceId(processInstanceId)
                .activityId(activityId)
                .count();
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

    private TechClaim newClaim(BigDecimal amount) {
        List<Repair> repairs = dataManager.load(Repair.class).all().maxResults(2).list();
        Contractor contractor = dataManager.load(Contractor.class).all().maxResults(1).list().getFirst();

        TechClaim claim = dataManager.create(TechClaim.class);
        claim.setNumber("ТМ-" + COUNTER.incrementAndGet() + "-" + System.nanoTime() % 100_000);
        claim.setOriginalRepair(repairs.get(0));
        claim.setRepeatedRepair(repairs.get(1));
        claim.setContractor(contractor);
        claim.setAmount(amount);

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
