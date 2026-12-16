package com.company.wagonrepair.ai.rag;

import java.util.UUID;

/** Статья базы знаний в том виде, в каком её видит индекс. */
public record KnowledgeDocument(UUID articleId, String title, String content) {
}
