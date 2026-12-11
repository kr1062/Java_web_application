package ru.tax.taxsystem.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.tax.taxsystem.dto.TaxDeclarationRequest;
import ru.tax.taxsystem.dto.TaxDeclarationResponse;
import ru.tax.taxsystem.exception.BusinessException;
import ru.tax.taxsystem.exception.EntityNotFoundException;
import ru.tax.taxsystem.mapper.TaxDeclarationMapper;
import ru.tax.taxsystem.model.TaxAccrual;
import ru.tax.taxsystem.model.TaxDeclaration;
import ru.tax.taxsystem.model.TaxRate;
import ru.tax.taxsystem.model.TaxType;
import ru.tax.taxsystem.model.Taxpayer;
import ru.tax.taxsystem.repository.*;
import ru.tax.taxsystem.service.TaxDeclarationService;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

/**
 * Жизненный цикл декларации: DRAFT (черновик) → SUBMITTED (на проверке) → APPROVED / REJECTED.
 * При одобрении автоматически создаётся начисление: сумма декларации × действующая ставка налога.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TaxDeclarationServiceImpl implements TaxDeclarationService {
    private static final Set<String> REVIEW_STATUSES = Set.of("APPROVED", "REJECTED");

    private final TaxDeclarationRepository declarationRepository;
    private final TaxpayerRepository taxpayerRepository;
    private final TaxTypeRepository taxTypeRepository;
    private final TaxAccrualRepository taxAccrualRepository;
    private final TaxRateRepository taxRateRepository;
    private final TaxDeclarationMapper mapper;

    @Transactional
    @Override
    public TaxDeclarationResponse save(TaxDeclarationRequest request) {
        if (request.getPeriod() == null || request.getPeriod().trim().isEmpty()) {
            throw new BusinessException("Период декларации обязателен для заполнения");
        }
        if (request.getDeclaredAmount() == null || request.getDeclaredAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("Сумма декларации должна быть больше нуля");
        }
        Taxpayer taxpayer = taxpayerRepository.findById(request.getTaxpayerId())
                .orElseThrow(() -> new EntityNotFoundException("Налогоплательщик с ID " + request.getTaxpayerId() + " не найден"));
        TaxType taxType = taxTypeRepository.findById(request.getTaxTypeId())
                .orElseThrow(() -> new EntityNotFoundException("Вид налога с ID " + request.getTaxTypeId() + " не найден"));

        TaxDeclaration declaration = new TaxDeclaration();
        declaration.setTaxpayer(taxpayer);
        declaration.setTaxType(taxType);
        declaration.setPeriod(request.getPeriod().trim());
        declaration.setDeclaredAmount(request.getDeclaredAmount());
        declaration.setStatus("DRAFT");

        TaxDeclaration saved = declarationRepository.save(declaration);
        log.info("Создана декларация id={} ({} за {}) налогоплательщиком {}",
                saved.getId(), taxType.getName(), saved.getPeriod(), taxpayer.getId());
        return mapper.toResponse(saved);
    }

    @Transactional(readOnly = true)
    @Override
    public List<TaxDeclarationResponse> findAll() {
        return mapper.toResponseList(declarationRepository.findAllByOrderByIdDesc());
    }

    @Transactional(readOnly = true)
    @Override
    public List<TaxDeclarationResponse> findByTaxpayerId(Long taxpayerId) {
        return mapper.toResponseList(declarationRepository.findByTaxpayerIdOrderByIdDesc(taxpayerId));
    }

    @Transactional(readOnly = true)
    @Override
    public List<TaxDeclarationResponse> findByStatus(String status) {
        return mapper.toResponseList(declarationRepository.findByStatus(status));
    }

    @Transactional
    @Override
    public TaxDeclarationResponse review(Long id, String status, String reason) {
        if (!REVIEW_STATUSES.contains(status)) {
            throw new BusinessException("Результат проверки должен быть APPROVED или REJECTED");
        }
        TaxDeclaration declaration = getById(id);
        if (!"SUBMITTED".equals(declaration.getStatus())) {
            throw new BusinessException("Проверить можно только декларацию со статусом «На проверке»");
        }
        if ("REJECTED".equals(status) && (reason == null || reason.isBlank())) {
            throw new BusinessException("Причина отказа обязательна при отклонении декларации");
        }

        declaration.setStatus(status);
        declaration.setRejectionReason("REJECTED".equals(status) ? reason.trim() : null);
        declaration.setUpdatedAt(LocalDateTime.now());

        if ("APPROVED".equals(status)) {
            TaxRate rate = taxRateRepository.findFirstByTaxTypeIdOrderByValidFromDesc(declaration.getTaxType().getId())
                    .orElseThrow(() -> new BusinessException("Для налога «" + declaration.getTaxType().getName()
                            + "» не задана ставка — одобрение невозможно"));

            BigDecimal taxAmount = declaration.getDeclaredAmount()
                    .multiply(rate.getRate())
                    .divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
            if (taxAmount.compareTo(BigDecimal.ZERO) <= 0) {
                throw new BusinessException("Рассчитанная сумма налога равна нулю — проверьте сумму декларации");
            }

            TaxAccrual accrual = new TaxAccrual();
            accrual.setTaxpayer(declaration.getTaxpayer());
            accrual.setTaxType(declaration.getTaxType());
            accrual.setPeriod(declaration.getPeriod());
            accrual.setAmount(taxAmount);
            accrual.setAccrualDate(LocalDate.now());
            accrual.setDueDate(LocalDate.now().plusMonths(1));
            accrual.setStatus("ACCRUED");
            taxAccrualRepository.save(accrual);
            log.info("Декларация id={} одобрена, начислено {} ₽ по ставке {}%", id, taxAmount, rate.getRate());
        } else {
            log.info("Декларация id={} отклонена: {}", id, reason);
        }

        return mapper.toResponse(declarationRepository.save(declaration));
    }

    @Transactional
    @Override
    public TaxDeclarationResponse submit(Long id) {
        TaxDeclaration declaration = getById(id);
        if (!"DRAFT".equals(declaration.getStatus())) {
            throw new BusinessException("Отправить на проверку можно только черновик");
        }
        declaration.setStatus("SUBMITTED");
        declaration.setUpdatedAt(LocalDateTime.now());
        log.info("Декларация id={} отправлена на проверку", id);
        return mapper.toResponse(declarationRepository.save(declaration));
    }

    private TaxDeclaration getById(Long id) {
        return declarationRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Декларация с ID " + id + " не найдена"));
    }
}
