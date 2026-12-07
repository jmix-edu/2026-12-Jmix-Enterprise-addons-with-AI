package com.company.wagonrepair.exception;

/**
 * Письмо-претензию нельзя сформировать по несохранённой претензии.
 */
public class ClaimLetterNotSavedException extends RuntimeException {

    public ClaimLetterNotSavedException() {
        super("Сначала сохраните претензию");
    }
}
