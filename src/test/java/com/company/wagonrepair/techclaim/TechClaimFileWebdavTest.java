package com.company.wagonrepair.techclaim;

import com.company.wagonrepair.WagonRepairApplication;
import com.company.wagonrepair.entity.TechClaim;
import com.company.wagonrepair.entity.TechClaimFile;
import com.company.wagonrepair.view.techclaim.TechClaimDetailView;
import com.company.wagonrepair.view.techclaimfile.TechClaimFileDetailView;
import com.vaadin.flow.data.renderer.ComponentRenderer;
import io.jmix.core.AccessManager;
import io.jmix.core.Metadata;
import io.jmix.core.UnconstrainedDataManager;
import io.jmix.core.accesscontext.CrudEntityContext;
import io.jmix.core.metamodel.model.MetaClass;
import io.jmix.core.metamodel.model.MetaProperty;
import io.jmix.core.security.SystemAuthenticator;
import io.jmix.flowui.component.grid.DataGrid;
import io.jmix.flowui.component.textfield.TypedTextField;
import io.jmix.tabbedmode.ViewBuilders;
import io.jmix.tabbedmode.testassist.TabbedModeTestAssistConfiguration;
import io.jmix.tabbedmode.testassist.UiTest;
import io.jmix.tabbedmode.testassist.UiTestUtils;
import io.jmix.webdav.entity.WebdavDocument;
import io.jmix.webdav.entity.WebdavDocumentVersion;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Файл претензии хранится документом WebDAV: модель, права ролей и компоненты экранов.
 */
@UiTest
@SpringBootTest(classes = {WagonRepairApplication.class, TabbedModeTestAssistConfiguration.class})
@ActiveProfiles("test")
public class TechClaimFileWebdavTest {

    @Autowired
    AccessManager accessManager;

    @Autowired
    SystemAuthenticator systemAuthenticator;

    @Autowired
    UnconstrainedDataManager unconstrainedDataManager;

    @Autowired
    Metadata metadata;

    @Autowired
    ViewBuilders viewBuilders;

    @Test
    void techClaimFileModelHasWebdavDocumentInsteadOfFileRef() {
        MetaClass metaClass = metadata.getClass(TechClaimFile.class);

        MetaProperty webdavDocument = metaClass.getProperty("webdavDocument");
        assertThat(webdavDocument.getRange().asClass().getJavaClass()).isEqualTo(WebdavDocument.class);

        assertThat(metaClass.findProperty("document")).isNull();
    }

    @Test
    void depotEmployeeHasNoAccessToWebdavEntities() {
        systemAuthenticator.runWithUser("depot1", () -> {
            assertThat(crudContext(WebdavDocument.class).isReadPermitted()).isFalse();
            assertThat(crudContext(WebdavDocumentVersion.class).isReadPermitted()).isFalse();
        });
    }

    @Test
    void lawyerDirectorateAndAdminCanWriteWebdavEntities() {
        for (String username : new String[]{"lawyer", "director", "admin"}) {
            systemAuthenticator.runWithUser(username, () -> {
                CrudEntityContext document = crudContext(WebdavDocument.class);
                assertThat(document.isReadPermitted()).as("%s: read document", username).isTrue();
                assertThat(document.isCreatePermitted()).as("%s: create document", username).isTrue();
                assertThat(document.isUpdatePermitted()).as("%s: update document", username).isTrue();

                CrudEntityContext version = crudContext(WebdavDocumentVersion.class);
                assertThat(version.isReadPermitted()).as("%s: read version", username).isTrue();
                assertThat(version.isCreatePermitted()).as("%s: create version", username).isTrue();
                assertThat(version.isUpdatePermitted()).as("%s: update version", username).isTrue();
            });
        }
    }

    @Test
    void claimCardShowsWebdavLinkColumn() {
        TechClaim claim = existingClaim();

        systemAuthenticator.runWithUser("lawyer", () -> {
            viewBuilders.detail(UiTestUtils.getCurrentView(), TechClaim.class, TechClaimDetailView.class)
                    .editEntity(claim)
                    .open();

            TechClaimDetailView view = UiTestUtils.getCurrentView();
            DataGrid<TechClaimFile> filesDataGrid = UiTestUtils.getComponent(view, "filesDataGrid");

            assertThat(filesDataGrid.getColumnByKey("webdavDocument")).isNotNull();
            assertThat(filesDataGrid.getColumnByKey("webdavDocument").getRenderer())
                    .isInstanceOf(ComponentRenderer.class);
        });
    }

    @Test
    void fileDialogUsesWebdavUploadFieldAndIsReadOnlyForDepotEmployee() {
        TechClaimFile file = existingFile(depot1Claim());

        systemAuthenticator.runWithUser("lawyer", () -> {
            viewBuilders.detail(UiTestUtils.getCurrentView(), TechClaimFile.class, TechClaimFileDetailView.class)
                    .editEntity(file)
                    .open();

            TechClaimFileDetailView view = UiTestUtils.getCurrentView();
            assertThat(UiTestUtils.<Object>getComponent(view, "webdavDocumentField")).isNotNull();
            TypedTextField<?> nameField = UiTestUtils.getComponent(view, "nameField");
            assertThat(nameField.isReadOnly()).isFalse();
        });

        systemAuthenticator.runWithUser("depot1", () -> {
            viewBuilders.detail(UiTestUtils.getCurrentView(), TechClaimFile.class, TechClaimFileDetailView.class)
                    .editEntity(file)
                    .open();

            TechClaimFileDetailView view = UiTestUtils.getCurrentView();
            TypedTextField<?> nameField = UiTestUtils.getComponent(view, "nameField");
            assertThat(nameField.isReadOnly()).isTrue();
        });
    }

    private CrudEntityContext crudContext(Class<?> entityClass) {
        CrudEntityContext context = new CrudEntityContext(metadata.getClass(entityClass));
        accessManager.applyRegisteredConstraints(context);
        return context;
    }

    private TechClaim existingClaim() {
        return unconstrainedDataManager.load(TechClaim.class)
                .all()
                .maxResults(1)
                .list()
                .get(0);
    }

    private TechClaim depot1Claim() {
        return unconstrainedDataManager.load(TechClaim.class)
                .query("select c from wr_TechClaim c where c.originalRepair.depot.id in"
                        + " (select u.depot.id from wr_User u where u.username = 'depot1')"
                        + " or c.repeatedRepair.depot.id in"
                        + " (select u.depot.id from wr_User u where u.username = 'depot1')")
                .maxResults(1)
                .list()
                .get(0);
    }

    private TechClaimFile existingFile(TechClaim claim) {
        TechClaimFile file = unconstrainedDataManager.create(TechClaimFile.class);
        file.setTechClaim(claim);
        file.setName("Тестовый файл");
        return unconstrainedDataManager.save(file);
    }
}
