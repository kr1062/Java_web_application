package ru.tax.taxsystem.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import ru.tax.taxsystem.dto.TaxDeclarationRequest;
import ru.tax.taxsystem.dto.TaxDeclarationResponse;
import ru.tax.taxsystem.security.TaxpayerAccessGuard;
import ru.tax.taxsystem.service.TaxDeclarationService;

import java.util.List;

@RestController
@RequestMapping("/api/v1/declarations")
@RequiredArgsConstructor
@Tag(name = "Декларации", description = "Подача деклараций налогоплательщиком и их проверка инспектором")
public class TaxDeclarationController {
    private final TaxDeclarationService service;
    private final TaxpayerAccessGuard accessGuard;

    @PostMapping
    @Operation(summary = "Создать декларацию (черновик)")
    public ResponseEntity<TaxDeclarationResponse> create(@Valid @RequestBody TaxDeclarationRequest request,
                                                         Authentication authentication) {
        accessGuard.checkTaxpayer(request.getTaxpayerId(), authentication);
        return ResponseEntity.status(HttpStatus.CREATED).body(service.save(request));
    }

    @GetMapping
    @Operation(summary = "Все декларации (ADMIN, INSPECTOR)")
    public ResponseEntity<List<TaxDeclarationResponse>> getAll() {
        return ResponseEntity.ok(service.findAll());
    }

    @GetMapping("/taxpayer/{taxpayerId}")
    @Operation(summary = "Декларации налогоплательщика")
    public ResponseEntity<List<TaxDeclarationResponse>> getByTaxpayer(@PathVariable Long taxpayerId, Authentication authentication) {
        accessGuard.checkTaxpayer(taxpayerId, authentication);
        return ResponseEntity.ok(service.findByTaxpayerId(taxpayerId));
    }

    @GetMapping("/status/{status}")
    @PreAuthorize("hasAnyRole('ADMIN','INSPECTOR')")
    @Operation(summary = "Декларации с заданным статусом (ADMIN, INSPECTOR)")
    public ResponseEntity<List<TaxDeclarationResponse>> getByStatus(@PathVariable String status) {
        return ResponseEntity.ok(service.findByStatus(status));
    }

    @PutMapping("/{id}/review")
    @Operation(summary = "Проверить декларацию: одобрить или отклонить (ADMIN, INSPECTOR)",
            description = "При одобрении автоматически создаётся начисление по действующей ставке налога")
    public ResponseEntity<TaxDeclarationResponse> review(
            @PathVariable Long id,
            @Parameter(description = "APPROVED или REJECTED") @RequestParam String status,
            @Parameter(description = "Причина отказа (обязательна для REJECTED)") @RequestParam(required = false) String reason) {
        return ResponseEntity.ok(service.review(id, status, reason));
    }

    @PutMapping("/{id}/submit")
    @Operation(summary = "Отправить черновик на проверку")
    public ResponseEntity<TaxDeclarationResponse> submit(@PathVariable Long id, Authentication authentication) {
        accessGuard.checkDeclaration(id, authentication);
        return ResponseEntity.ok(service.submit(id));
    }
}
