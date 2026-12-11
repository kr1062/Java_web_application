package ru.tax.taxsystem.mapper;

import ru.tax.taxsystem.dto.TaxRateResponse;
import ru.tax.taxsystem.model.TaxRate;
import java.util.List;

public interface TaxRateMapper {
    TaxRateResponse toResponse(TaxRate taxRate);
    List<TaxRateResponse> toResponseList(List<TaxRate> taxRates);
}