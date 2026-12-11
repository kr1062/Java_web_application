package ru.tax.taxsystem.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
@Schema(description = "Результат входа: JWT-токен и данные пользователя")
public class AuthResponse {
    @Schema(description = "JWT-токен для заголовка Authorization: Bearer")
    private String token;
    private String email;
    private String role;
    private String fullName;
    @Schema(description = "ID карточки налогоплательщика (только для роли TAXPAYER)")
    private Long taxpayerId;
}
