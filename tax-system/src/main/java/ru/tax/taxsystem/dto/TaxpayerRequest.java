package ru.tax.taxsystem.dto;

import lombok.*;
import java.time.LocalDate;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class TaxpayerRequest {
    private String inn;
    private String kpp;
    private String ogrn;
    private String name;
    private String taxpayerType;
    private String address;
    private String phone;
    private String email;
    private LocalDate registrationDate;
    private String taxInspectorateCode;
}