package com.company.wagonrepair.claimletter;

import com.company.wagonrepair.WagonRepairApplication;
import com.company.wagonrepair.entity.Contractor;
import com.company.wagonrepair.entity.Depot;
import com.company.wagonrepair.entity.Railway;
import com.company.wagonrepair.entity.Repair;
import com.company.wagonrepair.entity.RepairKind;
import com.company.wagonrepair.entity.Station;
import com.company.wagonrepair.entity.TechClaim;
import com.company.wagonrepair.entity.TechClaimFile;
import com.company.wagonrepair.entity.TechClaimStage;
import com.company.wagonrepair.entity.Wagon;
import com.company.wagonrepair.entity.WagonType;
import com.company.wagonrepair.service.ClaimLetterService;
import com.company.wagonrepair.test_support.AuthenticatedAsAdmin;
import io.jmix.core.AccessManager;
import io.jmix.core.DataManager;
import io.jmix.core.FileRef;
import io.jmix.core.FileStorage;
import io.jmix.core.FileStorageLocator;
import io.jmix.core.Id;
import io.jmix.core.security.SystemAuthenticator;
import io.jmix.reports.yarg.reporting.ReportOutputDocument;
import io.jmix.reports.runner.ReportRunner;
import io.jmix.uiconstraints.accesscontext.UiComponentPolicyContext;
import io.jmix.webdav.entity.WebdavDocument;
import io.jmix.webdav.entity.WebdavDocumentVersion;
import io.jmix.webdav.service.WebdavDocumentVersionsManagementService;
import io.jmix.webdav.service.WebdavDocumentsManagementService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Письмо-претензия: отчёт заполняет все поля шаблона, сервис кладёт письмо
 * в файлы претензии документом WebDAV с версиями и не конфликтует именами
 * документов, кнопка видна только юристу и администратору.
 */
@SpringBootTest(classes = WagonRepairApplication.class)
@ExtendWith(AuthenticatedAsAdmin.class)
@ActiveProfiles("test")
public class ClaimLetterTest {

    private static final String VIEW_ID = "wr_TechClaim.detail";
    private static final String BUTTON_ID = "generateLetterButton";
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    @Autowired
    DataManager dataManager;

    @Autowired
    SystemAuthenticator systemAuthenticator;

    @Autowired
    AccessManager accessManager;

    @Autowired
    ReportRunner reportRunner;

    @Autowired
    ClaimLetterService claimLetterService;

    @Autowired
    FileStorageLocator fileStorageLocator;

    @Autowired
    WebdavDocumentsManagementService webdavDocumentsManagementService;

    @Autowired
    WebdavDocumentVersionsManagementService webdavDocumentVersionsManagementService;

    private final List<UUID> claimIds = new ArrayList<>();
    private final List<UUID> repairIds = new ArrayList<>();
    private final List<UUID> wagonIds = new ArrayList<>();
    private final List<UUID> depotIds = new ArrayList<>();
    private final List<UUID> stationIds = new ArrayList<>();
    private final List<UUID> contractorIds = new ArrayList<>();
    private final List<UUID> railwayIds = new ArrayList<>();
    private final List<UUID> documentIds = new ArrayList<>();

    @Test
    void reportFillsAllTemplateFields() {
        LocalDate originalEnd = LocalDate.of(2026, 3, 14);
        LocalDate repeatedStart = LocalDate.of(2026, 5, 2);
        LocalDate deadline = LocalDate.of(2026, 6, 20);
        String description = "Первая строка описания\nВторая строка описания";

        String inn = uniqueInn();
        TechClaim claim = newClaim("П-" + shortSuffix(), inn,
                new BigDecimal("1234.56"), deadline, description, originalEnd, repeatedStart);

        TechClaim loaded = loadForReport(claim.getId());
        ReportOutputDocument document = reportRunner.byReportCode("claim-letter")
                .addParam("claim", loaded)
                .run();

        byte[] content = document.getContent();
        assertThat(content).startsWith((byte) 'P', (byte) 'K');
        assertThat(document.getDocumentName()).contains("Письмо-претензия")
                .contains(claim.getNumber());

        String text = docxText(content);
        assertThat(text)
                .contains(claim.getNumber())
                .contains(inn)
                .contains(loaded.getRepeatedRepair().getWagon().getNumber())
                .contains(loaded.getOriginalRepair().getNumber())
                .contains(loaded.getRepeatedRepair().getNumber())
                .contains(loaded.getOriginalRepair().getDepot().getName())
                .contains(originalEnd.format(DATE_FORMAT))
                .contains(repeatedStart.format(DATE_FORMAT))
                .contains(deadline.format(DATE_FORMAT))
                .contains("1234,56")
                .contains("Первая строка описания")
                .contains("Вторая строка описания")
                .contains(LocalDate.now().format(DATE_FORMAT));
    }

    @Test
    void emptyFieldsBecomeEmptyStrings() {
        TechClaim claim = newClaim("П-" + shortSuffix(), null, null, null, null,
                LocalDate.of(2026, 4, 1), LocalDate.of(2026, 5, 1));

        ReportOutputDocument document = reportRunner.byReportCode("claim-letter")
                .addParam("claim", loadForReport(claim.getId()))
                .run();

        String text = docxText(document.getContent());
        assertThat(text).doesNotContain("null").doesNotContain("NaN");
    }

    @Test
    void repeatedLetterCreatesSecondFileWithoutTouchingFirst() {
        TechClaim claim = newClaim("П-" + shortSuffix(), uniqueInn(),
                new BigDecimal("500.00"), LocalDate.of(2026, 6, 20), "Описание",
                LocalDate.of(2026, 3, 14), LocalDate.of(2026, 5, 2));

        systemAuthenticator.runWithUser("lawyer", () -> {
            TechClaimFile first = claimLetterService.generateLetter(claim);
            TechClaimFile second = claimLetterService.generateLetter(claim);
            trackDocument(first);
            trackDocument(second);

            assertThat(first.getWebdavDocument().getId())
                    .isNotEqualTo(second.getWebdavDocument().getId());
            assertThat(first.getName()).isNotEqualTo(second.getName());
            assertThat(second.getName()).endsWith(" (2).docx");
            assertThat(first.getName()).endsWith(".docx");

            assertThat(versionsOf(first.getWebdavDocument().getId())).hasSize(1);
            assertThat(versionsOf(second.getWebdavDocument().getId())).hasSize(1);

            TechClaimFile reloadedFirst = dataManager.load(TechClaimFile.class)
                    .id(first.getId()).one();
            assertThat(reloadedFirst.getName()).isEqualTo(first.getName());
            assertThat(reloadedFirst.getWebdavDocument().getId())
                    .isEqualTo(first.getWebdavDocument().getId());
        });
    }

    @Test
    void lettersOfDifferentClaimsAndRepeatHaveNoNameConflict() {
        TechClaim firstClaim = newClaim("П-" + shortSuffix(), uniqueInn(),
                new BigDecimal("100.00"), LocalDate.of(2026, 6, 20), "Описание",
                LocalDate.of(2026, 3, 14), LocalDate.of(2026, 5, 2));
        TechClaim secondClaim = newClaim("П-" + shortSuffix(), uniqueInn(),
                new BigDecimal("200.00"), LocalDate.of(2026, 6, 20), "Описание",
                LocalDate.of(2026, 3, 14), LocalDate.of(2026, 5, 2));

        systemAuthenticator.runWithUser("lawyer", () -> {
            List<TechClaimFile> files = List.of(
                    claimLetterService.generateLetter(firstClaim),
                    claimLetterService.generateLetter(firstClaim),
                    claimLetterService.generateLetter(secondClaim));
            files.forEach(this::trackDocument);

            Set<String> names = new HashSet<>();
            Set<URIKey> uris = new HashSet<>();
            for (TechClaimFile file : files) {
                names.add(file.getName());
                uris.add(new URIKey(file.getWebdavDocument().getFullPath().toString()));
                assertThat(versionsOf(file.getWebdavDocument().getId())).hasSize(1);
            }
            assertThat(names).hasSize(3);
            assertThat(uris).hasSize(3);
        });
    }

    @Test
    void nameAlreadyTakenInCollectionGetsSuffix() {
        TechClaim claim = newClaim("П-" + shortSuffix(), uniqueInn(),
                new BigDecimal("300.00"), LocalDate.of(2026, 6, 20), "Описание",
                LocalDate.of(2026, 3, 14), LocalDate.of(2026, 5, 2));
        String takenName = "Письмо-претензия " + claim.getNumber() + ".docx";

        systemAuthenticator.runWithUser("lawyer", () -> {
            // Документ с таким именем уже лежит в коллекции WebDAV - не файл этой претензии
            FileStorage storage = fileStorageLocator.getDefault();
            FileRef fileRef = storage.saveStream(takenName,
                    new ByteArrayInputStream("занятое имя".getBytes(StandardCharsets.UTF_8)));
            WebdavDocument taken = webdavDocumentsManagementService
                    .createVersioningDocumentByFileRef(fileRef);
            documentIds.add(taken.getId());

            TechClaimFile file = claimLetterService.generateLetter(claim);
            trackDocument(file);

            assertThat(file.getName()).isEqualTo("Письмо-претензия " + claim.getNumber() + " (2).docx");
            assertThat(file.getWebdavDocument().getId()).isNotEqualTo(taken.getId());
        });
    }

    @Test
    void generateLetterButtonVisibleOnlyToLawyerAndAdmin() {
        assertThat(visiblePermittedAs("lawyer")).as("lawyer").isTrue();
        assertThat(visiblePermittedAs("admin")).as("admin").isTrue();
        assertThat(visiblePermittedAs("director")).as("director").isFalse();
        assertThat(visiblePermittedAs("depot1")).as("depot1").isFalse();
    }

    private boolean visiblePermittedAs(String username) {
        return systemAuthenticator.withUser(username, () -> {
            UiComponentPolicyContext context = new UiComponentPolicyContext(VIEW_ID, BUTTON_ID);
            accessManager.applyRegisteredConstraints(context);
            return context.isVisiblePermitted();
        });
    }

    private TechClaim loadForReport(UUID claimId) {
        return dataManager.load(TechClaim.class)
                .id(claimId)
                .fetchPlan(fp -> fp.addFetchPlan(io.jmix.core.FetchPlan.BASE)
                        .add("contractor", io.jmix.core.FetchPlan.BASE)
                        .add("originalRepair", nested -> nested.addFetchPlan(io.jmix.core.FetchPlan.BASE)
                                .add("depot", io.jmix.core.FetchPlan.BASE))
                        .add("repeatedRepair", nested -> nested.addFetchPlan(io.jmix.core.FetchPlan.BASE)
                                .add("wagon", io.jmix.core.FetchPlan.BASE)))
                .one();
    }

    private List<WebdavDocumentVersion> versionsOf(UUID documentId) {
        return dataManager.load(WebdavDocumentVersion.class)
                .query("select v from webdav_WebdavDocumentVersion v where v.webdavDocument.id = :id")
                .parameter("id", documentId)
                .list();
    }

    private void trackDocument(TechClaimFile file) {
        if (file.getWebdavDocument() != null) {
            documentIds.add(file.getWebdavDocument().getId());
        }
    }

    private String docxText(byte[] content) {
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(content))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                if ("word/document.xml".equals(entry.getName())) {
                    ByteArrayOutputStream out = new ByteArrayOutputStream();
                    zip.transferTo(out);
                    String xml = out.toString(StandardCharsets.UTF_8);
                    return xml.replaceAll("<w:br\\s*/>", "\n")
                            .replaceAll("<[^>]+>", "");
                }
            }
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        throw new AssertionError("в DOCX нет word/document.xml");
    }

    private TechClaim newClaim(String numberPrefix, String contractorInn,
                               BigDecimal amount, LocalDate stageDeadline, String description,
                               LocalDate originalEnd, LocalDate repeatedStart) {
        Contractor contractor = newContractor(contractorInn);
        Depot originalDepot = newDepot();
        Depot repeatedDepot = newDepot();
        Wagon wagon = newWagon();

        Repair original = newRepair(wagon, originalDepot,
                LocalDate.of(2026, 2, 10), originalEnd);
        Repair repeated = newRepair(wagon, repeatedDepot, repeatedStart, null);

        TechClaim claim = dataManager.create(TechClaim.class);
        claim.setNumber(numberPrefix);
        claim.setContractor(contractor);
        claim.setOriginalRepair(original);
        claim.setRepeatedRepair(repeated);
        claim.setAmount(amount);
        claim.setStage(TechClaimStage.PREPARATION);
        claim.setStageDeadline(stageDeadline);
        claim.setDescription(description);
        TechClaim saved = dataManager.save(claim);
        claimIds.add(saved.getId());
        return saved;
    }

    private Repair newRepair(Wagon wagon, Depot depot, LocalDate start, LocalDate end) {
        Repair repair = dataManager.create(Repair.class);
        repair.setNumber("РЕМ-" + suffix());
        repair.setWagon(wagon);
        repair.setDepot(depot);
        repair.setRepairKind(RepairKind.TR1);
        repair.setStartDate(start);
        repair.setEndDate(end);
        Repair saved = dataManager.save(repair);
        repairIds.add(saved.getId());
        return saved;
    }

    private Wagon newWagon() {
        Wagon wagon = dataManager.create(Wagon.class);
        wagon.setNumber(String.format("%08d", System.nanoTime() % 100_000_000L));
        wagon.setWagonType(WagonType.GONDOLA);
        Wagon saved = dataManager.save(wagon);
        wagonIds.add(saved.getId());
        return saved;
    }

    private Depot newDepot() {
        String suffix = suffix();

        Railway railway = dataManager.create(Railway.class);
        railway.setName("Тестовая дорога " + suffix);
        railway.setCode("T" + shortSuffix());
        Railway savedRailway = dataManager.save(railway);
        railwayIds.add(savedRailway.getId());

        Station station = dataManager.create(Station.class);
        station.setName("Тестовая станция " + suffix);
        station.setCode(String.format("%06d", System.nanoTime() % 1_000_000L));
        station.setRailway(savedRailway);
        Station savedStation = dataManager.save(station);
        stationIds.add(savedStation.getId());

        Depot depot = dataManager.create(Depot.class);
        depot.setName("Тестовое депо " + suffix);
        depot.setCode("D" + shortSuffix());
        depot.setStation(savedStation);
        depot.setContractor(newContractor(null));
        Depot savedDepot = dataManager.save(depot);
        depotIds.add(savedDepot.getId());
        return savedDepot;
    }

    private Contractor newContractor(String inn) {
        Contractor contractor = dataManager.create(Contractor.class);
        contractor.setName("Тестовый контрагент " + suffix());
        contractor.setInn(inn);
        Contractor saved = dataManager.save(contractor);
        contractorIds.add(saved.getId());
        return saved;
    }

    private static String shortSuffix() {
        String s = suffix();
        return s.substring(s.length() - 8);
    }

    private static String uniqueInn() {
        return String.format("%010d", Math.floorMod(System.nanoTime(), 10_000_000_000L));
    }

    private static String suffix() {
        return Long.toHexString(System.nanoTime());
    }

    @AfterEach
    void tearDown() {
        systemAuthenticator.runWithSystem(() -> {
            claimIds.forEach(id -> remove(id, TechClaim.class));
            repairIds.forEach(id -> remove(id, Repair.class));
            wagonIds.forEach(id -> remove(id, Wagon.class));
            depotIds.forEach(id -> remove(id, Depot.class));
            stationIds.forEach(id -> remove(id, Station.class));
            contractorIds.forEach(id -> remove(id, Contractor.class));
            railwayIds.forEach(id -> remove(id, Railway.class));
            for (UUID documentId : documentIds) {
                for (WebdavDocumentVersion version : versionsOf(documentId)) {
                    remove(version.getId(), WebdavDocumentVersion.class);
                }
                remove(documentId, WebdavDocument.class);
            }
        });
        claimIds.clear();
        repairIds.clear();
        wagonIds.clear();
        depotIds.clear();
        stationIds.clear();
        contractorIds.clear();
        railwayIds.clear();
        documentIds.clear();
    }

    private void remove(UUID id) {
        dataManager.load(Id.of(id, TechClaim.class)).optional().ifPresent(dataManager::remove);
    }

    private <T> void remove(UUID id, Class<T> entityClass) {
        dataManager.load(Id.of(id, entityClass)).optional().ifPresent(dataManager::remove);
    }

    private record URIKey(String uri) {
    }
}
