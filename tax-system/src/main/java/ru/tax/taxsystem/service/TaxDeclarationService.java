package ru.tax.taxsystem.service;

import ru.tax.taxsystem.dto.TaxDeclarationRequest;
import ru.tax.taxsystem.dto.TaxDeclarationResponse;
import java.util.List;

public interface TaxDeclarationService {
    TaxDeclarationResponse save(TaxDeclarationRequest request);
    List<TaxDeclarationResponse> findAll();
    List<TaxDeclarationResponse> findByTaxpayerId(Long taxpayerId);
    List<TaxDeclarationResponse> findByStatus(String status);
    TaxDeclarationResponse review(Long id, String status, String reason);
    TaxDeclarationResponse submit(Long id);
}