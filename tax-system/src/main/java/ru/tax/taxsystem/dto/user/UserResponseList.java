package ru.tax.taxsystem.dto.user;

import lombok.*;
import java.util.List;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class UserResponseList {
    private List<UserResponse> responses;
    private int totalCount;
}