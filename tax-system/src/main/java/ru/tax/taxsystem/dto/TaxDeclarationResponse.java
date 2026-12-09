package ru.tax.taxsystem.dto;

import lombok.*;
import java.math.BigDecimal;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class TaxDeclarationResponse {
    private Long id;
    private Long taxpayerId;
    private Long taxTypeId;
    private String taxTypeName;
    private String period;
    private BigDecimal declaredAmount;
    private String status;
    private String rejectionReason;
}