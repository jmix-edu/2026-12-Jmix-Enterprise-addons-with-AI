package com.company.wagonrepair.view.techclaimfile;

import com.company.wagonrepair.entity.TechClaimFile;
import com.company.wagonrepair.view.main.MainView;
import com.vaadin.flow.router.Route;
import io.jmix.core.AccessManager;
import io.jmix.core.Metadata;
import io.jmix.core.accesscontext.CrudEntityContext;
import io.jmix.flowui.view.*;
import io.jmix.webdav.entity.WebdavDocument;
import io.jmix.webdavflowui.component.WebdavDocumentUploadField;
import org.springframework.beans.factory.annotation.Autowired;

@Route(value = "techClaimFiles/:id", layout = MainView.class)
@ViewController(id = "wr_TechClaimFile.detail")
@ViewDescriptor(path = "tech-claim-file-detail-view.xml")
@EditedEntityContainer("techClaimFileDc")
public class TechClaimFileDetailView extends StandardDetailView<TechClaimFile> {

    @Autowired
    private AccessManager accessManager;
    @Autowired
    private Metadata metadata;
    @ViewComponent
    private WebdavDocumentUploadField webdavDocumentField;

    // Поле WebDAV перечитывает документ правами пользователя: без права чтения документов
    // WebDAV (роль депо) оно падает с NoResultException, поэтому до загрузки данных
    // отвязываем его от атрибута и прячем.
    @Subscribe
    public void onInit(final InitEvent event) {
        CrudEntityContext context = new CrudEntityContext(metadata.getClass(WebdavDocument.class));
        accessManager.applyRegisteredConstraints(context);
        if (!context.isReadPermitted()) {
            webdavDocumentField.setValueSource(null);
            webdavDocumentField.setVisible(false);
        }
    }
}
