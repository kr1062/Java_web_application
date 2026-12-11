package ru.tax.taxsystem.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import ru.tax.taxsystem.dto.PaymentRequest;
import ru.tax.taxsystem.dto.PaymentResponse;
import ru.tax.taxsystem.security.TaxpayerAccessGuard;
import ru.tax.taxsystem.service.PaymentService;

import java.util.List;

@RestController
@RequestMapping("/api/v1/payments")
@RequiredArgsConstructor
@Tag(name = "Платежи", description = "Регистрация платежей и зачёт их в счёт начислений")
public class PaymentController {
    private final PaymentService service;
    private final TaxpayerAccessGuard accessGuard;

    @PostMapping
    @Operation(summary = "Внести платёж", description = "Если указано начисление, его оплаченная сумма и статус пересчитываются")
    public ResponseEntity<PaymentResponse> create(@Valid @RequestBody PaymentRequest request, Authentication authentication) {
        accessGuard.checkTaxpayer(request.getTaxpayerId(), authentication);
        return ResponseEntity.status(HttpStatus.CREATED).body(service.save(request));
    }

    @GetMapping("/taxpayer/{taxpayerId}")
    @Operation(summary = "Платежи налогоплательщика")
    public ResponseEntity<List<PaymentResponse>> getByTaxpayer(@PathVariable Long taxpayerId, Authentication authentication) {
        accessGuard.checkTaxpayer(taxpayerId, authentication);
        return ResponseEntity.ok(service.findByTaxpayerId(taxpayerId));
    }
}
