package ru.tax.taxsystem.exception;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * Единый формат ответа с ошибкой для всех методов REST API.
 */
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "Описание ошибки")
public class AppError {
    @Schema(description = "HTTP-код ответа", example = "404")
    private int status;
    @Schema(description = "Краткое название ошибки", example = "Not Found")
    private String error;
    @Schema(description = "Понятное пользователю сообщение", example = "Налогоплательщик с ID 99 не найден")
    private String message;
    @Schema(description = "Адрес запроса", example = "/api/v1/taxpayers/99")
    private String path;
    @Schema(description = "Время возникновения ошибки")
    private LocalDateTime timestamp;
    @Schema(description = "Ошибки валидации по полям (поле → сообщение)")
    private Map<String, String> details;
}
