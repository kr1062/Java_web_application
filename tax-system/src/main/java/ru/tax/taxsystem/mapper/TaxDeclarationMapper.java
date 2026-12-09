package ru.tax.taxsystem.mapper;

import ru.tax.taxsystem.dto.TaxDeclarationResponse;
import ru.tax.taxsystem.model.TaxDeclaration;
import java.util.List;

public interface TaxDeclarationMapper {
    TaxDeclarationResponse toResponse(TaxDeclaration declaration);
    List<TaxDeclarationResponse> toResponseList(List<TaxDeclaration> declarations);
}