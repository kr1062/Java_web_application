package ru.tax.taxsystem.service;

import ru.tax.taxsystem.dto.TaxpayerFullResponse;
import ru.tax.taxsystem.dto.TaxpayerRequest;
import ru.tax.taxsystem.dto.TaxpayerResponse;
import ru.tax.taxsystem.dto.TaxpayerResponseList;

public interface TaxpayerService {
    TaxpayerResponse save(TaxpayerRequest request);
    TaxpayerFullResponse findById(Long id);
    TaxpayerResponseList findAll();
    TaxpayerResponse update(Long id, TaxpayerRequest request);
    void deleteById(Long id);

    /** Поиск по названию или ИНН с необязательным фильтром по типу. */
    TaxpayerResponseList search(String query, String type);

    TaxpayerResponseList findByType(String type);
    TaxpayerResponseList findMyTaxpayer(String email);
}
