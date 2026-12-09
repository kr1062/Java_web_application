package ru.tax.taxsystem.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.tax.taxsystem.dto.TaxDeclarationRequest;
import ru.tax.taxsystem.dto.TaxDeclarationResponse;
import ru.tax.taxsystem.exception.EntityNotFoundException;
import ru.tax.taxsystem.mapper.TaxDeclarationMapper;
import ru.tax.taxsystem.model.TaxDeclaration;
import ru.tax.taxsystem.model.Taxpayer;
import ru.tax.taxsystem.model.TaxType;
import ru.tax.taxsystem.repository.TaxDeclarationRepository;
import ru.tax.taxsystem.repository.TaxpayerRepository;
import ru.tax.taxsystem.repository.TaxTypeRepository;
import ru.tax.taxsystem.service.TaxDeclarationService;
import java.util.List;

@Service
@RequiredArgsConstructor
public class TaxDeclarationServiceImpl implements TaxDeclarationService {
    private final TaxDeclarationRepository declarationRepository;
    private final TaxpayerRepository taxpayerRepository;
    private final TaxTypeRepository taxTypeRepository;
    private final TaxDeclarationMapper mapper;

    @Transactional
    @Override
    public TaxDeclarationResponse save(TaxDeclarationRequest request) {
        Taxpayer taxpayer = taxpayerRepository.findById(request.getTaxpayerId())
                .orElseThrow(() -> new EntityNotFoundException("Taxpayer not found"));
        TaxType taxType = taxTypeRepository.findById(request.getTaxTypeId())
                .orElseThrow(() -> new EntityNotFoundException("TaxType not found"));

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
        declaration.setStatus(status);
        declaration.setRejectionReason(reason);
        return mapper.toResponse(declarationRepository.save(declaration));
    }
}