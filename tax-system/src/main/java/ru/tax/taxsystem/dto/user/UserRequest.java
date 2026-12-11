package ru.tax.taxsystem.dto.user;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import lombok.*;

import ru.tax.taxsystem.model.Role;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
@Schema(description = "Новый пользователь")
public class UserRequest {
    @NotBlank(message = "Email обязателен")
    @Email(message = "Некорректный email")
    @Size(max = 100)
    private String email;

    @NotBlank(message = "Пароль обязателен")
    @Size(min = 6, max = 100, message = "Пароль должен быть не короче 6 символов")
    private String password;

    @NotBlank(message = "ФИО обязательно")
    @Size(max = 200, message = "ФИО не длиннее 200 символов")
    private String fullName;

    @NotNull(message = "Роль обязательна")
    private Role role;
}
