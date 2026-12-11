package ru.tax.taxsystem.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.*;
import ru.tax.taxsystem.dto.AuthResponse;
import ru.tax.taxsystem.dto.LoginRequest;
import ru.tax.taxsystem.exception.AppError;
import ru.tax.taxsystem.model.Taxpayer;
import ru.tax.taxsystem.model.User;
import ru.tax.taxsystem.repository.TaxpayerRepository;
import ru.tax.taxsystem.security.JwtService;
import ru.tax.taxsystem.service.UserService;

import java.time.LocalDateTime;

@Slf4j
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
@Tag(name = "Авторизация", description = "Вход в систему и данные текущего пользователя")
public class AuthController {
    private final AuthenticationManager authenticationManager;
    private final UserService userService;
    private final JwtService jwtService;
    private final TaxpayerRepository taxpayerRepository;

    @PostMapping("/login")
    @SecurityRequirements
    @Operation(summary = "Вход по email и паролю", description = "Возвращает JWT-токен, действующий 24 часа")
    public ResponseEntity<?> login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
        String email = request.getEmail().trim().toLowerCase();
        try {
            authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(email, request.getPassword()));
        } catch (DisabledException e) {
            log.warn("Вход заблокированного пользователя {} с адреса {}", email, http.getRemoteAddr());
            return error(HttpStatus.FORBIDDEN, "Учётная запись заблокирована", http);
        } catch (AuthenticationException e) {
            log.warn("Неудачная попытка входа {} с адреса {}", email, http.getRemoteAddr());
            return error(HttpStatus.UNAUTHORIZED, "Неверный email или пароль", http);
        }
        User user = userService.findByEmail(email);
        log.info("Успешный вход пользователя {} (роль {})", email, user.getRole());
        return ResponseEntity.ok(toResponse(user, jwtService.generateToken(user)));
    }

    @GetMapping("/me")
    @Operation(summary = "Данные текущего пользователя", description = "Позволяет проверить, что токен ещё действителен")
    public ResponseEntity<AuthResponse> me(Authentication authentication) {
        User user = userService.findByEmail(authentication.getName());
        return ResponseEntity.ok(toResponse(user, null));
    }

    private AuthResponse toResponse(User user, String token) {
        Long taxpayerId = taxpayerRepository.findByUserEmail(user.getEmail()).map(Taxpayer::getId).orElse(null);
        return new AuthResponse(token, user.getEmail(), user.getRole().name(), user.getFullName(), taxpayerId);
    }

    private ResponseEntity<AppError> error(HttpStatus status, String message, HttpServletRequest http) {
        return ResponseEntity.status(status).body(AppError.builder()
                .status(status.value()).error(status.getReasonPhrase()).message(message)
                .path(http.getRequestURI()).timestamp(LocalDateTime.now()).build());
    }
}
