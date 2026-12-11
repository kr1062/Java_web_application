package ru.tax.taxsystem.exception;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Централизованная обработка ошибок REST API.
 * Пользователь получает понятное сообщение в едином формате {@link AppError},
 * а подробности (класс исключения, трассировка стека) пишутся только в журнал.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(EntityNotFoundException.class)
    public ResponseEntity<AppError> handleNotFound(EntityNotFoundException ex, HttpServletRequest request) {
        log.info("Не найдено: {} ({})", ex.getMessage(), request.getRequestURI());
        return build(HttpStatus.NOT_FOUND, ex.getMessage(), request, null);
    }

    @ExceptionHandler({InnAlreadyExistsException.class, EmailAlreadyExistsException.class})
    public ResponseEntity<AppError> handleConflict(RuntimeException ex, HttpServletRequest request) {
        log.info("Конфликт данных: {}", ex.getMessage());
        return build(HttpStatus.CONFLICT, ex.getMessage(), request, null);
    }

    @ExceptionHandler({BusinessException.class, IllegalArgumentException.class})
    public ResponseEntity<AppError> handleBadRequest(RuntimeException ex, HttpServletRequest request) {
        log.info("Отклонён запрос {}: {}", request.getRequestURI(), ex.getMessage());
        return build(HttpStatus.BAD_REQUEST, ex.getMessage(), request, null);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<AppError> handleValidation(MethodArgumentNotValidException ex, HttpServletRequest request) {
        Map<String, String> details = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors()
                .forEach(e -> details.putIfAbsent(e.getField(), e.getDefaultMessage()));
        String message = details.isEmpty()
                ? "Некорректные данные запроса"
                : "Проверьте введённые данные: " + String.join("; ", details.values());
        log.info("Ошибка валидации {}: {}", request.getRequestURI(), details);
        return build(HttpStatus.BAD_REQUEST, message, request, details);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<AppError> handleConstraint(ConstraintViolationException ex, HttpServletRequest request) {
        return build(HttpStatus.BAD_REQUEST, "Некорректные параметры запроса", request, null);
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class,
            MissingServletRequestParameterException.class})
    public ResponseEntity<AppError> handleMalformed(Exception ex, HttpServletRequest request) {
        log.info("Некорректный запрос {}: {}", request.getRequestURI(), ex.getMessage());
        return build(HttpStatus.BAD_REQUEST, "Некорректный формат запроса или параметров", request, null);
    }

    @ExceptionHandler({AccessDeniedException.class, AccessForbiddenException.class})
    public ResponseEntity<AppError> handleForbidden(RuntimeException ex, HttpServletRequest request) {
        log.warn("Отказ в доступе к {}: {}", request.getRequestURI(), ex.getMessage());
        String message = ex instanceof AccessForbiddenException ? ex.getMessage() : "Недостаточно прав для выполнения операции";
        return build(HttpStatus.FORBIDDEN, message, request, null);
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<AppError> handleAuth(AuthenticationException ex, HttpServletRequest request) {
        return build(HttpStatus.UNAUTHORIZED, "Требуется вход в систему", request, null);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<AppError> handleMethod(HttpRequestMethodNotSupportedException ex, HttpServletRequest request) {
        return build(HttpStatus.METHOD_NOT_ALLOWED, "Метод " + ex.getMethod() + " не поддерживается для этого адреса", request, null);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<AppError> handleNoResource(NoResourceFoundException ex, HttpServletRequest request) {
        return build(HttpStatus.NOT_FOUND, "Ресурс не найден", request, null);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<AppError> handleUploadSize(MaxUploadSizeExceededException ex, HttpServletRequest request) {
        return build(HttpStatus.PAYLOAD_TOO_LARGE, "Размер файла превышает 10 МБ", request, null);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<AppError> handleDataIntegrityViolation(DataIntegrityViolationException ex, HttpServletRequest request) {
        String message = "Ошибка сохранения данных: нарушены ограничения целостности.";
        String cause = ex.getMostSpecificCause().getMessage();

        if (cause != null) {
            if (cause.contains("due_date >= accrual_date")) {
                message = "Срок уплаты не может быть раньше даты начисления.";
            } else if (cause.contains("paid_amount <= amount")) {
                message = "Сумма оплаты превышает сумму начисления.";
            } else if (cause.contains("taxpayers_inn_key")) {
                message = "Налогоплательщик с таким ИНН уже существует.";
            } else if (cause.contains("users_email_key")) {
                message = "Пользователь с таким Email уже существует.";
            } else if (cause.contains("taxpayers_check")) {
                message = "Реквизиты не соответствуют типу налогоплательщика: у юр. лица ИНН из 10 цифр, КПП и ОГРН из 13 цифр; "
                        + "у ИП — ИНН из 12 цифр и ОГРНИП из 15 цифр; у физ. лица — ИНН из 12 цифр без КПП и ОГРН.";
            } else if (cause.contains("foreign key") || cause.contains("внешнего ключа")) {
                message = "Невозможно удалить запись, так как она используется в других разделах системы.";
            }
        }
        log.warn("Нарушение целостности при {}: {}", request.getRequestURI(), cause);
        return build(HttpStatus.CONFLICT, message, request, null);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<AppError> handleGeneral(Exception ex, HttpServletRequest request) {
        log.error("Непредвиденная ошибка при обработке {} {}", request.getMethod(), request.getRequestURI(), ex);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "Внутренняя ошибка сервера. Попробуйте позже.", request, null);
    }

    static ResponseEntity<AppError> build(HttpStatus status, String message, HttpServletRequest request,
                                          Map<String, String> details) {
        AppError error = AppError.builder()
                .status(status.value())
                .error(status.getReasonPhrase())
                .message(message)
                .path(request != null ? request.getRequestURI() : null)
                .timestamp(LocalDateTime.now())
                .details(details)
                .build();
        return new ResponseEntity<>(error, status);
    }
}
