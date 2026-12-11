package ru.tax.taxsystem.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
@Schema(description = "Новый платёж")
public class PaymentRequest {
    @NotNull(message = "Не указан налогоплательщик")
    private Long taxpayerId;

    @Schema(description = "Начисление, в счёт которого вносится платёж (необязательно)")
    private Long taxAccrualId;

    @NotNull(message = "Сумма обязательна")
    @DecimalMin(value = "0.01", message = "Сумма платежа должна быть больше нуля")
    @Digits(integer = 13, fraction = 2, message = "Сумма: не более 13 цифр до запятой и 2 после")
    private BigDecimal amount;

    @NotNull(message = "Дата платежа обязательна")
    @PastOrPresent(message = "Дата платежа не может быть в будущем")
    private LocalDate paymentDate;

    @NotBlank(message = "Номер документа обязателен")
    @Size(max = 50, message = "Номер документа не длиннее 50 символов")
    @Schema(example = "Платёжное поручение № 125")
    private String documentNumber;
}
