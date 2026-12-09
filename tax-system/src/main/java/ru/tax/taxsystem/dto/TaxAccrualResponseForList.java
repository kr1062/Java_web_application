package ru.tax.taxsystem.dto;

import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDate;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class TaxAccrualResponseForList {
    private Long id;
    private String taxTypeName;
    private LocalDate accrualDate;
    private LocalDate dueDate;
    private BigDecimal amount;
    private BigDecimal paidAmount;
    private String status;
    private String period;
}