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
@io.swagger.v3.oas.annotations.tags.Tag(name = "Справочники", description = "Виды налогов и налоговые ставки")
public class TaxTypeController {
    private final TaxTypeService taxTypeService;

    @GetMapping
    @io.swagger.v3.oas.annotations.Operation(summary = "Действующие виды налогов")
    public ResponseEntity<List<TaxTypeResponse>> getAll() {
        return ResponseEntity.ok(taxTypeService.findAllActive());
    }
}