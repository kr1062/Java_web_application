package ru.tax.taxsystem.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
@Schema(description = "Новое начисление налога")
public class TaxAccrualRequest {
    @NotNull(message = "Не указан налогоплательщик")
    private Long taxpayerId;

    @NotNull(message = "Не указан вид налога")
    private Long taxTypeId;

    @NotNull(message = "Дата начисления обязательна")
    private LocalDate accrualDate;

    @NotNull(message = "Срок уплаты обязателен")
    private LocalDate dueDate;

    @NotNull(message = "Сумма обязательна")
    @DecimalMin(value = "0.01", message = "Сумма должна быть больше нуля")
    @Digits(integer = 13, fraction = 2, message = "Сумма: не более 13 цифр до запятой и 2 после")
    private BigDecimal amount;

    @NotBlank(message = "Период обязателен")
    @Size(max = 20, message = "Период не длиннее 20 символов")
    @Schema(example = "2026-Q1")
    private String period;
}
