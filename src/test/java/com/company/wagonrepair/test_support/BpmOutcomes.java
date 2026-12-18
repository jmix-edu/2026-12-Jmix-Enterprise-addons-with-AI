package com.company.wagonrepair.test_support;

import io.jmix.bpm.data.outcome.Outcome;
import io.jmix.bpm.data.outcome.OutcomesContainer;

import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * Переменные завершения задачи так, как их кладёт форма задачи: {@code <taskKey>_result}
 * - контейнер исходов, а не строка, иначе условие шлюза не находит исход.
 */
public final class BpmOutcomes {

    private BpmOutcomes() {
    }

    public static Map<String, Object> of(String taskKey, String outcomeId, String user) {
        Outcome outcome = new Outcome();
        outcome.setOutcomeId(outcomeId);
        outcome.setTaskDefinitionKey(taskKey);
        outcome.setUser(user);
        outcome.setDate(new Date());

        OutcomesContainer container = new OutcomesContainer();
        container.setOutcomes(List.of(outcome));
        return Map.of(taskKey + "_result", container);
    }
}
