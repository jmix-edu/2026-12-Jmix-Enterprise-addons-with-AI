package com.company.wagonrepair.ai;

import com.company.wagonrepair.ai.rag.KnowledgeIndex;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AiConfiguration {

    /**
     * Индекс базы знаний. Эмбеддинги - модель Spring AI (OpenRouter, свойство
     * spring.ai.openai.embedding.options.model). С wr.knowledge.embeddings.enabled=false
     * (тесты, контур без доступа к модели) индекс ищет по словам.
     */
    @Bean
    public KnowledgeIndex knowledgeIndex(ObjectProvider<EmbeddingModel> embeddingModel,
                                         @Value("${wr.knowledge.embeddings.enabled:true}") boolean embeddingsEnabled,
                                         @Value("${wr.knowledge.chunk-size:700}") int chunkSize,
                                         @Value("${wr.knowledge.min-score:0.45}") double minScore,
                                         @Value("${wr.knowledge.relative-margin:0.08}") double relativeMargin) {
        KnowledgeIndex index = new KnowledgeIndex(embeddingsEnabled ? embeddingModel.getIfAvailable() : null, chunkSize);
        index.setMinScore(minScore);
        index.setRelativeMargin(relativeMargin);
        return index;
    }
}
