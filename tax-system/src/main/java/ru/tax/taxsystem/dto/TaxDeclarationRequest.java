package ru.tax.taxsystem.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import lombok.*;

import java.math.BigDecimal;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
@Schema(description = "Новая налоговая декларация")
public class TaxDeclarationRequest {
    @NotNull(message = "Не указан налогоплательщик")
    private Long taxpayerId;

    @NotNull(message = "Не указан вид налога")
    private Long taxTypeId;

    @NotBlank(message = "Период декларации обязателен для заполнения")
    @Size(max = 20, message = "Период не длиннее 20 символов")
    @Schema(example = "2026-Q1")
    private String period;

    @NotNull(message = "Сумма декларации обязательна")
    @DecimalMin(value = "0.01", message = "Сумма декларации должна быть больше нуля")
    @Digits(integer = 13, fraction = 2, message = "Сумма: не более 13 цифр до запятой и 2 после")
    private BigDecimal declaredAmount;
}
