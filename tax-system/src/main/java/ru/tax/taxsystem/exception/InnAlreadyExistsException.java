package ru.tax.taxsystem.exception;

public class InnAlreadyExistsException extends RuntimeException {
    public InnAlreadyExistsException(String message) {
        super(message);
    }
}