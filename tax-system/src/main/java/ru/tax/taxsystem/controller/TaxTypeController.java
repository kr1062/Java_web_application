package ru.tax.taxsystem.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ru.tax.taxsystem.dto.TaxTypeResponse;
import ru.tax.taxsystem.service.TaxTypeService;

import java.util.List;

@RestController
@RequestMapping("/api/v1/tax-types")
@RequiredArgsConstructor
public class TaxTypeController {
    private final TaxTypeService taxTypeService;

    @GetMapping
    public ResponseEntity<List<TaxTypeResponse>> getAll() {
        return ResponseEntity.ok(taxTypeService.findAllActive());
    }
}