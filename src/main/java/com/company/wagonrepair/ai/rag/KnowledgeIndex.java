package com.company.wagonrepair.ai.rag;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.SimpleVectorStore;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Индекс базы знаний для RAG. Базово: векторы в памяти (SimpleVectorStore), эмбеддинги -
 * модель через OpenRouter. Индекс перестраивается целиком: статей десятки, это секунды.
 * Если эмбеддинги недоступны (нет ключа, поставщик отказал), индекс переходит на поиск
 * по словам - ассистент хуже находит, но работает.
 */
public class KnowledgeIndex {

    public enum Mode {EMPTY, VECTOR, KEYWORD}

    private static final Logger log = LoggerFactory.getLogger(KnowledgeIndex.class);

    private record Chunk(UUID articleId, String title, String text) {
    }

    private record State(Mode mode, @Nullable SimpleVectorStore store, List<Chunk> chunks) {
    }

    private final @Nullable EmbeddingModel embeddingModel;
    private final int chunkSize;
    private double minScore;
    private double relativeMargin = 1.0;
    private volatile State state = new State(Mode.EMPTY, null, List.of());

    public KnowledgeIndex(@Nullable EmbeddingModel embeddingModel, int chunkSize) {
        this.embeddingModel = embeddingModel;
        this.chunkSize = chunkSize;
    }

    /** Порог близости для векторного поиска: ниже - фрагмент не считается найденным. */
    public void setMinScore(double minScore) {
        this.minScore = minScore;
    }

    /**
     * Насколько фрагмент может отставать от лучшего найденного. У многоязычных эмбеддингов
     * посторонние статьи на той же теме набирают 0,45-0,55 при 0,6-0,8 у нужной: абсолютный
     * порог их не отсекает, отставание от лучшего - отсекает.
     */
    public void setRelativeMargin(double relativeMargin) {
        this.relativeMargin = relativeMargin;
    }

    public Mode getMode() {
        return state.mode();
    }

    public int size() {
        return state.chunks().size();
    }

    public void rebuild(List<KnowledgeDocument> documents) {
        List<Chunk> chunks = new ArrayList<>();
        for (KnowledgeDocument doc : documents) {
            for (String text : TextChunker.chunk(doc.content(), chunkSize)) {
                chunks.add(new Chunk(doc.articleId(), doc.title(), text));
            }
        }
        if (embeddingModel == null) {
            state = new State(Mode.KEYWORD, null, chunks);
            return;
        }
        try {
            SimpleVectorStore store = SimpleVectorStore.builder(embeddingModel).build();
            if (!chunks.isEmpty()) {
                store.add(chunks.stream().map(KnowledgeIndex::toDocument).toList());
            }
            state = new State(Mode.VECTOR, store, chunks);
        } catch (RuntimeException e) {
            log.warn("Эмбеддинги недоступны, база знаний ищет по словам: {}", e.getMessage());
            state = new State(Mode.KEYWORD, null, chunks);
        }
    }

    public List<KnowledgeHit> search(String query, int limit) {
        State current = state;
        if (current.mode() == Mode.VECTOR && current.store() != null) {
            try {
                return vectorSearch(current.store(), query, limit);
            } catch (RuntimeException e) {
                log.warn("Векторный поиск не удался, ищу по словам: {}", e.getMessage());
            }
        }
        return keywordSearch(current.chunks(), query, limit);
    }

    private List<KnowledgeHit> vectorSearch(SimpleVectorStore store, String query, int limit) {
        List<Document> found = store.similaritySearch(SearchRequest.builder()
                .query(query)
                .topK(limit * 3)
                .similarityThreshold(minScore)
                .build());
        Map<UUID, KnowledgeHit> best = new LinkedHashMap<>();
        for (Document doc : found) {
            UUID articleId = UUID.fromString((String) doc.getMetadata().get("articleId"));
            double score = doc.getScore() == null ? 0 : doc.getScore();
            best.putIfAbsent(articleId, new KnowledgeHit(articleId,
                    (String) doc.getMetadata().get("title"), doc.getText(), score));
        }
        return keepClose(List.copyOf(best.values()), relativeMargin).stream().limit(limit).toList();
    }

    /** Оставить фрагменты, которые отстают от лучшего не больше чем на margin. */
    static List<KnowledgeHit> keepClose(List<KnowledgeHit> hits, double margin) {
        double top = hits.stream().mapToDouble(KnowledgeHit::score).max().orElse(0);
        return hits.stream().filter(hit -> hit.score() >= top - margin).toList();
    }

    private static List<KnowledgeHit> keywordSearch(List<Chunk> chunks, String query, int limit) {
        Set<String> queryStems = stems(query);
        if (queryStems.isEmpty()) {
            return List.of();
        }
        Map<UUID, KnowledgeHit> best = new LinkedHashMap<>();
        chunks.stream()
                .map(chunk -> {
                    Set<String> chunkStems = stems(chunk.title() + " " + chunk.text());
                    long matched = queryStems.stream().filter(chunkStems::contains).count();
                    return new KnowledgeHit(chunk.articleId(), chunk.title(), chunk.text(),
                            (double) matched / queryStems.size());
                })
                .filter(hit -> hit.score() > 0)
                .sorted(Comparator.comparingDouble(KnowledgeHit::score).reversed())
                .forEach(hit -> best.putIfAbsent(hit.articleId(), hit));
        return best.values().stream().limit(limit).toList();
    }

    /** Грубая основа слова: первые пять букв, короткие слова не считаем. */
    static Set<String> stems(String text) {
        Set<String> result = new HashSet<>();
        for (String word : text.toLowerCase().split("[^\\p{L}\\d]+")) {
            if (word.length() >= 4) {
                result.add(word.substring(0, Math.min(5, word.length())));
            }
        }
        return result;
    }

    private static Document toDocument(Chunk chunk) {
        // заголовок статьи в тексте фрагмента: эмбеддинг «пяти рабочих дней» без него не про претензии
        return new Document(UUID.randomUUID().toString(), chunk.title() + "\n\n" + chunk.text(),
                Map.of("articleId", chunk.articleId().toString(), "title", chunk.title()));
    }
}
