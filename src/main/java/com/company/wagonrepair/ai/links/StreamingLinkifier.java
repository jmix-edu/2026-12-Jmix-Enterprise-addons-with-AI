package com.company.wagonrepair.ai.links;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.function.UnaryOperator;

/**
 * Ссылки в потоковом ответе: модель отдаёт текст кусками, и номер может разорваться
 * между кусками («П» + «Р-0005»). Держим хвост после последнего пробела, пока не придёт
 * следующий кусок, и не отдаём текст с незакрытой ссылкой Markdown.
 */
public final class StreamingLinkifier {

    static final int MAX_HOLD = 2000;

    private StreamingLinkifier() {
    }

    public static Flux<String> apply(Flux<String> tokens, UnaryOperator<String> linkify) {
        return Flux.defer(() -> {
            StringBuilder buffer = new StringBuilder();
            Flux<String> body = tokens.concatMap(token -> {
                buffer.append(token);
                int cut = safeCut(buffer);
                if (cut <= 0) {
                    return Mono.empty();
                }
                String ready = buffer.substring(0, cut);
                buffer.delete(0, cut);
                return Mono.just(linkify.apply(ready));
            });
            Mono<String> tail = Mono.fromSupplier(() -> linkify.apply(buffer.toString()))
                    .filter(s -> !s.isEmpty());
            return body.concatWith(tail);
        });
    }

    /** Позиция после последнего пробела, до которой нет незакрытых «[» и «(». */
    static int safeCut(CharSequence buffer) {
        int cut = -1;
        int brackets = 0;
        int parens = 0;
        for (int i = 0; i < buffer.length(); i++) {
            char c = buffer.charAt(i);
            switch (c) {
                case '[' -> brackets++;
                case ']' -> brackets = Math.max(0, brackets - 1);
                case '(' -> parens++;
                case ')' -> parens = Math.max(0, parens - 1);
                default -> {
                }
            }
            if (Character.isWhitespace(c) && brackets == 0 && parens == 0) {
                cut = i + 1;
            }
        }
        if (cut < 0 && buffer.length() > MAX_HOLD) {
            return buffer.length();
        }
        return cut;
    }
}
