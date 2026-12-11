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
public class TaxRateController {
    private final TaxRateRepository taxRateRepository;
    private final TaxRateMapper taxRateMapper;

    @GetMapping
    public ResponseEntity<List<TaxRateResponse>> getAll() {
        return ResponseEntity.ok(taxRateMapper.toResponseList(taxRateRepository.findAll()));
    }
}