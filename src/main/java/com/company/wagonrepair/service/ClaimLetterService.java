package com.company.wagonrepair.service;

import com.company.wagonrepair.entity.TechClaim;
import com.company.wagonrepair.entity.TechClaimFile;
import com.company.wagonrepair.exception.ClaimLetterNotSavedException;
import io.jmix.core.DataManager;
import io.jmix.core.FetchPlan;
import io.jmix.core.FileRef;
import io.jmix.core.FileStorage;
import io.jmix.core.FileStorageLocator;
import io.jmix.reports.yarg.reporting.ReportOutputDocument;
import io.jmix.reports.runner.ReportRunner;
import io.jmix.webdav.entity.WebdavDocument;
import io.jmix.webdav.service.WebdavDocumentsManagementService;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.util.List;

/**
 * Формирует письмо-претензию отчётом и кладёт его в файлы претензии
 * документом WebDAV с версиями. Бизнес-логика без UI.
 */
@Service
public class ClaimLetterService {

    private static final String REPORT_CODE = "claim-letter";
    private static final String NAME_PREFIX = "Письмо-претензия ";
    private static final String DOCX_EXTENSION = ".docx";

    private final DataManager dataManager;
    private final ReportRunner reportRunner;
    private final FileStorageLocator fileStorageLocator;
    private final WebdavDocumentsManagementService webdavDocumentsManagementService;

    public ClaimLetterService(DataManager dataManager,
                              ReportRunner reportRunner,
                              FileStorageLocator fileStorageLocator,
                              WebdavDocumentsManagementService webdavDocumentsManagementService) {
        this.dataManager = dataManager;
        this.reportRunner = reportRunner;
        this.fileStorageLocator = fileStorageLocator;
        this.webdavDocumentsManagementService = webdavDocumentsManagementService;
    }

    /**
     * Строит письмо по сохранённым данным претензии и создаёт файл.
     * Претензия перечитывается правами текущего пользователя.
     */
    public TechClaimFile generateLetter(TechClaim claim) {
        if (claim == null || claim.getId() == null) {
            throw new ClaimLetterNotSavedException();
        }

        // Делегат отчёта читает ссылки: без плана он упадёт на невыбранных полях
        TechClaim loaded = dataManager.load(TechClaim.class)
                .id(claim.getId())
                .fetchPlan(fp -> fp.addFetchPlan(FetchPlan.BASE)
                        .add("contractor", FetchPlan.BASE)
                        .add("originalRepair", nested -> nested.addFetchPlan(FetchPlan.BASE)
                                .add("depot", FetchPlan.BASE))
                        .add("repeatedRepair", nested -> nested.addFetchPlan(FetchPlan.BASE)
                                .add("wagon", FetchPlan.BASE)))
                .one();

        ReportOutputDocument document = reportRunner.byReportCode(REPORT_CODE)
                .addParam("claim", loaded)
                .run();

        String name = uniqueName(reportName(document.getDocumentName(), loaded));
        FileRef fileRef = fileStorage().saveStream(name, new ByteArrayInputStream(document.getContent()));
        WebdavDocument webdavDocument =
                webdavDocumentsManagementService.createVersioningDocumentByFileRef(fileRef);

        TechClaimFile file = dataManager.create(TechClaimFile.class);
        file.setTechClaim(loaded);
        file.setName(name);
        file.setWebdavDocument(webdavDocument);
        return dataManager.save(file);
    }

    /**
     * Имя из отчёта; если подстановка номера не сработала, имя строится здесь.
     */
    private static String reportName(String documentName, TechClaim claim) {
        if (documentName != null && !documentName.isBlank() && !documentName.contains("${")) {
            return documentName;
        }
        return NAME_PREFIX + claim.getNumber() + DOCX_EXTENSION;
    }

    /**
     * Имя документа WebDAV уникально в коллекции, а не в пределах претензии:
     * проверяем всю таблицу документов и добавляем " (N)" перед расширением.
     */
    private String uniqueName(String baseName) {
        if (!nameTaken(baseName)) {
            return baseName;
        }
        String stem = baseName;
        String extension = "";
        int dot = baseName.lastIndexOf('.');
        if (dot > 0) {
            stem = baseName.substring(0, dot);
            extension = baseName.substring(dot);
        }
        for (int index = 2; ; index++) {
            String candidate = stem + " (" + index + ")" + extension;
            if (!nameTaken(candidate)) {
                return candidate;
            }
        }
    }

    private boolean nameTaken(String name) {
        List<String> names = dataManager.loadValue(
                        "select d.name from webdav_WebdavDocument d where d.name = :name", String.class)
                .parameter("name", name)
                .list();
        return !names.isEmpty();
    }

    private FileStorage fileStorage() {
        return fileStorageLocator.getDefault();
    }
}
