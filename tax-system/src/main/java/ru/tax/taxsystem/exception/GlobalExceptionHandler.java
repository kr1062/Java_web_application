package ru.tax.taxsystem.exception;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import java.time.LocalDateTime;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(EntityNotFoundException.class)
    public ResponseEntity<AppError> handleNotFound(EntityNotFoundException ex) {
        return buildResponse(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(InnAlreadyExistsException.class)
    public ResponseEntity<AppError> handleInnExists(InnAlreadyExistsException ex) {
        return buildResponse(HttpStatus.CONFLICT, ex.getMessage());
    }

    @ExceptionHandler(EmailAlreadyExistsException.class)
    public ResponseEntity<AppError> handleEmailExists(EmailAlreadyExistsException ex) {
        return buildResponse(HttpStatus.CONFLICT, ex.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<AppError> handleIllegalArgument(IllegalArgumentException ex) {
        return buildResponse(HttpStatus.BAD_REQUEST, ex.getMessage());
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<AppError> handleDataIntegrityViolation(DataIntegrityViolationException ex) {
        String message = "Ошибка сохранения данных.";
        String cause = ex.getMostSpecificCause().getMessage();

        if (cause != null) {
            if (cause.contains("tax_accruals_check") && cause.contains("due_date >= accrual_date")) {
                message = "Срок уплаты не может быть раньше даты начисления.";
            } else if (cause.contains("payments_tax_accrual_id_fkey")) {
                message = "Невозможно удалить начисление, так как по нему уже есть платежи.";
            } else if (cause.contains("taxpayers_inn_key")) {
                message = "Налогоплательщик с таким ИНН уже существует.";
            } else if (cause.contains("users_email_key")) {
                message = "Пользователь с таким Email уже существует.";
            } else if (cause.contains("нарушает ограничение внешнего ключа")) {
                message = "Невозможно удалить запись, так как она используется в других разделах системы.";
            }
        }
        return buildResponse(HttpStatus.CONFLICT, message);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<AppError> handleGeneral(Exception ex) {
        return buildResponse(HttpStatus.INTERNAL_SERVER_ERROR, "Внутренняя ошибка сервера. Попробуйте позже.");
    }

    private ResponseEntity<AppError> buildResponse(HttpStatus status, String message) {
        AppError error = AppError.builder()
                .status(status.value())
                .message(message)
                .timestamp(LocalDateTime.now())
                .build();
        return new ResponseEntity<>(error, status);
    }
}