package ru.tax.taxsystem.mapper;

import ru.tax.taxsystem.dto.TaxAccrualResponse;
import ru.tax.taxsystem.dto.TaxAccrualResponseForList;
import ru.tax.taxsystem.model.TaxAccrual;
import java.util.List;

public interface TaxAccrualMapper {
    TaxAccrualResponse toResponse(TaxAccrual accrual);
    TaxAccrualResponseForList toResponseForList(TaxAccrual accrual);
    List<TaxAccrualResponse> toResponseList(List<TaxAccrual> accruals);
}