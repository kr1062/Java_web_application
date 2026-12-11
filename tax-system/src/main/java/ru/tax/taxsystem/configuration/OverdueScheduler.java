package ru.tax.taxsystem.configuration;

import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import ru.tax.taxsystem.service.TaxAccrualService;

/**
 * Ежедневно в 00:05 помечает просроченными неоплаченные начисления с истёкшим сроком уплаты.
 */
@Component
@RequiredArgsConstructor
public class OverdueScheduler {
    private final TaxAccrualService accrualService;

    @Scheduled(cron = "${app.overdue-cron:0 5 0 * * *}")
    public void markOverdue() {
        accrualService.markOverdue();
    }
}
