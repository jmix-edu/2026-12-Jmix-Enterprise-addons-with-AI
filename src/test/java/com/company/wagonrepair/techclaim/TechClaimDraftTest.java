package com.company.wagonrepair.techclaim;

import com.company.wagonrepair.WagonRepairApplication;
import com.company.wagonrepair.entity.TechClaim;
import com.company.wagonrepair.view.techclaim.TechClaimDetailView;
import io.jmix.core.DataManager;
import io.jmix.core.Id;
import io.jmix.core.IdSerialization;
import io.jmix.core.security.SystemAuthenticator;
import io.jmix.flowui.component.textarea.JmixTextArea;
import io.jmix.flowui.facet.Facet;
import io.jmix.flowui.view.ViewControllerUtils;
import io.jmix.tabbedmode.ViewBuilders;
import io.jmix.tabbedmode.testassist.TabbedModeTestAssistConfiguration;
import io.jmix.tabbedmode.testassist.UiTest;
import io.jmix.tabbedmode.testassist.UiTestUtils;
import io.jmix.uirecovery.ViewDraftService;
import io.jmix.uirecovery.entity.ViewDraft;
import io.jmix.uirecoveryflowui.facet.DraftsFacet;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Черновики карточки претензии: фасет drafts подключён, а сохранённый черновик
 * реально попадает в таблицу дополнения (UIREC_VIEW_DRAFT), то есть чейнджлог
 * дополнения выполнен на старте.
 */
@UiTest
@SpringBootTest(classes = {WagonRepairApplication.class, TabbedModeTestAssistConfiguration.class})
@ActiveProfiles("test")
public class TechClaimDraftTest {

    private static final String VIEW_ID = "wr_TechClaim.detail";

    @Autowired
    DataManager dataManager;

    @Autowired
    ViewBuilders viewBuilders;

    @Autowired
    ViewDraftService viewDraftService;

    @Autowired
    IdSerialization idSerialization;

    @Autowired
    SystemAuthenticator systemAuthenticator;

    @Test
    void draftsFacetSavesDraftOfEditedClaim() {
        TechClaim claim = dataManager.load(TechClaim.class).all().maxResults(1).list().get(0);
        String entityId = idSerialization.idToString(Id.of(claim));

        // Черновик принадлежит текущему пользователю, поэтому работаем под реальным
        // пользователем из базы, а не под системным.
        systemAuthenticator.runWithUser("admin", () -> {
            viewBuilders.detail(UiTestUtils.getCurrentView(), TechClaim.class, TechClaimDetailView.class)
                    .editEntity(claim)
                    .open();

            TechClaimDetailView view = UiTestUtils.getCurrentView();

            Facet facet = ViewControllerUtils.getViewFacets(view).getFacet("draftsFacet");
            assertThat(facet).isInstanceOf(DraftsFacet.class);

            JmixTextArea descriptionField = UiTestUtils.getComponent(view, "descriptionField");
            descriptionField.setValue("Черновик: уточняем сумму претензии");

            ((DraftsFacet) facet).saveDraftNow();

            Optional<ViewDraft> draft = viewDraftService.find(VIEW_ID, entityId);
            assertThat(draft).isPresent();
            assertThat(draft.get().getPayload()).isNotBlank();
        });
    }

    @AfterEach
    void tearDown() {
        systemAuthenticator.runWithUser("admin",
                () -> viewDraftService.findAll()
                        .forEach(draft -> viewDraftService.delete(draft.getViewId(), draft.getEntityId())));
    }
}
