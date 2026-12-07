package com.company.wagonrepair.techclaim;

import com.company.wagonrepair.WagonRepairApplication;
import com.company.wagonrepair.entity.TechClaim;
import com.company.wagonrepair.entity.TechClaimFile;
import com.company.wagonrepair.view.techclaim.TechClaimDetailView;
import io.jmix.core.AccessManager;
import io.jmix.core.UnconstrainedDataManager;
import io.jmix.core.security.SystemAuthenticator;
import io.jmix.flowui.component.grid.DataGrid;
import io.jmix.flowui.component.select.JmixSelect;
import io.jmix.flowui.component.textfield.TypedTextField;
import io.jmix.flowui.component.datepicker.TypedDatePicker;
import io.jmix.flowui.kit.action.Action;
import io.jmix.tabbedmode.ViewBuilders;
import io.jmix.tabbedmode.testassist.TabbedModeTestAssistConfiguration;
import io.jmix.tabbedmode.testassist.UiTest;
import io.jmix.tabbedmode.testassist.UiTestUtils;
import io.jmix.uiconstraints.accesscontext.UiComponentPolicyContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * UI-политики карточки претензии для трёх ролей: сумма скрыта у сотрудника депо,
 * этап и срок этапа только для чтения у дирекции, удаление файла недоступно юристу.
 */
@UiTest
@SpringBootTest(classes = {WagonRepairApplication.class, TabbedModeTestAssistConfiguration.class})
@ActiveProfiles("test")
public class TechClaimUiConstraintsTest {

    private static final String VIEW_ID = "wr_TechClaim.detail";

    @Autowired
    AccessManager accessManager;

    @Autowired
    SystemAuthenticator systemAuthenticator;

    @Autowired
    UnconstrainedDataManager unconstrainedDataManager;

    @Autowired
    ViewBuilders viewBuilders;

    @Test
    void depotEmployeeCannotSeeAmountButSeesOtherFields() {
        systemAuthenticator.runWithUser("depot1", () -> {
            assertThat(isVisiblePermitted("amountField")).isFalse();
            assertThat(isEnabledPermitted("amountField")).isTrue();

            assertThat(isVisiblePermitted("descriptionField")).isTrue();
            assertThat(isEnabledPermitted("descriptionField")).isTrue();
        });
    }

    @Test
    void directorateCanSeeButNotEditStageFields() {
        systemAuthenticator.runWithUser("director", () -> {
            assertThat(isVisiblePermitted("stageField")).isTrue();
            assertThat(isEnabledPermitted("stageField")).isFalse();

            assertThat(isVisiblePermitted("stageDeadlineField")).isTrue();
            assertThat(isEnabledPermitted("stageDeadlineField")).isFalse();

            assertThat(isVisiblePermitted("amountField")).isTrue();
            assertThat(isEnabledPermitted("descriptionField")).isTrue();
        });
    }

    @Test
    void lawyerCannotRemoveFileButCanCreateAndEdit() {
        systemAuthenticator.runWithUser("lawyer", () -> {
            assertThat(isEnabledPermitted("filesDataGrid.removeAction")).isFalse();
            assertThat(isEnabledPermitted("filesDataGrid.createAction")).isTrue();
            assertThat(isEnabledPermitted("filesDataGrid.editAction")).isTrue();
        });
    }

    @Test
    void adminHasNoRestrictions() {
        systemAuthenticator.runWithUser("admin", () -> {
            assertThat(isVisiblePermitted("amountField")).isTrue();
            assertThat(isEnabledPermitted("amountField")).isTrue();

            assertThat(isVisiblePermitted("stageField")).isTrue();
            assertThat(isEnabledPermitted("stageField")).isTrue();
            assertThat(isVisiblePermitted("stageDeadlineField")).isTrue();
            assertThat(isEnabledPermitted("stageDeadlineField")).isTrue();

            assertThat(isEnabledPermitted("filesDataGrid.removeAction")).isTrue();
            assertThat(isEnabledPermitted("filesDataGrid.createAction")).isTrue();
            assertThat(isEnabledPermitted("filesDataGrid.editAction")).isTrue();
        });
    }

    @Test
    void openedClaimCardAppliesPolicies() {
        TechClaim claim = unconstrainedDataManager.load(TechClaim.class)
                .all()
                .maxResults(1)
                .list()
                .get(0);

        systemAuthenticator.runWithUser("director", () -> {
            viewBuilders.detail(UiTestUtils.getCurrentView(), TechClaim.class, TechClaimDetailView.class)
                    .editEntity(claim)
                    .open();

            TechClaimDetailView view = UiTestUtils.getCurrentView();

            JmixSelect<?> stageField = UiTestUtils.getComponent(view, "stageField");
            assertThat(isInputBlocked(stageField)).isTrue();

            TypedDatePicker<LocalDate> stageDeadlineField = UiTestUtils.getComponent(view, "stageDeadlineField");
            assertThat(isInputBlocked(stageDeadlineField)).isTrue();

            TypedTextField<?> amountField = UiTestUtils.getComponent(view, "amountField");
            assertThat(amountField.isVisible()).isTrue();
        });

        systemAuthenticator.runWithUser("lawyer", () -> {
            viewBuilders.detail(UiTestUtils.getCurrentView(), TechClaim.class, TechClaimDetailView.class)
                    .editEntity(claim)
                    .open();

            TechClaimDetailView view = UiTestUtils.getCurrentView();

            DataGrid<TechClaimFile> filesDataGrid = UiTestUtils.getComponent(view, "filesDataGrid");
            assertThat(actionEnabled(filesDataGrid, "removeAction")).isFalse();
            assertThat(actionEnabled(filesDataGrid, "createAction")).isTrue();
        });
    }

    private boolean isVisiblePermitted(String componentPath) {
        UiComponentPolicyContext context = new UiComponentPolicyContext(VIEW_ID, componentPath);
        accessManager.applyRegisteredConstraints(context);
        return context.isVisiblePermitted();
    }

    private boolean isEnabledPermitted(String componentPath) {
        UiComponentPolicyContext context = new UiComponentPolicyContext(VIEW_ID, componentPath);
        accessManager.applyRegisteredConstraints(context);
        return context.isEnabledPermitted();
    }

    private boolean isInputBlocked(com.vaadin.flow.component.Component component) {
        if (component instanceof com.vaadin.flow.component.HasEnabled hasEnabled && !hasEnabled.isEnabled()) {
            return true;
        }
        return component instanceof com.vaadin.flow.component.HasValueAndElement<?, ?> field && field.isReadOnly();
    }

    private boolean actionEnabled(DataGrid<?> grid, String actionId) {
        Action action = grid.getAction(actionId);
        assertThat(action).as("action %s", actionId).isNotNull();
        return action.isEnabled();
    }
}
