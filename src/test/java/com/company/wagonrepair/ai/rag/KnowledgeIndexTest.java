package com.company.wagonrepair.ai.rag;

import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class KnowledgeIndexTest {

    private static final UUID DEADLINES = UUID.randomUUID();
    private static final UUID WARRANTY = UUID.randomUUID();

    private static final List<KnowledgeDocument> DOCS = List.of(
            new KnowledgeDocument(DEADLINES, "Сроки этапов претензии",
                    "Согласование претензии дирекцией занимает пять рабочих дней."),
            new KnowledgeDocument(WARRANTY, "Гарантия на деповской ремонт",
                    "Гарантийный срок после деповского ремонта - двенадцать месяцев."));

    @Test
    void vectorSearchReturnsClosestArticleWithTitle() {
        KnowledgeIndex index = new KnowledgeIndex(new WordHashEmbeddingModel(), 400);
        index.rebuild(DOCS);

        List<KnowledgeHit> hits = index.search("какой гарантийный срок после ремонта", 1);

        assertThat(index.getMode()).isEqualTo(KnowledgeIndex.Mode.VECTOR);
        assertThat(hits).singleElement().satisfies(hit -> {
            assertThat(hit.articleId()).isEqualTo(WARRANTY);
            assertThat(hit.title()).isEqualTo("Гарантия на деповской ремонт");
        });
    }

    @Test
    void failingEmbeddingsFallBackToKeywordSearch() {
        KnowledgeIndex index = new KnowledgeIndex(new FailingEmbeddingModel(), 400);
        index.rebuild(DOCS);

        List<KnowledgeHit> hits = index.search("сколько дней согласование претензии", 3);

        assertThat(index.getMode()).isEqualTo(KnowledgeIndex.Mode.KEYWORD);
        assertThat(hits).isNotEmpty();
        assertThat(hits.get(0).articleId()).isEqualTo(DEADLINES);
    }

    @Test
    void oneHitPerArticle() {
        KnowledgeIndex index = new KnowledgeIndex(new WordHashEmbeddingModel(), 60);
        index.rebuild(List.of(new KnowledgeDocument(WARRANTY, "Гарантия",
                "Гарантия двенадцать месяцев.\n\nГарантия не действует при нарушении эксплуатации.")));

        assertThat(index.search("гарантия", 5)).hasSize(1);
    }

    @Test
    void hitsFarBelowTheBestOneAreDropped() {
        List<KnowledgeHit> hits = List.of(
                new KnowledgeHit(DEADLINES, "Сроки", "...", 0.66),
                new KnowledgeHit(WARRANTY, "Гарантия", "...", 0.60),
                new KnowledgeHit(UUID.randomUUID(), "Доступ депо", "...", 0.56));

        assertThat(KnowledgeIndex.keepClose(hits, 0.08)).extracting(KnowledgeHit::title)
                .containsExactly("Сроки", "Гарантия");
    }

    /** Мешок слов: одинаковые основы слов дают близкие векторы - без сети и модели. */
    static class WordHashEmbeddingModel implements EmbeddingModel {

        static final int DIM = 256;

        @Override
        public EmbeddingResponse call(EmbeddingRequest request) {
            List<Embedding> result = new ArrayList<>();
            for (int i = 0; i < request.getInstructions().size(); i++) {
                result.add(new Embedding(vector(request.getInstructions().get(i)), i));
            }
            return new EmbeddingResponse(result);
        }

        @Override
        public float[] embed(Document document) {
            return vector(document.getText());
        }

        @Override
        public int dimensions() {
            return DIM;
        }

        static float[] vector(String text) {
            float[] v = new float[DIM];
            for (String word : text.toLowerCase().split("[^\\p{L}\\d]+")) {
                if (word.length() < 4) {
                    continue;
                }
                String stem = word.substring(0, Math.min(5, word.length()));
                v[Math.floorMod(stem.hashCode(), DIM)] += 1;
            }
            return v;
        }
    }

    static class FailingEmbeddingModel extends WordHashEmbeddingModel {
        @Override
        public EmbeddingResponse call(EmbeddingRequest request) {
            throw new IllegalStateException("403 provider ToS");
        }

        @Override
        public float[] embed(Document document) {
            throw new IllegalStateException("403 provider ToS");
        }
    }
}
