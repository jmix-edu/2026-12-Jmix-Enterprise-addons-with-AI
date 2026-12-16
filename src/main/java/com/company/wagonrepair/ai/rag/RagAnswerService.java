package com.company.wagonrepair.ai.rag;

import com.company.wagonrepair.ai.links.Linkifier;
import com.company.wagonrepair.ai.links.StreamingLinkifier;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Ответ по базе знаний (RAG): найти фрагменты статей, отдать их модели вместе с данными
 * записи, потоком вернуть ответ. Ссылки в ответе обязательны и не зависят от модели:
 * номера записей превращаются в ссылки по словарю пользователя, а список источников со
 * ссылками на статьи дописывается в конец ответа кодом.
 */
@Component
public class RagAnswerService {

    static final int TOP_K = 4;

    static final String SYSTEM_PROMPT = """
            Ты помощник юриста и дирекции в системе «Ремонт вагонов»: претензии к депо за повторный \
            ремонт вагонов, сроки этапов, гарантия, порожний пробег.
            Отвечай по-русски, коротко и по делу, Markdown можно.
            Опирайся только на источники из базы знаний и на данные записи из сообщения пользователя. \
            Если ответа в них нет, так и скажи и не придумывай.
            Ссылайся на источники в тексте ссылками Markdown вида [название статьи](адрес) - адреса \
            указаны рядом с источниками.
            Когда говоришь о претензии или ремонте из данных записи, называй их номера как есть \
            (ПР-0005, Р-00104): ссылки на них система поставит сама. Не выдумывай номера, суммы и даты.""";

    static final String NOTHING_FOUND = "_В базе знаний подходящих статей не нашлось._";

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private final ChatClient chatClient;
    private final KnowledgeIndex index;
    private Clock clock = Clock.systemDefaultZone();

    public RagAnswerService(ChatClient.Builder chatClientBuilder, KnowledgeIndex index) {
        this.chatClient = chatClientBuilder.build();
        this.index = index;
    }

    /** Часы для «сегодня» в промпте: без даты модель не ответит, успеваем ли по сроку. */
    void setClock(Clock clock) {
        this.clock = clock;
    }

    public List<KnowledgeHit> findSources(String question) {
        return index.search(question, TOP_K);
    }

    public Flux<String> answer(RagQuestion question) {
        List<KnowledgeHit> hits = findSources(question.text());
        Flux<String> tokens = chatClient.prompt(buildPrompt(question, hits, LocalDate.now(clock))).stream().content();
        return StreamingLinkifier.apply(tokens, text -> Linkifier.linkify(text, question.linksByNumber()))
                .concatWith(Mono.just("\n\n" + sourcesFooter(hits)));
    }

    // Prompt собирается из сообщений, а не строкой-шаблоном: в тексте статей могут быть фигурные скобки
    static Prompt buildPrompt(RagQuestion question, List<KnowledgeHit> hits, LocalDate today) {
        List<Message> messages = new ArrayList<>();
        messages.add(new SystemMessage(SYSTEM_PROMPT));
        for (ChatTurn turn : question.history()) {
            messages.add(new UserMessage(turn.question()));
            messages.add(new AssistantMessage(turn.answer()));
        }
        StringBuilder user = new StringBuilder();
        if (hits.isEmpty()) {
            user.append("Источники из базы знаний: ничего не найдено.\n\n");
        } else {
            user.append("Источники из базы знаний:\n\n");
            for (int i = 0; i < hits.size(); i++) {
                KnowledgeHit hit = hits.get(i);
                user.append('[').append(i + 1).append("] «").append(hit.title())
                        .append("», адрес ").append(hit.url()).append('\n')
                        .append(hit.text()).append("\n\n");
            }
        }
        if (question.context() != null) {
            user.append("Данные записи, о которой спрашивают:\n").append(question.context()).append("\n\n");
        }
        user.append("Сегодня: ").append(today.format(DATE)).append("\n\n");
        user.append("Вопрос: ").append(question.text());
        messages.add(new UserMessage(user.toString()));
        return new Prompt(messages);
    }

    static String sourcesFooter(List<KnowledgeHit> hits) {
        if (hits.isEmpty()) {
            return NOTHING_FOUND;
        }
        return "**Источники:** " + hits.stream()
                .map(hit -> "[" + hit.title() + "](" + hit.url() + ")")
                .collect(Collectors.joining(" · "));
    }
}
