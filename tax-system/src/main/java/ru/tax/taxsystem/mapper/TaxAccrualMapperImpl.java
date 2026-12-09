package ru.tax.taxsystem.mapper;

import org.springframework.stereotype.Component;
import ru.tax.taxsystem.dto.TaxAccrualResponse;
import ru.tax.taxsystem.dto.TaxAccrualResponseForList;
import ru.tax.taxsystem.model.TaxAccrual;
import java.util.List;

@Component
public class TaxAccrualMapperImpl implements TaxAccrualMapper {
    @Override
    public TaxAccrualResponse toResponse(TaxAccrual a) {
        return new TaxAccrualResponse(
                a.getId(),
                a.getTaxpayer().getId(),
                a.getTaxType().getId(),
                a.getTaxType().getName(),
                a.getAccrualDate(),
                a.getDueDate(),
                a.getAmount(),
                a.getPaidAmount(),
                a.getPenalty(),
                a.getStatus(),
                a.getPeriod()
        );
    }
    @Override
    public TaxAccrualResponseForList toResponseForList(TaxAccrual a) {
        return new TaxAccrualResponseForList(
                a.getId(),
                a.getTaxType().getName(),
                a.getAccrualDate(),
                a.getDueDate(),
                a.getAmount(),
                a.getPaidAmount(),
                a.getStatus(),
                a.getPeriod()
        );
    }
    @Override
    public List<TaxAccrualResponse> toResponseList(List<TaxAccrual> accruals) {
        return accruals.stream().map(this::toResponse).toList();
    }
}