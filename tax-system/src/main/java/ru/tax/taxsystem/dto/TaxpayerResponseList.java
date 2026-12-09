package ru.tax.taxsystem.dto;

import lombok.*;
import java.util.List;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class TaxpayerResponseList {
    private List<TaxpayerResponseForList> responses;
    private int totalCount;
}