package ru.tax.taxsystem.dto;

import lombok.*;
import java.time.LocalDate;
import java.util.List;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class TaxpayerFullResponse {
    private Long id;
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
    private List<TaxAccrualResponse> accruals;
}