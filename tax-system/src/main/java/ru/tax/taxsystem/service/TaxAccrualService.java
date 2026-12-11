package ru.tax.taxsystem.service;

import ru.tax.taxsystem.dto.TaxAccrualRequest;
import ru.tax.taxsystem.dto.TaxAccrualResponse;
import java.util.List;

public interface TaxAccrualService {
    TaxAccrualResponse save(TaxAccrualRequest request);
    List<TaxAccrualResponse> findByTaxpayerId(Long taxpayerId);
    List<TaxAccrualResponse> findByStatus(String status);
    void deleteById(Long id);
    int markOverdue();
}
