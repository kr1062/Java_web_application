package ru.tax.taxsystem.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import lombok.*;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
@Schema(description = "Данные для входа")
public class LoginRequest {
    @NotBlank(message = "Введите email")
    @Schema(example = "admin@tax.ru")
    private String email;

    @NotBlank(message = "Введите пароль")
    @Schema(example = "password")
    private String password;
}
