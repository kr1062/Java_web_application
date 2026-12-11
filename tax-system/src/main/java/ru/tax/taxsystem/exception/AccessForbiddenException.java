package ru.tax.taxsystem.exception;

/**
 * Попытка обратиться к данным другого налогоплательщика.
 */
public class AccessForbiddenException extends RuntimeException {
    public AccessForbiddenException(String message) {
        super(message);
    }
}
