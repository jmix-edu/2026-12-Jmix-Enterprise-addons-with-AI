package com.company.wagonrepair.exception;

/**
 * Недопустимый переход статуса заявки на ремонт. Текст уже локализован
 * тем, кто бросает исключение.
 */
public class IllegalClaimStatusTransitionException extends RuntimeException {

    public IllegalClaimStatusTransitionException(String message) {
        super(message);
    }
}
