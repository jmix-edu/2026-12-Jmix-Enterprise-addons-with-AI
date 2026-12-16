package com.company.wagonrepair.ai.rag;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Фоновая задача, запросы к которой склеиваются: пока прогон ждёт очереди, новые запросы
 * присоединяются к нему. Перестроение индекса с эмбеддингами - секунды и деньги, а при
 * загрузке учебных статей приходит по запросу на каждую статью.
 */
public class CoalescingRunner {

    private final ExecutorService executor;
    private final Runnable task;
    private CompletableFuture<Void> waiting;

    public CoalescingRunner(String threadName, Runnable task) {
        this.task = task;
        this.executor = Executors.newSingleThreadExecutor(r -> {
            Thread thread = new Thread(r, threadName);
            thread.setDaemon(true);
            return thread;
        });
    }

    public synchronized Future<?> request() {
        if (waiting != null) {
            return waiting;
        }
        CompletableFuture<Void> future = new CompletableFuture<>();
        waiting = future;
        executor.execute(() -> {
            synchronized (this) {
                if (waiting == future) {
                    waiting = null;
                }
            }
            try {
                task.run();
                future.complete(null);
            } catch (Throwable e) {
                future.completeExceptionally(e);
            }
        });
        return future;
    }
}
