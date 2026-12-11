package ru.tax.taxsystem.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ru.tax.taxsystem.dto.TaxRateResponse;
import ru.tax.taxsystem.mapper.TaxRateMapper;
import ru.tax.taxsystem.repository.TaxRateRepository;
import java.util.List;

@RestController
@RequestMapping("/api/v1/tax-rates")
@RequiredArgsConstructor
@io.swagger.v3.oas.annotations.tags.Tag(name = "Справочники", description = "Виды налогов и налоговые ставки")
public class TaxRateController {
    private final TaxRateRepository taxRateRepository;
    private final TaxRateMapper taxRateMapper;

    @GetMapping
    @io.swagger.v3.oas.annotations.Operation(summary = "Налоговые ставки")
    public ResponseEntity<List<TaxRateResponse>> getAll() {
        return ResponseEntity.ok(taxRateMapper.toResponseList(taxRateRepository.findAllWithTaxType()));
    }
}