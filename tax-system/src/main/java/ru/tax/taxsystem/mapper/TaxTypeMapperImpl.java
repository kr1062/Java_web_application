package ru.tax.taxsystem.mapper;

import org.springframework.stereotype.Component;
import ru.tax.taxsystem.dto.TaxTypeResponse;
import ru.tax.taxsystem.model.TaxType;
import java.util.List;

@Component
public class TaxTypeMapperImpl implements TaxTypeMapper {
    @Override
    public TaxTypeResponse toResponse(TaxType t) {
        return new TaxTypeResponse(
                t.getId(), t.getName(), t.getCategory(), t.getDescription(), t.getIsActive()
        );
    }
    @Override
    public List<TaxTypeResponse> toResponseList(List<TaxType> taxTypes) {
        return taxTypes.stream().map(this::toResponse).toList();
    }
}