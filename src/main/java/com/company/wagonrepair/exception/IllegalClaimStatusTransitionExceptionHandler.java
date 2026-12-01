package com.company.wagonrepair.exception;

import io.jmix.flowui.Notifications;
import io.jmix.flowui.exception.AbstractUiExceptionHandler;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/**
 * Показывает пользователю сообщение о недопустимом переходе статуса заявки
 * вместо стандартного диалога с трассировкой стека.
 */
@Component
public class IllegalClaimStatusTransitionExceptionHandler extends AbstractUiExceptionHandler {

    private final Notifications notifications;

    public IllegalClaimStatusTransitionExceptionHandler(Notifications notifications) {
        super(IllegalClaimStatusTransitionException.class.getName());
        this.notifications = notifications;
    }

    @Override
    protected boolean canHandle(String className, String message, @Nullable Throwable throwable) {
        return findTransition(throwable) != null;
    }

    @Override
    protected void doHandle(String className, String message, @Nullable Throwable throwable) {
        IllegalClaimStatusTransitionException exception = findTransition(throwable);
        String text = exception != null ? exception.getMessage() : message;
        notifications.create(text)
                .withType(Notifications.Type.ERROR)
                .show();
    }

    /**
     * Jmix может обернуть исключение, поэтому ищем его в цепочке причин.
     */
    @Nullable
    private static IllegalClaimStatusTransitionException findTransition(@Nullable Throwable throwable) {
        for (Throwable current = throwable; current != null; current = current.getCause()) {
            if (current instanceof IllegalClaimStatusTransitionException exception) {
                return exception;
            }
            if (current.getCause() == current) {
                break;
            }
        }
        return null;
    }
}
