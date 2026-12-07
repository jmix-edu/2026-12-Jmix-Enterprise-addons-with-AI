package com.company.wagonrepair.view.techclaim;

import com.company.wagonrepair.entity.TechClaim;
import com.company.wagonrepair.entity.TechClaimFile;
import com.company.wagonrepair.service.ClaimLetterService;
import com.company.wagonrepair.view.main.MainView;
import com.vaadin.flow.component.ClickEvent;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.data.renderer.ComponentRenderer;
import com.vaadin.flow.data.renderer.Renderer;
import com.vaadin.flow.router.Route;
import io.jmix.core.AccessManager;
import io.jmix.core.Metadata;
import io.jmix.core.accesscontext.CrudEntityContext;
import io.jmix.flowui.Notifications;
import io.jmix.flowui.UiComponents;
import io.jmix.flowui.kit.component.button.JmixButton;
import io.jmix.flowui.model.CollectionContainer;
import io.jmix.flowui.view.*;
import io.jmix.webdav.entity.WebdavDocument;
import io.jmix.webdavflowui.component.WebdavDocumentLink;
import org.springframework.beans.factory.annotation.Autowired;

import org.flowable.engine.RuntimeService;
import java.util.Map;
@Route(value = "techClaims/:id", layout = MainView.class)
@ViewController(id = "wr_TechClaim.detail")
@ViewDescriptor(path = "tech-claim-detail-view.xml")
@EditedEntityContainer("techClaimDc")
public class TechClaimDetailView extends StandardDetailView<TechClaim> {

    @Autowired
    private UiComponents uiComponents;

    @Autowired
    private AccessManager accessManager;
    @Autowired
    private Metadata metadata;
    @Autowired
    private ClaimLetterService claimLetterService;
    @Autowired
    private Notifications notifications;

    @ViewComponent
    private MessageBundle messageBundle;
    @ViewComponent
    private CollectionContainer<TechClaimFile> filesDc;

    // Ссылка WebDAV перечитывает документ правами пользователя: без права чтения документов
    // WebDAV (роль депо) она падает с NoResultException, поэтому таким пользователям - только имя.
    @Supply(to = "filesDataGrid.webdavDocument", subject = "renderer")
    private Renderer<TechClaimFile> filesDataGridWebdavDocumentRenderer() {
        CrudEntityContext context = new CrudEntityContext(metadata.getClass(WebdavDocument.class));
        accessManager.applyRegisteredConstraints(context);
        boolean canReadDocuments = context.isReadPermitted();
        return new ComponentRenderer<Component, TechClaimFile>(file -> {
            WebdavDocument webdavDocument = file.getWebdavDocument();
            if (webdavDocument == null) {
                return new Span();
            }
            if (!canReadDocuments) {
                return new Span(file.getName());
            }
            WebdavDocumentLink link = uiComponents.create(WebdavDocumentLink.class);
            link.setWebdavDocument(webdavDocument);
            return link;
        });
    }

    @Subscribe(id = "generateLetterButton", subject = "clickListener")
    public void onGenerateLetterButtonClick(final ClickEvent<JmixButton> event) {
        if (getEditedEntity().getId() == null) {
            notifications.create(messageBundle.getMessage("TechClaimDetailView.generateLetterNotSaved"))
                    .withType(Notifications.Type.WARNING)
                    .show();
            return;
        }
        try {
            TechClaimFile file = claimLetterService.generateLetter(getEditedEntity());
            filesDc.getMutableItems().add(file);
            notifications.create(messageBundle.formatMessage("TechClaimDetailView.generateLetterSuccess", file.getName()))
                    .show();
        } catch (RuntimeException e) {
            notifications.create(e.getMessage())
                    .withType(Notifications.Type.ERROR)
                    .show();
        }
    }

    private static final String PROCESS_KEY = "tech-claim";

    @Autowired
    private RuntimeService runtimeService;

    @ViewComponent
    private JmixButton startProcessButton;

    @Subscribe
    public void onBeforeShow(final BeforeShowEvent event) {
        TechClaim claim = getEditedEntity();
        startProcessButton.setEnabled(claim != null && !hasActiveProcess(claim.getNumber()));
    }

    @Subscribe("startProcessButton")
    public void onStartProcessButtonClick(final ClickEvent<JmixButton> event) {
        TechClaim claim = getEditedEntity();
        if (claim == null || claim.getNumber() == null || hasActiveProcess(claim.getNumber())) {
            return;
        }
        closeWithSave().then(() -> runtimeService.startProcessInstanceByKey(
                PROCESS_KEY, claim.getNumber(), Map.of("techClaim", claim)));
    }

    private boolean hasActiveProcess(String number) {
        if (number == null || number.isBlank()) {
            return false;
        }
        return runtimeService.createProcessInstanceQuery()
                .processDefinitionKey(PROCESS_KEY)
                .processInstanceBusinessKey(number)
                .count() > 0;
    }
}
