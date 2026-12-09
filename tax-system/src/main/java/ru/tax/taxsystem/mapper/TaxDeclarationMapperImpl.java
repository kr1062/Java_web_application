package ru.tax.taxsystem.mapper;

import org.springframework.stereotype.Component;
import ru.tax.taxsystem.dto.TaxDeclarationResponse;
import ru.tax.taxsystem.model.TaxDeclaration;
import java.util.List;

@Component
public class TaxDeclarationMapperImpl implements TaxDeclarationMapper {
    @Override
    public TaxDeclarationResponse toResponse(TaxDeclaration d) {
        return new TaxDeclarationResponse(
                d.getId(), d.getTaxpayer().getId(), d.getTaxType().getId(), d.getTaxType().getName(),
                d.getPeriod(), d.getDeclaredAmount(), d.getStatus(), d.getRejectionReason()
        );
    }
    @Override
    public List<TaxDeclarationResponse> toResponseList(List<TaxDeclaration> declarations) {
        return declarations.stream().map(this::toResponse).toList();
    }
}