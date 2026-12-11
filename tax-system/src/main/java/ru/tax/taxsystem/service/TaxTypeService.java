package ru.tax.taxsystem.service;

import ru.tax.taxsystem.dto.TaxTypeResponse;
import java.util.List;

public interface TaxTypeService {
    List<TaxTypeResponse> findAllActive();
}