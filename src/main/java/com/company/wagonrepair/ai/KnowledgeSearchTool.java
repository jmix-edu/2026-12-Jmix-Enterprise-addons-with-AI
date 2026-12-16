package com.company.wagonrepair.ai;

import com.company.wagonrepair.ai.rag.KnowledgeHit;
import com.company.wagonrepair.ai.rag.KnowledgeIndex;
import com.company.wagonrepair.entity.KnowledgeArticle;
import io.jmix.aitools.tool.AiToolStatusPublisher;
import io.jmix.aitools.tool.JmixAiTool;
import io.jmix.core.AccessManager;
import io.jmix.core.Metadata;
import io.jmix.core.accesscontext.CrudEntityContext;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Инструмент ассистента по данным (AI Tools): поиск по базе знаний. Так ассистент из
 * «ИИ - Чаты» отвечает и о данных, и о регламентах, и ссылается на статьи.
 */
@Component
public class KnowledgeSearchTool implements JmixAiTool {

    private static final int LIMIT = 4;

    private final KnowledgeIndex index;
    private final AccessManager accessManager;
    private final Metadata metadata;
    private final AiToolStatusPublisher statusPublisher;

    public KnowledgeSearchTool(KnowledgeIndex index, AccessManager accessManager,
                               Metadata metadata, AiToolStatusPublisher statusPublisher) {
        this.index = index;
        this.accessManager = accessManager;
        this.metadata = metadata;
        this.statusPublisher = statusPublisher;
    }

    @Tool(name = "searchKnowledgeBase",
            description = "Поиск по базе знаний: регламент претензионной работы и сроки этапов, гарантия на " +
                    "деповской ремонт, документы к претензии, расчёт суммы, порожний пробег, доступ депо. " +
                    "Возвращает фрагменты статей со ссылками Markdown. В ответе пользователю ссылайся на " +
                    "статьи этими ссылками без изменений.")
    public String searchKnowledgeBase(
            @ToolParam(description = "Вопрос или ключевые слова на русском") String query,
            ToolContext toolContext) {
        CrudEntityContext access = new CrudEntityContext(metadata.getClass(KnowledgeArticle.class));
        accessManager.applyRegisteredConstraints(access);
        if (!access.isReadPermitted()) {
            return "Нет доступа к базе знаний.";
        }
        String message = "Ищу в базе знаний";
        statusPublisher.update(message, toolContext);
        List<KnowledgeHit> hits = index.search(query, LIMIT);
        statusPublisher.complete(message, hits.size() + " статей", toolContext);
        if (hits.isEmpty()) {
            return "В базе знаний ничего не нашлось.";
        }
        return hits.stream()
                .map(hit -> "Статья: [" + hit.title() + "](" + hit.url() + ")\n" + hit.text())
                .collect(Collectors.joining("\n\n---\n\n"));
    }
}
