package ru.tax.taxsystem.mapper;

import ru.tax.taxsystem.dto.TaxTypeResponse;
import ru.tax.taxsystem.model.TaxType;
import java.util.List;

public interface TaxTypeMapper {
    TaxTypeResponse toResponse(TaxType taxType);
    List<TaxTypeResponse> toResponseList(List<TaxType> taxTypes);
}