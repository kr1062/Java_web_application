package ru.tax.taxsystem.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.tax.taxsystem.dto.PaymentRequest;
import ru.tax.taxsystem.dto.PaymentResponse;
import ru.tax.taxsystem.exception.BusinessException;
import ru.tax.taxsystem.exception.EntityNotFoundException;
import ru.tax.taxsystem.mapper.PaymentMapper;
import ru.tax.taxsystem.model.Payment;
import ru.tax.taxsystem.model.TaxAccrual;
import ru.tax.taxsystem.model.Taxpayer;
import ru.tax.taxsystem.repository.PaymentRepository;
import ru.tax.taxsystem.repository.TaxAccrualRepository;
import ru.tax.taxsystem.repository.TaxpayerRepository;
import ru.tax.taxsystem.service.PaymentService;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentServiceImpl implements PaymentService {
    private final PaymentRepository paymentRepository;
    private final TaxpayerRepository taxpayerRepository;
    private final TaxAccrualRepository accrualRepository;
    private final PaymentMapper mapper;

    /**
     * Регистрирует платёж. Если указано начисление, сумма платежа зачитывается в него,
     * а статус начисления пересчитывается: полностью оплачено → PAID, частично → PARTIALLY_PAID.
     */
    @Transactional
    @Override
    public PaymentResponse save(PaymentRequest request) {
        Taxpayer taxpayer = taxpayerRepository.findById(request.getTaxpayerId())
                .orElseThrow(() -> new EntityNotFoundException("Налогоплательщик с ID " + request.getTaxpayerId() + " не найден"));

        Payment payment = new Payment();
        payment.setTaxpayer(taxpayer);
        payment.setAmount(request.getAmount());
        payment.setPaymentDate(request.getPaymentDate());
        payment.setDocumentNumber(request.getDocumentNumber());

        if (request.getTaxAccrualId() != null) {
            TaxAccrual accrual = accrualRepository.findById(request.getTaxAccrualId())
                    .orElseThrow(() -> new EntityNotFoundException("Начисление с ID " + request.getTaxAccrualId() + " не найдено"));
            if (!accrual.getTaxpayer().getId().equals(taxpayer.getId())) {
                throw new BusinessException("Начисление относится к другому налогоплательщику");
            }
            if ("PAID".equals(accrual.getStatus())) {
                throw new BusinessException("Начисление уже полностью оплачено");
            }
            BigDecimal remaining = accrual.getAmount().subtract(accrual.getPaidAmount());
            if (request.getAmount().compareTo(remaining) > 0) {
                throw new BusinessException("Сумма платежа превышает остаток задолженности по начислению (" + remaining + " ₽)");
            }
            payment.setTaxAccrual(accrual);

            BigDecimal newPaid = accrual.getPaidAmount().add(request.getAmount());
            accrual.setPaidAmount(newPaid);
            accrual.setStatus(newPaid.compareTo(accrual.getAmount()) >= 0 ? "PAID" : "PARTIALLY_PAID");
            accrual.setUpdatedAt(LocalDateTime.now());
            accrualRepository.save(accrual);
        }

        Payment saved = paymentRepository.save(payment);
        log.info("Зарегистрирован платёж id={} на сумму {} (налогоплательщик {}, начисление {})",
                saved.getId(), saved.getAmount(), taxpayer.getId(), request.getTaxAccrualId());
        return mapper.toResponse(saved);
    }

    @Transactional(readOnly = true)
    @Override
    public List<PaymentResponse> findByTaxpayerId(Long taxpayerId) {
        return mapper.toResponseList(paymentRepository.findByTaxpayerId(taxpayerId));
    }
}
