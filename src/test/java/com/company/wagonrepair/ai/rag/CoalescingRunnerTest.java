package com.company.wagonrepair.ai.rag;

import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

class CoalescingRunnerTest {

    @Test
    void requestsWhileOneIsWaitingAreMergedIntoIt() throws Exception {
        CountDownLatch firstStarted = new CountDownLatch(1);
        CountDownLatch releaseFirst = new CountDownLatch(1);
        AtomicInteger runs = new AtomicInteger();
        CoalescingRunner runner = new CoalescingRunner("test-runner", () -> {
            if (runs.incrementAndGet() == 1) {
                firstStarted.countDown();
                await(releaseFirst);
            }
        });

        runner.request();
        assertThat(firstStarted.await(5, TimeUnit.SECONDS)).isTrue();
        // первый прогон идёт, эти десять запросов должны слиться в один следующий
        java.util.Set<java.util.concurrent.Future<?>> merged = new java.util.HashSet<>();
        for (int i = 0; i < 10; i++) {
            merged.add(runner.request());
        }
        releaseFirst.countDown();
        assertThat(merged).hasSize(1);
        merged.iterator().next().get(5, TimeUnit.SECONDS);

        assertThat(runs.get()).isEqualTo(2);
    }

    private static void await(CountDownLatch latch) {
        try {
            latch.await(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
