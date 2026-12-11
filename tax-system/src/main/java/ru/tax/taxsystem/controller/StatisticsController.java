package ru.tax.taxsystem.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import ru.tax.taxsystem.repository.TaxAccrualRepository;
import ru.tax.taxsystem.repository.TaxDeclarationRepository;
import ru.tax.taxsystem.repository.TaxpayerRepository;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

@RestController
@RequestMapping("/api/v1/statistics")
@RequiredArgsConstructor
@Tag(name = "Статистика", description = "Сводные показатели для дашборда (ADMIN, INSPECTOR)")
public class StatisticsController {
    private final TaxAccrualRepository accrualRepository;
    private final TaxpayerRepository taxpayerRepository;
    private final TaxDeclarationRepository declarationRepository;

    @GetMapping("/summary")
    @Transactional(readOnly = true)
    @Operation(summary = "Общие показатели: количество записей, суммы начислений, оплат и задолженности")
    public ResponseEntity<Map<String, Object>> getSummary() {
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("totalTaxpayers", taxpayerRepository.count());
        stats.put("totalAccruals", accrualRepository.count());
        stats.put("totalDeclarations", declarationRepository.count());
        stats.put("pendingDeclarations", declarationRepository.countByStatus("SUBMITTED"));
        stats.put("totalAmount", Objects.requireNonNullElse(accrualRepository.sumTotalAmount(), BigDecimal.ZERO));
        stats.put("totalPaid", Objects.requireNonNullElse(accrualRepository.sumTotalPaid(), BigDecimal.ZERO));
        stats.put("totalDebt", Objects.requireNonNullElse(accrualRepository.sumTotalDebt(), BigDecimal.ZERO));
        return ResponseEntity.ok(stats);
    }

    @GetMapping("/by-status")
    @Operation(summary = "Количество начислений по статусам")
    public ResponseEntity<Map<String, Long>> getByStatus() {
        Map<String, Long> result = new LinkedHashMap<>();
        for (String status : new String[]{"PAID", "OVERDUE", "ACCRUED", "PARTIALLY_PAID"}) {
            result.put(status, accrualRepository.countByStatus(status));
        }
        return ResponseEntity.ok(result);
    }

    @GetMapping("/by-type")
    @Operation(summary = "Количество налогоплательщиков по типам")
    public ResponseEntity<Map<String, Long>> getByType() {
        Map<String, Long> result = new LinkedHashMap<>();
        for (String type : new String[]{"LEGAL_ENTITY", "INDIVIDUAL", "INDIVIDUAL_ENTREPRENEUR"}) {
            result.put(type, taxpayerRepository.countByTaxpayerType(type));
        }
        return ResponseEntity.ok(result);
    }
}
