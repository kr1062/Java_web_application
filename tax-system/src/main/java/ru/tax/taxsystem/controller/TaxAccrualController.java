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
import ru.tax.taxsystem.dto.TaxAccrualRequest;
import ru.tax.taxsystem.dto.TaxAccrualResponse;
import ru.tax.taxsystem.security.TaxpayerAccessGuard;
import ru.tax.taxsystem.service.TaxAccrualService;

import java.util.List;

@RestController
@RequestMapping("/api/v1/accruals")
@RequiredArgsConstructor
@Tag(name = "Начисления", description = "Начисления налогов налогоплательщикам")
public class TaxAccrualController {
    private final TaxAccrualService service;
    private final TaxpayerAccessGuard accessGuard;

    @PostMapping
    @Operation(summary = "Создать начисление (ADMIN, INSPECTOR)")
    public ResponseEntity<TaxAccrualResponse> create(@Valid @RequestBody TaxAccrualRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.save(request));
    }

    @GetMapping("/taxpayer/{taxpayerId}")
    @Operation(summary = "Начисления налогоплательщика")
    public ResponseEntity<List<TaxAccrualResponse>> getByTaxpayer(@PathVariable Long taxpayerId, Authentication authentication) {
        accessGuard.checkTaxpayer(taxpayerId, authentication);
        return ResponseEntity.ok(service.findByTaxpayerId(taxpayerId));
    }

    @GetMapping("/status/{status}")
    @PreAuthorize("hasAnyRole('ADMIN','INSPECTOR')")
    @Operation(summary = "Начисления с заданным статусом (ADMIN, INSPECTOR)")
    public ResponseEntity<List<TaxAccrualResponse>> getByStatus(@PathVariable String status) {
        return ResponseEntity.ok(service.findByStatus(status));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Удалить начисление (ADMIN, INSPECTOR)")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.deleteById(id);
        return ResponseEntity.noContent().build();
    }
}
