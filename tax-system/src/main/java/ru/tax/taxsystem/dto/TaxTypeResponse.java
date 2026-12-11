package ru.tax.taxsystem.dto;

import lombok.*;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class TaxTypeResponse {
    private Long id;
    private String name;
    private String category;
    private String description;
    private Boolean isActive;
}