package ru.tax.taxsystem.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.tax.taxsystem.dto.TaxTypeResponse;
import ru.tax.taxsystem.mapper.TaxTypeMapper;
import ru.tax.taxsystem.repository.TaxTypeRepository;
import ru.tax.taxsystem.service.TaxTypeService;

import java.util.List;

@Service
@RequiredArgsConstructor
public class TaxTypeServiceImpl implements TaxTypeService {
    private final TaxTypeRepository taxTypeRepository;
    private final TaxTypeMapper taxTypeMapper;

    @Transactional(readOnly = true)
    @Override
    public List<TaxTypeResponse> findAllActive() {
        return taxTypeMapper.toResponseList(taxTypeRepository.findByIsActiveTrue());
    }
}