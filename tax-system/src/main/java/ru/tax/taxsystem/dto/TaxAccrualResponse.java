package ru.tax.taxsystem.dto;

import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDate;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class TaxAccrualResponse {
    private Long id;
    private Long taxpayerId;
    private Long taxTypeId;
    private String taxTypeName;
    private LocalDate accrualDate;
    private LocalDate dueDate;
    private BigDecimal amount;
    private BigDecimal paidAmount;
    private BigDecimal penalty;
    private String status;
    private String period;
}