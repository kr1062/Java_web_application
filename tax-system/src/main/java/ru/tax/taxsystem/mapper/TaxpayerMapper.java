package ru.tax.taxsystem.mapper;

import ru.tax.taxsystem.dto.*;
import ru.tax.taxsystem.model.Taxpayer;
import java.util.List;

public interface TaxpayerMapper {
    TaxpayerResponse toResponse(Taxpayer taxpayer);
    TaxpayerFullResponse toFullResponse(Taxpayer taxpayer);
    TaxpayerResponseForList toResponseForList(Taxpayer taxpayer);
    List<TaxpayerResponseForList> toResponseForListList(List<Taxpayer> taxpayers);
    TaxpayerResponseList toResponseList(List<Taxpayer> taxpayers);
}