package ru.tax.taxsystem.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ru.tax.taxsystem.repository.TaxAccrualRepository;
import ru.tax.taxsystem.repository.TaxpayerRepository;
import ru.tax.taxsystem.repository.TaxDeclarationRepository;
import java.util.*;

@RestController
@RequestMapping("/api/v1/statistics")
@RequiredArgsConstructor
public class StatisticsController {
    private final TaxAccrualRepository accrualRepository;
    private final TaxpayerRepository taxpayerRepository;
    private final TaxDeclarationRepository declarationRepository;

    @GetMapping("/summary")
    public ResponseEntity<Map<String, Object>> getSummary() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("totalTaxpayers", taxpayerRepository.count());
        stats.put("totalAccruals", accrualRepository.count());
        stats.put("totalDeclarations", declarationRepository.count());
        return ResponseEntity.ok(stats);
    }

    @GetMapping("/by-status")
    public ResponseEntity<Map<String, Integer>> getByStatus() {
        Map<String, Integer> result = new HashMap<>();
        result.put("PAID", accrualRepository.findByStatus("PAID").size());
        result.put("OVERDUE", accrualRepository.findByStatus("OVERDUE").size());
        result.put("ACCRUED", accrualRepository.findByStatus("ACCRUED").size());
        result.put("PARTIALLY_PAID", accrualRepository.findByStatus("PARTIALLY_PAID").size());
        return ResponseEntity.ok(result);
    }

    @GetMapping("/by-type")
    public ResponseEntity<Map<String, Integer>> getByType() {
        Map<String, Integer> result = new HashMap<>();
        result.put("LEGAL_ENTITY", taxpayerRepository.findByTaxpayerType("LEGAL_ENTITY").size());
        result.put("INDIVIDUAL", taxpayerRepository.findByTaxpayerType("INDIVIDUAL").size());
        result.put("INDIVIDUAL_ENTREPRENEUR", taxpayerRepository.findByTaxpayerType("INDIVIDUAL_ENTREPRENEUR").size());
        return ResponseEntity.ok(result);
    }
}