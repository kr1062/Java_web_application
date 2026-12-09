package ru.tax.taxsystem.dto.user;

import lombok.*;
import ru.tax.taxsystem.model.Role;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class UserUpdateRequest {
    private String email;
    private String fullName;
    private Role role;
    private Boolean isActive;
}