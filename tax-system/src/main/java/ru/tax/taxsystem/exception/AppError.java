package ru.tax.taxsystem.exception;

import lombok.*;
import java.time.LocalDateTime;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class AppError {
    private int status;
    private String message;
    private LocalDateTime timestamp;
}