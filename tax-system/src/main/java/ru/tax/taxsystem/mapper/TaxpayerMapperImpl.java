package ru.tax.taxsystem.mapper;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ru.tax.taxsystem.dto.*;
import ru.tax.taxsystem.model.Taxpayer;
import java.util.List;

@Component
@RequiredArgsConstructor
public class TaxpayerMapperImpl implements TaxpayerMapper {
    private final TaxAccrualMapper taxAccrualMapper;

    @Override
    public TaxpayerResponse toResponse(Taxpayer t) {
        return new TaxpayerResponse(
                t.getId(), t.getInn(), t.getName(), t.getTaxpayerType(), t.getRegistrationDate()
        );
    }
    @Override
    public TaxpayerFullResponse toFullResponse(Taxpayer t) {
        return new TaxpayerFullResponse(
                t.getId(), t.getInn(), t.getKpp(), t.getOgrn(), t.getName(), t.getTaxpayerType(),
                t.getAddress(), t.getPhone(), t.getEmail(), t.getRegistrationDate(),
                t.getTaxInspectorateCode(),
                taxAccrualMapper.toResponseList(t.getAccruals())
        );
    }
    @Override
    public TaxpayerResponseForList toResponseForList(Taxpayer t) {
        return new TaxpayerResponseForList(
                t.getId(), t.getInn(), t.getName(), t.getTaxpayerType(), t.getRegistrationDate()
        );
    }
    @Override
    public List<TaxpayerResponseForList> toResponseForListList(List<Taxpayer> taxpayers) {
        return taxpayers.stream().map(this::toResponseForList).toList();
    }
    @Override
    public TaxpayerResponseList toResponseList(List<Taxpayer> taxpayers) {
        return new TaxpayerResponseList(toResponseForListList(taxpayers), taxpayers.size());
    }
}