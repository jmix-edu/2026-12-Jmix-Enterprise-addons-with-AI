package com.company.wagonrepair.ai.links;

import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class LinkifierTest {

    private static final Map<String, String> URLS = Map.of(
            "ПР-0005", "/techClaims/a5",
            "Р-00104", "/repairs/r104");

    @Test
    void knownNumbersBecomeMarkdownLinks() {
        String text = Linkifier.linkify("Претензия ПР-0005 по ремонту Р-00104 на согласовании.", URLS);

        assertThat(text).isEqualTo(
                "Претензия [ПР-0005](/techClaims/a5) по ремонту [Р-00104](/repairs/r104) на согласовании.");
    }

    @Test
    void unknownNumberStaysPlain() {
        // номер, которого нет в словаре (нет прав на запись или модель его выдумала), ссылкой не становится
        assertThat(Linkifier.linkify("См. ПР-0099.", URLS)).isEqualTo("См. ПР-0099.");
    }

    @Test
    void existingLinkIsNotWrappedTwice() {
        String text = "Готово: [ПР-0005](/techClaims/a5) и [претензия ПР-0005](/techClaims/a5).";

        assertThat(Linkifier.linkify(text, URLS)).isEqualTo(text);
    }

    @Test
    void numberInsideLongerTokenIsIgnored() {
        assertThat(Linkifier.linkify("код ПР-00051 и XПР-0005", URLS)).isEqualTo("код ПР-00051 и XПР-0005");
    }

    @Test
    void streamCutInsideNumberStillProducesLink() {
        Flux<String> tokens = Flux.fromIterable(List.of("Претензия П", "Р-00", "05 на со", "гласовании"));

        String joined = String.join("", StreamingLinkifier.apply(tokens, s -> Linkifier.linkify(s, URLS))
                .collectList().block());

        assertThat(joined).isEqualTo("Претензия [ПР-0005](/techClaims/a5) на согласовании");
    }

    @Test
    void streamCutInsideExistingLinkIsNotDoubled() {
        Flux<String> tokens = Flux.fromIterable(List.of("См. [ПР-0", "005](/tech", "Claims/a5) и ПР-0005."));

        String joined = String.join("", StreamingLinkifier.apply(tokens, s -> Linkifier.linkify(s, URLS))
                .collectList().block());

        assertThat(joined).isEqualTo("См. [ПР-0005](/techClaims/a5) и [ПР-0005](/techClaims/a5).");
    }
}
