package com.company.wagonrepair.ai.rag;

import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;

/**
 * Вопрос к ассистенту по регламентам.
 *
 * @param context      данные записи, о которой спрашивают (карточка претензии), или null
 * @param linksByNumber номера записей, на которые текущий пользователь может перейти, и их адреса
 */
public record RagQuestion(String text,
                          List<ChatTurn> history,
                          @Nullable String context,
                          java.util.Map<String, String> linksByNumber) {

    public RagQuestion {
        history = List.copyOf(history);
        linksByNumber = Map.copyOf(linksByNumber);
    }
}
