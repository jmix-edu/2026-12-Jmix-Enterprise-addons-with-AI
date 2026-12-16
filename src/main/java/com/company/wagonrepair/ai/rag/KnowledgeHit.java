package com.company.wagonrepair.ai.rag;

import java.util.UUID;

/** Найденный фрагмент статьи: откуда он и насколько близок к вопросу. */
public record KnowledgeHit(UUID articleId, String title, String text, double score) {

    public String url() {
        return "/knowledgeArticles/" + articleId;
    }
}
