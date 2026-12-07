package com.company.wagonrepair.techclaim;

import com.company.wagonrepair.WagonRepairApplication;
import com.company.wagonrepair.security.DirectorateRole;
import com.company.wagonrepair.view.techclaim.TechClaimApprovalView;
import io.jmix.bpmflowui.processform.annotation.Outcome;
import io.jmix.bpmflowui.processform.annotation.ProcessForm;
import io.jmix.flowui.component.textarea.JmixTextArea;
import io.jmix.flowui.component.textfield.TypedTextField;
import io.jmix.flowui.component.valuepicker.EntityPicker;
import io.jmix.flowui.kit.component.button.JmixButton;
import io.jmix.flowui.view.ViewController;
import io.jmix.security.model.ResourcePolicy;
import io.jmix.security.model.ResourcePolicyType;
import io.jmix.security.role.ResourceRoleRepository;
import io.jmix.tabbedmode.ViewBuilders;
import io.jmix.tabbedmode.testassist.TabbedModeTestAssistConfiguration;
import io.jmix.tabbedmode.testassist.UiTest;
import io.jmix.tabbedmode.testassist.UiTestUtils;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Задача «Согласовать претензию» открывается экраном «Согласование претензии»:
 * поля только для чтения, исходы экрана совпадают с исходами в BPMN, дирекция
 * имеет доступ к экрану.
 */
@UiTest
@SpringBootTest(classes = {WagonRepairApplication.class, TabbedModeTestAssistConfiguration.class})
@ActiveProfiles("test")
public class TechClaimApprovalFormTest {

    private static final String BPMN_RESOURCE = "processes/tech-claim.bpmn20.xml";
    private static final String BPM_NS = "http://jmix.io/schema/bpm/bpmn";

    @Autowired
    ViewBuilders viewBuilders;

    @Autowired
    ResourceRoleRepository resourceRoleRepository;

    @Test
    void approveClaimUsesJmixScreenForm() throws Exception {
        Document document = readBpmn();
        Element approveClaim = userTask(document, "approveClaim");
        assertThat(approveClaim).as("задача approveClaim").isNotNull();

        Element formData = (Element) approveClaim.getElementsByTagNameNS(BPM_NS, "formData").item(0);
        assertThat(formData).as("formData у approveClaim").isNotNull();
        assertThat(formData.getAttribute("type")).isEqualTo("jmix-screen");

        String viewId = TechClaimApprovalView.class.getAnnotation(ViewController.class).id();
        assertThat(formData.getAttribute("screenId")).isEqualTo(viewId);

        ProcessForm processForm = TechClaimApprovalView.class.getAnnotation(ProcessForm.class);
        assertThat(processForm).as("@ProcessForm на экране").isNotNull();
        List<String> annotatedOutcomes = new ArrayList<>();
        for (Outcome outcome : processForm.outcomes()) {
            annotatedOutcomes.add(outcome.id());
        }
        assertThat(bpmnOutcomes(formData)).containsExactlyInAnyOrderElementsOf(annotatedOutcomes);

        for (String taskId : List.of("prepareClaim", "recordAnswer")) {
            Element task = userTask(document, taskId);
            assertThat(task).as("задача %s", taskId).isNotNull();
            NodeList forms = task.getElementsByTagNameNS(BPM_NS, "formData");
            for (int i = 0; i < forms.getLength(); i++) {
                assertThat(((Element) forms.item(i)).getAttribute("type"))
                        .as("форма задачи %s", taskId)
                        .isNotEqualTo("jmix-screen");
            }
        }
    }

    @Test
    void approvalViewIsReadOnlyAndHasBothOutcomes() {
        viewBuilders.view(UiTestUtils.getCurrentView(), TechClaimApprovalView.class).open();
        TechClaimApprovalView view = UiTestUtils.getCurrentView();

        assertThat(view).isInstanceOf(TechClaimApprovalView.class);

        TypedTextField<?> numberField = UiTestUtils.getComponent(view, "numberField");
        EntityPicker<?> contractorField = UiTestUtils.getComponent(view, "contractorField");
        TypedTextField<?> amountField = UiTestUtils.getComponent(view, "amountField");
        JmixTextArea descriptionField = UiTestUtils.getComponent(view, "descriptionField");

        assertThat(numberField.isReadOnly()).isTrue();
        assertThat(contractorField.isReadOnly()).isTrue();
        assertThat(amountField.isReadOnly()).isTrue();
        assertThat(descriptionField.isReadOnly()).isTrue();

        JmixButton approveBtn = UiTestUtils.getComponent(view, "approveBtn");
        JmixButton returnBtn = UiTestUtils.getComponent(view, "returnBtn");
        assertThat(approveBtn).isNotNull();
        assertThat(returnBtn).isNotNull();
        assertThat(approveBtn.isVisible()).isTrue();
        assertThat(returnBtn.isVisible()).isTrue();
    }

    @Test
    void directorateRoleCanOpenApprovalView() {
        String viewId = TechClaimApprovalView.class.getAnnotation(ViewController.class).id();

        List<String> allowedViews = resourceRoleRepository
                .getRoleByCode(DirectorateRole.CODE)
                .getAllResourcePolicies().stream()
                .filter(policy -> ResourcePolicyType.SCREEN.equals(policy.getType()))
                .map(ResourcePolicy::getResource)
                .toList();

        assertThat(allowedViews).contains(viewId);
    }

    private Document readBpmn() throws Exception {
        try (InputStream stream = getClass().getClassLoader().getResourceAsStream(BPMN_RESOURCE)) {
            assertThat(stream).as("BPMN в classpath").isNotNull();
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            return factory.newDocumentBuilder().parse(stream);
        }
    }

    private Element userTask(Document document, String id) {
        NodeList tasks = document.getElementsByTagName("userTask");
        for (int i = 0; i < tasks.getLength(); i++) {
            Element task = (Element) tasks.item(i);
            if (id.equals(task.getAttribute("id"))) {
                return task;
            }
        }
        return null;
    }

    private Set<String> bpmnOutcomes(Element formData) {
        NodeList outcomes = formData.getElementsByTagNameNS(BPM_NS, "formOutcome");
        List<String> ids = new ArrayList<>();
        for (int i = 0; i < outcomes.getLength(); i++) {
            ids.add(((Element) outcomes.item(i)).getAttribute("id"));
        }
        return Set.copyOf(ids);
    }
}
