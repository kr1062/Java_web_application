package ru.tax.taxsystem.exception;

import jakarta.validation.ConstraintViolationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.sql.SQLException;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("GlobalExceptionHandler: коды ответов и понятные сообщения")
class GlobalExceptionHandlerTest {
    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();
    private final MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/taxpayers");

    @ParameterizedTest(name = "{0} → {1}")
    @CsvSource(delimiter = '|', value = {
            "violates check constraint due_date >= accrual_date | Срок уплаты не может быть раньше даты начисления.",
            "violates check constraint paid_amount <= amount     | Сумма оплаты превышает сумму начисления.",
            "duplicate key value violates taxpayers_inn_key     | Налогоплательщик с таким ИНН уже существует.",
            "duplicate key value violates users_email_key       | Пользователь с таким Email уже существует.",
            "new row violates check constraint taxpayers_check  | Реквизиты не соответствуют типу налогоплательщика",
            "update or delete violates foreign key constraint   | Невозможно удалить запись",
            "something else                                     | Ошибка сохранения данных"
    })
    @DisplayName("Нарушение ограничений БД переводится в сообщение на русском — 409")
    void dataIntegrity(String cause, String expected) {
        ResponseEntity<AppError> response = handler.handleDataIntegrityViolation(
                new DataIntegrityViolationException("db", new SQLException(cause.trim())), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody().getMessage()).startsWith(expected.trim());
        assertThat(response.getBody().getPath()).isEqualTo("/api/v1/taxpayers");
    }

    @Test
    @DisplayName("Непредвиденная ошибка — 500 без технических подробностей")
    void unexpectedError() {
        ResponseEntity<AppError> response = handler.handleGeneral(new NullPointerException("secret internals"), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody().getMessage()).doesNotContain("secret");
    }

    @Test
    @DisplayName("Прочие обработчики возвращают ожидаемые коды")
    void otherHandlers() throws Exception {
        assertThat(handler.handleConflict(new InnAlreadyExistsException("ИНН занят"), request).getStatusCode())
                .isEqualTo(HttpStatus.CONFLICT);
        assertThat(handler.handleBadRequest(new IllegalArgumentException("плохо"), request).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(handler.handleConstraint(new ConstraintViolationException("нарушение", Set.of()), request).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(handler.handleAuth(new BadCredentialsException("bad"), request).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(handler.handleNoResource(new NoResourceFoundException(HttpMethod.GET, "x"), request).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(handler.handleUploadSize(new MaxUploadSizeExceededException(10), request).getStatusCode())
                .isEqualTo(HttpStatus.PAYLOAD_TOO_LARGE);
        assertThat(handler.handleNotFound(new EntityNotFoundException("нет"), request).getBody().getMessage())
                .isEqualTo("нет");
    }
}
