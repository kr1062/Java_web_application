package ru.tax.taxsystem.exception;

/**
 * Нарушение правил предметной области (например, оплата сверх суммы начисления).
 * Обрабатывается как ошибка 400 с понятным пользователю сообщением.
 */
public class BusinessException extends RuntimeException {
    public BusinessException(String message) {
        super(message);
    }
}
