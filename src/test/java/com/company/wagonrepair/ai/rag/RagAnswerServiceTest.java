package com.company.wagonrepair.ai.rag;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class RagAnswerServiceTest {

    private static final UUID ARTICLE = UUID.fromString("00000000-0000-0000-0000-0000000000a1");

    @Test
    void answerGetsSourcesInPromptLinksInTextAndSourceListAtTheEnd() {
        KnowledgeIndex index = new KnowledgeIndex(new KnowledgeIndexTest.WordHashEmbeddingModel(), 400);
        index.rebuild(List.of(new KnowledgeDocument(ARTICLE, "Сроки этапов претензии",
                "Согласование претензии дирекцией занимает пять рабочих дней.")));
        ScriptedChatModel model = new ScriptedChatModel("Согласование ", "длится пять дней, как у П", "Р-0005.");
        RagAnswerService service = new RagAnswerService(ChatClient.builder(model), index);
        service.setClock(java.time.Clock.fixed(java.time.Instant.parse("2026-12-20T09:00:00Z"), java.time.ZoneOffset.UTC));

        String answer = String.join("", service.answer(new RagQuestion(
                "сколько длится согласование претензии",
                List.of(new ChatTurn("Привет", "Здравствуйте")),
                "Претензия ПР-0005, этап «Согласование», срок этапа 22.12.2026",
                Map.of("ПР-0005", "/techClaims/c5"))).collectList().block());

        assertThat(answer).startsWith("Согласование длится пять дней, как у [ПР-0005](/techClaims/c5).");
        assertThat(answer).contains("[Сроки этапов претензии](/knowledgeArticles/" + ARTICLE + ")");

        String prompt = model.lastPrompt.getContents();
        assertThat(prompt).contains("Сроки этапов претензии", "пять рабочих дней",
                "/knowledgeArticles/" + ARTICLE, "этап «Согласование»", "Здравствуйте",
                "сколько длится согласование претензии", "Сегодня: 20.12.2026");
    }

    @Test
    void nothingFoundIsSaidExplicitly() {
        KnowledgeIndex index = new KnowledgeIndex(new KnowledgeIndexTest.FailingEmbeddingModel(), 400);
        index.rebuild(List.of());
        RagAnswerService service = new RagAnswerService(ChatClient.builder(new ScriptedChatModel("Не знаю.")), index);

        String answer = String.join("", service.answer(new RagQuestion("погода", List.of(), null, Map.of()))
                .collectList().block());

        assertThat(answer).startsWith("Не знаю.").contains("В базе знаний подходящих статей не нашлось");
    }

    /** Модель-заглушка: отдаёт заданные куски ответа и запоминает промпт. */
    static class ScriptedChatModel implements ChatModel {

        private final List<String> tokens;
        Prompt lastPrompt;

        ScriptedChatModel(String... tokens) {
            this.tokens = List.of(tokens);
        }

        @Override
        public ChatResponse call(Prompt prompt) {
            lastPrompt = prompt;
            return new ChatResponse(List.of(new Generation(new AssistantMessage(String.join("", tokens)))));
        }

        @Override
        public Flux<ChatResponse> stream(Prompt prompt) {
            lastPrompt = prompt;
            return Flux.fromIterable(tokens)
                    .map(t -> new ChatResponse(List.of(new Generation(new AssistantMessage(t)))));
        }
    }
}
