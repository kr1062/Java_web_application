package ru.tax.taxsystem.dto;

import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDate;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class PaymentResponse {
    private Long id;
    private Long taxpayerId;
    private Long taxAccrualId;
    private BigDecimal amount;
    private LocalDate paymentDate;
    private String documentNumber;
}