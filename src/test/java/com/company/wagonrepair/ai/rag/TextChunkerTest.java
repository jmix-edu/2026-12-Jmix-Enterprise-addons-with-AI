package com.company.wagonrepair.ai.rag;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class TextChunkerTest {

    @Test
    void paragraphsAreGroupedUpToLimitAndCarryTheirHeading() {
        String md = """
                # Сроки

                Подготовка претензии - десять рабочих дней.

                Согласование - пять рабочих дней.

                ## Рассмотрение

                Депо рассматривает претензию тридцать дней.
                """;

        List<String> chunks = TextChunker.chunk(md, 60);

        assertThat(chunks).hasSize(3);
        assertThat(chunks.get(0)).startsWith("Сроки").contains("десять рабочих дней");
        assertThat(chunks.get(1)).startsWith("Сроки").contains("пять рабочих дней");
        assertThat(chunks.get(2)).startsWith("Рассмотрение").contains("тридцать дней");
    }

    @Test
    void longParagraphIsSplitBySentences() {
        String sentence = "Предложение номер раз два три. ";
        String md = sentence.repeat(10);

        List<String> chunks = TextChunker.chunk(md, 100);

        assertThat(chunks).hasSizeGreaterThan(2).allSatisfy(c -> assertThat(c.length()).isLessThanOrEqualTo(100));
    }
}
