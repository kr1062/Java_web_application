package ru.tax.taxsystem.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ru.tax.taxsystem.dto.TaxAccrualRequest;
import ru.tax.taxsystem.dto.TaxAccrualResponse;
import ru.tax.taxsystem.service.TaxAccrualService;
import java.util.List;

@RestController
@RequestMapping("/api/v1/accruals")
@RequiredArgsConstructor
public class TaxAccrualController {
    private final TaxAccrualService service;

    @PostMapping
    public ResponseEntity<?> create(@RequestBody TaxAccrualRequest request) {
        return ResponseEntity.ok(service.save(request));
    }

    @GetMapping("/taxpayer/{taxpayerId}")
    public ResponseEntity<List<TaxAccrualResponse>> getByTaxpayer(@PathVariable Long taxpayerId) {
        return ResponseEntity.ok(service.findByTaxpayerId(taxpayerId));
    }

    @GetMapping("/status/{status}")
    public ResponseEntity<List<TaxAccrualResponse>> getByStatus(@PathVariable String status) {
        return ResponseEntity.ok(service.findByStatus(status));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> delete(@PathVariable Long id) {
        service.deleteById(id);
        return ResponseEntity.ok().build();
    }
}