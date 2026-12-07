package com.company.wagonrepair.view.techclaim;

import com.company.wagonrepair.entity.TechClaim;
import com.company.wagonrepair.entity.TechClaimFile;
import com.company.wagonrepair.view.main.MainView;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.data.renderer.ComponentRenderer;
import com.vaadin.flow.data.renderer.Renderer;
import com.vaadin.flow.router.Route;
import io.jmix.core.AccessManager;
import io.jmix.core.Metadata;
import io.jmix.core.accesscontext.CrudEntityContext;
import io.jmix.flowui.UiComponents;
import io.jmix.flowui.view.*;
import io.jmix.webdav.entity.WebdavDocument;
import io.jmix.webdavflowui.component.WebdavDocumentLink;
import org.springframework.beans.factory.annotation.Autowired;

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
}
