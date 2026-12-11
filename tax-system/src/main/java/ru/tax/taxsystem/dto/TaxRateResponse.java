package ru.tax.taxsystem.dto;

import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDate;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class TaxRateResponse {
    private Long id;
    private Long taxTypeId;
    private String taxTypeName;
    private BigDecimal rate;
    private LocalDate validFrom;
    private LocalDate validTo;
    private String regionCode;
}