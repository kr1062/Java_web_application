package ru.tax.taxsystem.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.tax.taxsystem.dto.TaxAccrualRequest;
import ru.tax.taxsystem.dto.TaxAccrualResponse;
import ru.tax.taxsystem.exception.BusinessException;
import ru.tax.taxsystem.exception.EntityNotFoundException;
import ru.tax.taxsystem.mapper.TaxAccrualMapper;
import ru.tax.taxsystem.model.TaxAccrual;
import ru.tax.taxsystem.model.TaxType;
import ru.tax.taxsystem.model.Taxpayer;
import ru.tax.taxsystem.repository.TaxAccrualRepository;
import ru.tax.taxsystem.repository.TaxTypeRepository;
import ru.tax.taxsystem.repository.TaxpayerRepository;
import ru.tax.taxsystem.service.TaxAccrualService;

import java.time.LocalDate;
import java.util.List;

@Slf4j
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
        if (request.getDueDate().isBefore(request.getAccrualDate())) {
            throw new BusinessException("Срок уплаты не может быть раньше даты начисления");
        }
        Taxpayer taxpayer = taxpayerRepository.findById(request.getTaxpayerId())
                .orElseThrow(() -> new EntityNotFoundException("Налогоплательщик с ID " + request.getTaxpayerId() + " не найден"));
        TaxType taxType = taxTypeRepository.findById(request.getTaxTypeId())
                .orElseThrow(() -> new EntityNotFoundException("Вид налога с ID " + request.getTaxTypeId() + " не найден"));

        TaxAccrual accrual = new TaxAccrual();
        accrual.setTaxpayer(taxpayer);
        accrual.setTaxType(taxType);
        accrual.setAccrualDate(request.getAccrualDate());
        accrual.setDueDate(request.getDueDate());
        accrual.setAmount(request.getAmount());
        accrual.setPeriod(request.getPeriod().trim());
        accrual.setStatus(request.getDueDate().isBefore(LocalDate.now()) ? "OVERDUE" : "ACCRUED");

        TaxAccrual saved = accrualRepository.save(accrual);
        log.info("Создано начисление id={}: {} {} ₽ за {} (налогоплательщик {})",
                saved.getId(), taxType.getName(), saved.getAmount(), saved.getPeriod(), taxpayer.getId());
        return mapper.toResponse(saved);
    }

    @Transactional(readOnly = true)
    @Override
    public List<TaxAccrualResponse> findByTaxpayerId(Long taxpayerId) {
        return mapper.toResponseList(accrualRepository.findByTaxpayerIdOrderByDueDateDesc(taxpayerId));
    }

    @Transactional(readOnly = true)
    @Override
    public List<TaxAccrualResponse> findByStatus(String status) {
        return mapper.toResponseList(accrualRepository.findByStatus(status));
    }

    @Transactional
    @Override
    public void deleteById(Long id) {
        if (!accrualRepository.existsById(id)) {
            throw new EntityNotFoundException("Начисление с ID " + id + " не найдено");
        }
        accrualRepository.deleteById(id);
        log.info("Удалено начисление id={}", id);
    }

    /**
     * Переводит в статус «Просрочено» неоплаченные начисления с истёкшим сроком уплаты.
     */
    @Transactional
    @Override
    public int markOverdue() {
        int updated = accrualRepository.markOverdue(LocalDate.now());
        if (updated > 0) {
            log.info("Помечено просроченными начислений: {}", updated);
        }
        return updated;
    }
}
