package ru.tax.taxsystem.dto;

import lombok.*;
import java.time.LocalDate;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class TaxpayerResponseForList {
    private Long id;
    private String inn;
    private String name;
    private String taxpayerType;
    private LocalDate registrationDate;
}