package ru.tax.taxsystem.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ru.tax.taxsystem.dto.TaxDeclarationRequest;
import ru.tax.taxsystem.dto.TaxDeclarationResponse;
import ru.tax.taxsystem.service.TaxDeclarationService;
import java.util.List;

@RestController
@RequestMapping("/api/v1/declarations")
@RequiredArgsConstructor
public class TaxDeclarationController {
    private final TaxDeclarationService service;

    @PostMapping
    public ResponseEntity<?> create(@RequestBody TaxDeclarationRequest request) {
        return ResponseEntity.ok(service.save(request));
    }

    @GetMapping
    public ResponseEntity<List<TaxDeclarationResponse>> getAll() {
        return ResponseEntity.ok(service.findAll());
    }

    @GetMapping("/taxpayer/{taxpayerId}")
    public ResponseEntity<List<TaxDeclarationResponse>> getByTaxpayer(@PathVariable Long taxpayerId) {
        return ResponseEntity.ok(service.findByTaxpayerId(taxpayerId));
    }

    @GetMapping("/status/{status}")
    public ResponseEntity<List<TaxDeclarationResponse>> getByStatus(@PathVariable String status) {
        return ResponseEntity.ok(service.findByStatus(status));
    }

    @PutMapping("/{id}/review")
    public ResponseEntity<?> review(@PathVariable Long id, @RequestParam String status, @RequestParam(required = false) String reason) {
        return ResponseEntity.ok(service.review(id, status, reason));
    }

    @PutMapping("/{id}/submit")
    public ResponseEntity<?> submit(@PathVariable Long id) {
        return ResponseEntity.ok(service.submit(id));
    }
}