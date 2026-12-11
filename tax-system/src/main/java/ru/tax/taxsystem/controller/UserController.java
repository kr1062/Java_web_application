package ru.tax.taxsystem.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import ru.tax.taxsystem.dto.user.UserRequest;
import ru.tax.taxsystem.dto.user.UserResponse;
import ru.tax.taxsystem.dto.user.UserResponseList;
import ru.tax.taxsystem.service.UserService;

@RestController
@RequestMapping("/api/v1/admin/users")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Пользователи", description = "Управление учётными записями (только ADMIN)")
public class UserController {
    private final UserService userService;

    @GetMapping
    @Operation(summary = "Список пользователей")
    public ResponseEntity<UserResponseList> getAll() {
        return ResponseEntity.ok(userService.findAll());
    }

    @GetMapping("/{id}")
    @Operation(summary = "Профиль пользователя")
    public ResponseEntity<UserResponse> getById(@PathVariable Long id) {
        return ResponseEntity.ok(userService.findById(id));
    }

    @PostMapping
    @Operation(summary = "Создать пользователя", description = "Для роли TAXPAYER автоматически создаётся карточка налогоплательщика")
    public ResponseEntity<UserResponse> create(@Valid @RequestBody UserRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(userService.save(request));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Удалить пользователя", description = "Удалить собственную учётную запись нельзя")
    public ResponseEntity<Void> delete(@PathVariable Long id, Authentication authentication) {
        userService.deleteById(id, authentication.getName());
        return ResponseEntity.noContent().build();
    }
}
