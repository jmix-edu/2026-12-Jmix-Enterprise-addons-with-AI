package com.company.wagonrepair.ai.rag;

/** Пара «вопрос - ответ» из истории диалога. */
public record ChatTurn(String question, String answer) {
}
