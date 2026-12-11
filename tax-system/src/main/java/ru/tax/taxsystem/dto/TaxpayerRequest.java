package ru.tax.taxsystem.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import lombok.*;

import java.time.LocalDate;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
@Schema(description = "Данные налогоплательщика")
public class TaxpayerRequest {
    @NotBlank(message = "ИНН обязателен")
    @Pattern(regexp = "\\d{10}|\\d{12}", message = "ИНН должен содержать 10 цифр (юр. лицо) или 12 цифр (физ. лицо, ИП)")
    @Schema(example = "7701123456")
    private String inn;

    @Pattern(regexp = "\\d{9}", message = "КПП должен содержать 9 цифр")
    private String kpp;

    @Pattern(regexp = "\\d{13}|\\d{15}", message = "ОГРН должен содержать 13 цифр, ОГРНИП — 15 цифр")
    private String ogrn;

    @NotBlank(message = "Название обязательно")
    @Size(max = 300, message = "Название не длиннее 300 символов")
    @Schema(example = "ООО Ромашка")
    private String name;

    @NotBlank(message = "Тип налогоплательщика обязателен")
    @Pattern(regexp = "LEGAL_ENTITY|INDIVIDUAL|INDIVIDUAL_ENTREPRENEUR", message = "Недопустимый тип налогоплательщика")
    @Schema(example = "LEGAL_ENTITY", allowableValues = {"LEGAL_ENTITY", "INDIVIDUAL", "INDIVIDUAL_ENTREPRENEUR"})
    private String taxpayerType;

    @Size(max = 500, message = "Адрес не длиннее 500 символов")
    private String address;

    @Pattern(regexp = "\\+?[0-9()\\- ]{5,20}", message = "Телефон: от 5 до 20 символов, цифры, пробелы, скобки и дефис")
    private String phone;

    @Email(message = "Некорректный email")
    @Size(max = 100)
    private String email;

    @NotNull(message = "Дата регистрации обязательна")
    @PastOrPresent(message = "Дата регистрации не может быть в будущем")
    private LocalDate registrationDate;

    @Size(max = 10, message = "Код инспекции не длиннее 10 символов")
    private String taxInspectorateCode;
}
