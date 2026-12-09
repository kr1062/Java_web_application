package ru.tax.taxsystem.dto;

import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDate;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class TaxAccrualRequest {
    private Long taxpayerId;
    private Long taxTypeId;
    private LocalDate accrualDate;
    private LocalDate dueDate;
    private BigDecimal amount;
    private String period;
}