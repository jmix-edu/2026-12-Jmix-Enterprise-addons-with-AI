package com.company.wagonrepair.service;

import com.company.wagonrepair.ai.rag.CoalescingRunner;
import com.company.wagonrepair.ai.rag.KnowledgeDocument;
import com.company.wagonrepair.ai.rag.KnowledgeIndex;
import com.company.wagonrepair.entity.KnowledgeArticle;
import io.jmix.core.DataManager;
import io.jmix.core.event.EntityChangedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionalEventListener;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.Future;

/**
 * База знаний для ИИ-помощника: учебные статьи из ресурсов при первом старте и индекс
 * для поиска. Индекс строится в фоне (эмбеддинги - запросы к модели) и перестраивается
 * после каждого сохранения статьи.
 */
@Service
public class KnowledgeBaseService {

    private static final Logger log = LoggerFactory.getLogger(KnowledgeBaseService.class);
    static final String SEED_LOCATION = "classpath:com/company/wagonrepair/knowledge/*.md";

    private final DataManager dataManager;
    private final KnowledgeIndex index;
    private final boolean seedEnabled;
    private final CoalescingRunner indexRebuild = new CoalescingRunner("knowledge-index", this::rebuildIndexLogged);

    public KnowledgeBaseService(DataManager dataManager, KnowledgeIndex index,
                                @Value("${wr.knowledge.seed-enabled:true}") boolean seedEnabled) {
        this.dataManager = dataManager;
        this.index = index;
        this.seedEnabled = seedEnabled;
    }

    @EventListener
    public void onApplicationReady(final ApplicationReadyEvent event) {
        if (seedEnabled) {
            seedIfEmpty();
        }
        rebuildIndexAsync();
    }

    @TransactionalEventListener
    public void onArticleChanged(final EntityChangedEvent<KnowledgeArticle> event) {
        rebuildIndexAsync();
    }

    public int seedIfEmpty() {
        long count = dataManager.unconstrained().loadValue("select count(a) from wr_KnowledgeArticle a", Long.class).one();
        if (count > 0) {
            return 0;
        }
        List<KnowledgeArticle> articles = readSeedArticles();
        articles.forEach(a -> dataManager.unconstrained().save(a));
        log.info("База знаний: загружено учебных статей {}", articles.size());
        return articles.size();
    }

    /** Перестроить индекс в фоне; запросы, пришедшие пока перестроение ждёт очереди, склеиваются. */
    public Future<?> rebuildIndexAsync() {
        return indexRebuild.request();
    }

    private void rebuildIndexLogged() {
        try {
            rebuildIndex();
        } catch (RuntimeException e) {
            log.error("Индекс базы знаний не перестроен", e);
        }
    }

    public void rebuildIndex() {
        long started = System.currentTimeMillis();
        List<KnowledgeDocument> documents = dataManager.unconstrained().load(KnowledgeArticle.class)
                .all()
                .list()
                .stream()
                .map(a -> new KnowledgeDocument(a.getId(), a.getTitle(), a.getContent()))
                .toList();
        index.rebuild(documents);
        log.info("Индекс базы знаний: статей {}, фрагментов {}, режим {}, за {} мс",
                documents.size(), index.size(), index.getMode(), System.currentTimeMillis() - started);
    }

    List<KnowledgeArticle> readSeedArticles() {
        try {
            Resource[] resources = new PathMatchingResourcePatternResolver().getResources(SEED_LOCATION);
            return Arrays.stream(resources)
                    .sorted(Comparator.comparing(r -> String.valueOf(r.getFilename())))
                    .map(this::toArticle)
                    .toList();
        } catch (IOException e) {
            throw new IllegalStateException("Не удалось прочитать учебные статьи базы знаний", e);
        }
    }

    /** Первая строка «# Заголовок», вторая «Раздел: ...», дальше текст. */
    private KnowledgeArticle toArticle(Resource resource) {
        try {
            String[] lines = resource.getContentAsString(StandardCharsets.UTF_8).split("\\n", 3);
            KnowledgeArticle article = dataManager.create(KnowledgeArticle.class);
            article.setTitle(lines[0].replaceFirst("^#\\s*", "").strip());
            article.setCategory(lines[1].replaceFirst("^Раздел:\\s*", "").strip());
            article.setContent(lines.length > 2 ? lines[2].strip() : "");
            return article;
        } catch (IOException e) {
            throw new IllegalStateException("Не удалось прочитать " + resource.getFilename(), e);
        }
    }
}
