package ru.tax.taxsystem.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.tax.taxsystem.dto.TaxAccrualRequest;
import ru.tax.taxsystem.dto.TaxAccrualResponse;
import ru.tax.taxsystem.exception.EntityNotFoundException;
import ru.tax.taxsystem.mapper.TaxAccrualMapper;
import ru.tax.taxsystem.model.TaxAccrual;
import ru.tax.taxsystem.model.Taxpayer;
import ru.tax.taxsystem.model.TaxType;
import ru.tax.taxsystem.repository.TaxAccrualRepository;
import ru.tax.taxsystem.repository.TaxpayerRepository;
import ru.tax.taxsystem.repository.TaxTypeRepository;
import ru.tax.taxsystem.service.TaxAccrualService;
import java.util.List;

@Service
@RequiredArgsConstructor
public class TaxAccrualServiceImpl implements TaxAccrualService {
    private final TaxAccrualRepository accrualRepository;
    private final TaxpayerRepository taxpayerRepository;
    private final TaxTypeRepository taxTypeRepository;
    private final TaxAccrualMapper mapper;

    @Transactional
    @Override
    public TaxAccrualResponse save(TaxAccrualRequest request) {
        Taxpayer taxpayer = taxpayerRepository.findById(request.getTaxpayerId())
                .orElseThrow(() -> new EntityNotFoundException("Taxpayer not found"));
        TaxType taxType = taxTypeRepository.findById(request.getTaxTypeId())
                .orElseThrow(() -> new EntityNotFoundException("TaxType not found"));

        TaxAccrual accrual = new TaxAccrual();
        accrual.setTaxpayer(taxpayer);
        accrual.setTaxType(taxType);
        accrual.setAccrualDate(request.getAccrualDate());
        accrual.setDueDate(request.getDueDate());
        accrual.setAmount(request.getAmount());
        accrual.setPeriod(request.getPeriod());
        accrual.setStatus("ACCRUED");

        return mapper.toResponse(accrualRepository.save(accrual));
    }

    @Transactional(readOnly = true)
    @Override
    public List<TaxAccrualResponse> findByTaxpayerId(Long taxpayerId) {
        return mapper.toResponseList(accrualRepository.findByTaxpayerId(taxpayerId));
    }

    @Transactional(readOnly = true)
    @Override
    public List<TaxAccrualResponse> findByStatus(String status) {
        return mapper.toResponseList(accrualRepository.findByStatus(status));
    }

    @Override
    public void deleteById(Long id) {
        accrualRepository.deleteById(id);
    }
}