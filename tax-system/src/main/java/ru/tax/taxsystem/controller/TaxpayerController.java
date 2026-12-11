package ru.tax.taxsystem.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import ru.tax.taxsystem.dto.*;
import ru.tax.taxsystem.security.TaxpayerAccessGuard;
import ru.tax.taxsystem.service.TaxpayerService;

@RestController
@RequestMapping("/api/v1/taxpayers")
@RequiredArgsConstructor
@Tag(name = "Налогоплательщики", description = "Реестр налогоплательщиков: просмотр, поиск, добавление, изменение, удаление")
public class TaxpayerController {
    private final TaxpayerService taxpayerService;
    private final TaxpayerAccessGuard accessGuard;

    @GetMapping
    @Operation(summary = "Список налогоплательщиков", description = "Пользователь с ролью TAXPAYER получает только свою карточку")
    public ResponseEntity<TaxpayerResponseList> getAll(Authentication authentication) {
        if (TaxpayerAccessGuard.isTaxpayer(authentication)) {
            return ResponseEntity.ok(taxpayerService.findMyTaxpayer(authentication.getName()));
        }
        return ResponseEntity.ok(taxpayerService.findAll());
    }

    @GetMapping("/{id}")
    @Operation(summary = "Карточка налогоплательщика со списком начислений")
    public ResponseEntity<TaxpayerFullResponse> getById(@PathVariable Long id, Authentication authentication) {
        accessGuard.checkTaxpayer(id, authentication);
        return ResponseEntity.ok(taxpayerService.findById(id));
    }

    @PostMapping
    @Operation(summary = "Добавить налогоплательщика (ADMIN, INSPECTOR)")
    public ResponseEntity<TaxpayerResponse> create(@Valid @RequestBody TaxpayerRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(taxpayerService.save(request));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Изменить данные налогоплательщика (ADMIN, INSPECTOR)")
    public ResponseEntity<TaxpayerResponse> update(@PathVariable Long id, @Valid @RequestBody TaxpayerRequest request) {
        return ResponseEntity.ok(taxpayerService.update(id, request));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Удалить налогоплательщика вместе с начислениями, декларациями и платежами (ADMIN)")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        taxpayerService.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/search")
    @Operation(summary = "Поиск по названию или ИНН с фильтром по типу")
    public ResponseEntity<TaxpayerResponseList> search(
            @Parameter(description = "Часть названия или ИНН") @RequestParam(required = false) String query,
            @Parameter(description = "LEGAL_ENTITY, INDIVIDUAL или INDIVIDUAL_ENTREPRENEUR") @RequestParam(required = false) String type,
            Authentication authentication) {
        if (TaxpayerAccessGuard.isTaxpayer(authentication)) {
            return ResponseEntity.ok(taxpayerService.findMyTaxpayer(authentication.getName()));
        }
        return ResponseEntity.ok(taxpayerService.search(query, type));
    }

    @GetMapping("/search/type")
    @Operation(summary = "Фильтр по типу налогоплательщика")
    public ResponseEntity<TaxpayerResponseList> filterByType(@RequestParam String type, Authentication authentication) {
        if (TaxpayerAccessGuard.isTaxpayer(authentication)) {
            return ResponseEntity.ok(taxpayerService.findMyTaxpayer(authentication.getName()));
        }
        return ResponseEntity.ok(taxpayerService.findByType(type));
    }
}
