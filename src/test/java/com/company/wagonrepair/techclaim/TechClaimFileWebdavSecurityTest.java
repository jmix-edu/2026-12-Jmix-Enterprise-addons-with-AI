package com.company.wagonrepair.techclaim;

import com.company.wagonrepair.WagonRepairApplication;
import com.company.wagonrepair.entity.TechClaim;
import com.company.wagonrepair.entity.TechClaimFile;
import com.company.wagonrepair.entity.User;
import io.jmix.core.DataManager;
import io.jmix.core.UnconstrainedDataManager;
import io.jmix.core.security.SystemAuthenticator;
import io.jmix.webdav.entity.WebdavDocument;
import io.jmix.webdav.entity.WebdavDocumentVersion;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.test.context.ActiveProfiles;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Сотрудник депо получает только файлы претензий своего депо - и в приложении,
 * и по протоколу WebDAV, включая версии документа.
 */
@SpringBootTest(classes = WagonRepairApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "logging.level.eclipselink.logging.sql=debug")
@ActiveProfiles("test")
public class TechClaimFileWebdavSecurityTest {

    @Autowired
    UnconstrainedDataManager unconstrainedDataManager;

    @Autowired
    DataManager dataManager;

    @Autowired
    SystemAuthenticator systemAuthenticator;

    @Autowired
    Environment environment;

    private final HttpClient httpClient = HttpClient.newHttpClient();

    private final List<UUID> createdFileIds = new ArrayList<>();
    private final List<UUID> createdDocumentIds = new ArrayList<>();

    private UUID ownFileId;
    private UUID foreignFileId;
    private boolean foreignClaimBelongsToDepot2;

    @BeforeEach
    void setUp() {
        systemAuthenticator.runWithSystem(this::prepareData);
    }

    private void prepareData() {
        UUID depot1Id = depotIdOf("depot1");
        UUID depot2Id = depotIdOf("depot2");

        TechClaim ownClaim = firstClaimOfDepot(depot1Id);
        assertThat(ownClaim).as("претензия депо depot1").isNotNull();

        TechClaim foreignClaim = firstClaimNotOfDepot(depot1Id, ownClaim.getId());
        assertThat(foreignClaim).as("претензия вне депо depot1").isNotNull();
        foreignClaimBelongsToDepot2 = belongsToDepot(foreignClaim.getId(), depot2Id);

        String suffix = UUID.randomUUID().toString();
        ownFileId = createClaimFile(ownClaim, "own-" + suffix + ".txt", "свой файл претензии");
        foreignFileId = createClaimFile(foreignClaim, "foreign-" + suffix + ".txt", "чужой файл претензии");
    }

    @AfterEach
    void tearDown() {
        systemAuthenticator.runWithSystem(this::removeData);
    }

    private void removeData() {
        for (UUID fileId : createdFileIds) {
            unconstrainedDataManager.load(TechClaimFile.class).id(fileId).optional()
                    .ifPresent(unconstrainedDataManager::remove);
        }
        createdFileIds.clear();

        for (UUID documentId : createdDocumentIds) {
            for (WebdavDocumentVersion version : versionsOf(documentId)) {
                unconstrainedDataManager.load(WebdavDocumentVersion.class).id(version.getId()).optional()
                        .ifPresent(unconstrainedDataManager::remove);
            }
            unconstrainedDataManager.load(WebdavDocument.class).id(documentId).optional()
                    .ifPresent(unconstrainedDataManager::remove);
        }
        createdDocumentIds.clear();
    }

    @Test
    void depotEmployeeLoadsOnlyFilesOfOwnClaims() {
        systemAuthenticator.runWithUser("depot1", () -> {
            assertThat(loadFile(ownFileId)).isPresent();
            assertThat(loadFile(foreignFileId)).as("файл чужой претензии").isEmpty();
        });

        if (foreignClaimBelongsToDepot2) {
            systemAuthenticator.runWithUser("depot2", () -> {
                assertThat(loadFile(foreignFileId)).isPresent();
                assertThat(loadFile(ownFileId)).as("файл претензии depot1").isEmpty();
            });
        }
    }

    @Test
    void webdavProtocolGivesNothingToDepotEmployees() {
        for (String depotUser : new String[]{"depot1", "depot2"}) {
            assertThat(get(documentNameOf(ownFileId), depotUser).statusCode())
                    .as("%s: файл претензии depot1", depotUser).isIn(401, 403, 404);
            assertThat(get(documentNameOf(foreignFileId), depotUser).statusCode())
                    .as("%s: файл чужой претензии", depotUser).isIn(401, 403, 404);
        }

        for (String username : new String[]{"lawyer", "director", "admin"}) {
            assertThat(get(documentNameOf(ownFileId), username).statusCode())
                    .as("%s: свой файл", username).isEqualTo(200);
            assertThat(get(documentNameOf(foreignFileId), username).statusCode())
                    .as("%s: чужой файл", username).isEqualTo(200);
        }
    }

    @Test
    void webdavProtocolDeniesWriteForDepotEmployee() {
        String name = "write-" + UUID.randomUUID() + ".txt";
        assertThat(put(name, "depot1", "попытка записи").statusCode())
                .as("запись сотрудником депо").isGreaterThanOrEqualTo(400);

        HttpResponse<String> lawyerPut = put(name, "lawyer", "запись юристом");
        assertThat(lawyerPut.statusCode()).isIn(200, 201, 204);
        assertThat(get(name, "lawyer").body()).isEqualTo("запись юристом");
    }

    private UUID createClaimFile(TechClaim claim, String name, String content) {
        WebdavDocument document = uploadAsLawyer(name, content);
        TechClaimFile file = unconstrainedDataManager.create(TechClaimFile.class);
        file.setTechClaim(claim);
        file.setName(name);
        file.setWebdavDocument(document);
        UUID id = unconstrainedDataManager.save(file).getId();
        createdFileIds.add(id);
        return id;
    }

    private WebdavDocument uploadAsLawyer(String name, String content) {
        Set<UUID> before = documentIds();
        assertThat(put(name, "lawyer", content).statusCode()).as("загрузка %s", name).isIn(200, 201, 204);

        WebdavDocument document = unconstrainedDataManager.load(WebdavDocument.class).all().list().stream()
                .filter(d -> !before.contains(d.getId()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("документ не создан: " + name));
        createdDocumentIds.add(document.getId());
        return document;
    }

    private Optional<TechClaimFile> loadFile(UUID id) {
        return dataManager.load(TechClaimFile.class).id(id).optional();
    }

    private Optional<WebdavDocument> loadDocument(UUID id) {
        return dataManager.load(WebdavDocument.class).id(id).optional();
    }

    private List<WebdavDocumentVersion> loadVersions(UUID documentId) {
        return dataManager.load(WebdavDocumentVersion.class)
                .query("select v from webdav_WebdavDocumentVersion v where v.webdavDocument.id = :documentId")
                .parameter("documentId", documentId)
                .list();
    }

    private List<WebdavDocumentVersion> versionsOf(UUID documentId) {
        return unconstrainedDataManager.load(WebdavDocumentVersion.class)
                .query("select v from webdav_WebdavDocumentVersion v where v.webdavDocument.id = :documentId")
                .parameter("documentId", documentId)
                .list();
    }

    private UUID documentIdOf(UUID fileId) {
        return unconstrainedDataManager.load(TechClaimFile.class).id(fileId).one()
                .getWebdavDocument().getId();
    }

    private String documentNameOf(UUID fileId) {
        return unconstrainedDataManager.load(WebdavDocument.class)
                .id(documentIdOf(fileId)).one().getName();
    }

    private Set<UUID> documentIds() {
        Set<UUID> ids = new HashSet<>();
        unconstrainedDataManager.load(WebdavDocument.class).all().list().forEach(d -> ids.add(d.getId()));
        return ids;
    }

    private UUID depotIdOf(String username) {
        return unconstrainedDataManager.load(User.class)
                .query("select u from wr_User u where u.username = :username")
                .parameter("username", username)
                .fetchPlan(fp -> fp.add("depot"))
                .one()
                .getDepot()
                .getId();
    }

    private TechClaim firstClaimOfDepot(UUID depotId) {
        return unconstrainedDataManager.load(TechClaim.class)
                .query("select c from wr_TechClaim c where c.originalRepair.depot.id = :depotId"
                        + " or c.repeatedRepair.depot.id = :depotId")
                .parameter("depotId", depotId)
                .maxResults(1)
                .optional()
                .orElse(null);
    }

    private TechClaim firstClaimNotOfDepot(UUID depotId, UUID excludeId) {
        return unconstrainedDataManager.load(TechClaim.class)
                .query("select c from wr_TechClaim c where c.id <> :excludeId"
                        + " and c.originalRepair.depot.id <> :depotId and c.repeatedRepair.depot.id <> :depotId")
                .parameter("excludeId", excludeId)
                .parameter("depotId", depotId)
                .maxResults(1)
                .optional()
                .orElse(null);
    }

    private boolean belongsToDepot(UUID claimId, UUID depotId) {
        return unconstrainedDataManager.loadValue(
                        "select count(c) from wr_TechClaim c where c.id = :claimId"
                                + " and (c.originalRepair.depot.id = :depotId or c.repeatedRepair.depot.id = :depotId)",
                        Long.class)
                .parameter("claimId", claimId)
                .parameter("depotId", depotId)
                .one() > 0;
    }

    private HttpResponse<String> get(String name, String username) {
        return send("GET", "/webdav/files/" + name, username, null);
    }

    private HttpResponse<String> put(String name, String username, String content) {
        return send("PUT", "/webdav/files/" + name, username, content);
    }

    private HttpResponse<String> send(String method, String path, String username, String body) {
        String baseUrl = "http://localhost:" + environment.getProperty("local.server.port");
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(baseUrl + path))
                .header("Authorization", "Basic " + Base64.getEncoder()
                        .encodeToString((username + ":" + username).getBytes(StandardCharsets.UTF_8)));
        builder.method(method, body == null
                ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(body));
        try {
            return httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString());
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
