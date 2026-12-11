package ru.tax.taxsystem.mapper;

import org.springframework.stereotype.Component;
import ru.tax.taxsystem.dto.TaxRateResponse;
import ru.tax.taxsystem.model.TaxRate;
import java.util.List;

@Component
public class TaxRateMapperImpl implements TaxRateMapper {
    @Override
    public TaxRateResponse toResponse(TaxRate r) {
        return new TaxRateResponse(r.getId(), r.getTaxType().getId(), r.getTaxType().getName(), r.getRate(), r.getValidFrom(), r.getValidTo(), r.getRegionCode());
    }
    @Override
    public List<TaxRateResponse> toResponseList(List<TaxRate> taxRates) {
        return taxRates.stream().map(this::toResponse).toList();
    }
}