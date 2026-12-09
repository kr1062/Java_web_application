package ru.tax.taxsystem.dto;

import lombok.*;
import java.math.BigDecimal;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class TaxDeclarationRequest {
    private Long taxpayerId;
    private Long taxTypeId;
    private String period;
    private BigDecimal declaredAmount;
}