package ru.tax.taxsystem.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ru.tax.taxsystem.dto.PaymentRequest;
import ru.tax.taxsystem.dto.PaymentResponse;
import ru.tax.taxsystem.service.PaymentService;
import java.util.List;

@RestController
@RequestMapping("/api/v1/payments")
@RequiredArgsConstructor
public class PaymentController {
    private final PaymentService service;

    @PostMapping
    public ResponseEntity<?> create(@RequestBody PaymentRequest request) {
        return ResponseEntity.ok(service.save(request));
    }

    @GetMapping("/taxpayer/{taxpayerId}")
    public ResponseEntity<List<PaymentResponse>> getByTaxpayer(@PathVariable Long taxpayerId) {
        return ResponseEntity.ok(service.findByTaxpayerId(taxpayerId));
    }
}