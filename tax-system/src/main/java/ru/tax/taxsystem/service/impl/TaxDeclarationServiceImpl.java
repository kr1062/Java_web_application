package ru.tax.taxsystem.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.tax.taxsystem.dto.TaxDeclarationRequest;
import ru.tax.taxsystem.dto.TaxDeclarationResponse;
import ru.tax.taxsystem.exception.EntityNotFoundException;
import ru.tax.taxsystem.mapper.TaxDeclarationMapper;
import ru.tax.taxsystem.model.TaxAccrual;
import ru.tax.taxsystem.model.TaxDeclaration;
import ru.tax.taxsystem.model.TaxRate;
import ru.tax.taxsystem.model.Taxpayer;
import ru.tax.taxsystem.model.TaxType;
import ru.tax.taxsystem.repository.TaxAccrualRepository;
import ru.tax.taxsystem.repository.TaxDeclarationRepository;
import ru.tax.taxsystem.repository.TaxRateRepository;
import ru.tax.taxsystem.repository.TaxpayerRepository;
import ru.tax.taxsystem.repository.TaxTypeRepository;
import ru.tax.taxsystem.service.TaxDeclarationService;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
public class TaxDeclarationServiceImpl implements TaxDeclarationService {
    private final TaxDeclarationRepository declarationRepository;
    private final TaxpayerRepository taxpayerRepository;
    private final TaxTypeRepository taxTypeRepository;
    private final TaxAccrualRepository taxAccrualRepository;
    private final TaxRateRepository taxRateRepository;
    private final TaxDeclarationMapper mapper;

    @Transactional
    @Override
    public TaxDeclarationResponse save(TaxDeclarationRequest request) {
        Taxpayer taxpayer = taxpayerRepository.findById(request.getTaxpayerId())
                .orElseThrow(() -> new EntityNotFoundException("Taxpayer not found"));
        TaxType taxType = taxTypeRepository.findById(request.getTaxTypeId())
                .orElseThrow(() -> new EntityNotFoundException("TaxType not found"));

        if (request.getPeriod() == null || request.getPeriod().trim().isEmpty()) {
            throw new IllegalArgumentException("Период декларации обязателен для заполнения");
        }
        if (request.getDeclaredAmount() == null || request.getDeclaredAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Сумма декларации должна быть больше нуля");
        }

        TaxDeclaration declaration = new TaxDeclaration();
        declaration.setTaxpayer(taxpayer);
        declaration.setTaxType(taxType);
        declaration.setPeriod(request.getPeriod());
        declaration.setDeclaredAmount(request.getDeclaredAmount());
        declaration.setStatus("DRAFT");

        return mapper.toResponse(declarationRepository.save(declaration));
    }

    @Transactional(readOnly = true)
    @Override
    public List<TaxDeclarationResponse> findAll() {
        return mapper.toResponseList(declarationRepository.findAll());
    }

    @Transactional(readOnly = true)
    @Override
    public List<TaxDeclarationResponse> findByTaxpayerId(Long taxpayerId) {
        return mapper.toResponseList(declarationRepository.findByTaxpayerId(taxpayerId));
    }

    @Transactional(readOnly = true)
    @Override
    public List<TaxDeclarationResponse> findByStatus(String status) {
        return mapper.toResponseList(declarationRepository.findByStatus(status));
    }

    @Transactional
    @Override
    public TaxDeclarationResponse review(Long id, String status, String reason) {
        TaxDeclaration declaration = declarationRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Declaration not found"));

        if ("REJECTED".equals(status) && (reason == null || reason.isBlank())) {
            throw new IllegalArgumentException("Причина отказа обязательна при отклонении декларации");
        }

        declaration.setStatus(status);
        declaration.setRejectionReason("REJECTED".equals(status) ? reason : null);

        if ("APPROVED".equals(status)) {
            TaxRate rate = taxRateRepository.findFirstByTaxTypeIdOrderByValidFromDesc(declaration.getTaxType().getId())
                    .orElseThrow(() -> new EntityNotFoundException("Ставка для налога " + declaration.getTaxType().getName() + " не найдена"));

            BigDecimal ratePercent = rate.getRate();
            BigDecimal taxAmount = declaration.getDeclaredAmount()
                    .multiply(ratePercent)
                    .divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);

            TaxAccrual accrual = new TaxAccrual();
            accrual.setTaxpayer(declaration.getTaxpayer());
            accrual.setTaxType(declaration.getTaxType());
            accrual.setPeriod(declaration.getPeriod());
            accrual.setAmount(taxAmount);
            accrual.setAccrualDate(LocalDate.now());
            accrual.setDueDate(LocalDate.now().plusMonths(1));
            accrual.setStatus("ACCRUED");
            taxAccrualRepository.save(accrual);
        }

        return mapper.toResponse(declarationRepository.save(declaration));
    }

    @Transactional
    @Override
    public TaxDeclarationResponse submit(Long id) {
        TaxDeclaration declaration = declarationRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Declaration not found"));

        if (!"DRAFT".equals(declaration.getStatus())) {
            throw new IllegalArgumentException("Отправить на проверку можно только черновик");
        }

        declaration.setStatus("SUBMITTED");
        return mapper.toResponse(declarationRepository.save(declaration));
    }
}