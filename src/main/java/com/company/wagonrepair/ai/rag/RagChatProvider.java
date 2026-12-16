package com.company.wagonrepair.ai.rag;

import com.vaadin.flow.component.ai.provider.LLMProvider;
import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Flux;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Провайдер ответа для компонента aiChat: вопрос - в RAG, ответ - потоком обратно в чат.
 * Компонент передаёт только текущее сообщение, поэтому историю диалога держим здесь.
 * Ссылки и данные записи собираются в момент вопроса, в потоке UI и под текущим
 * пользователем: дальше поток ответа идёт в другом потоке, где пользователя уже нет.
 */
public class RagChatProvider implements LLMProvider {

    static final int MAX_TURNS = 6;

    private final RagAnswerService answerService;
    private final Supplier<Map<String, String>> linksSupplier;
    private final Supplier<@Nullable String> contextSupplier;
    private final List<ChatTurn> history = new ArrayList<>();

    public RagChatProvider(RagAnswerService answerService,
                           Supplier<Map<String, String>> linksSupplier,
                           Supplier<@Nullable String> contextSupplier) {
        this.answerService = answerService;
        this.linksSupplier = linksSupplier;
        this.contextSupplier = contextSupplier;
    }

    @Override
    public Flux<String> stream(LLMRequest request) {
        String question = request.userMessage();
        RagQuestion ragQuestion = new RagQuestion(question, List.copyOf(history),
                contextSupplier.get(), linksSupplier.get());
        StringBuilder answer = new StringBuilder();
        return answerService.answer(ragQuestion)
                .doOnNext(answer::append)
                .doOnComplete(() -> remember(question, answer.toString()));
    }

    private synchronized void remember(String question, String answer) {
        // список источников в историю не кладём: модель начинает его повторять
        int footer = answer.lastIndexOf("\n\n**Источники:**");
        history.add(new ChatTurn(question, footer > 0 ? answer.substring(0, footer) : answer));
        while (history.size() > MAX_TURNS) {
            history.removeFirst();
        }
    }

    List<ChatTurn> getHistory() {
        return List.copyOf(history);
    }
}
