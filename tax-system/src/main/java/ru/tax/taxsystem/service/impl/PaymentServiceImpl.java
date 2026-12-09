package ru.tax.taxsystem.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.tax.taxsystem.dto.PaymentRequest;
import ru.tax.taxsystem.dto.PaymentResponse;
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
import java.util.List;

@Service
@RequiredArgsConstructor
public class PaymentServiceImpl implements PaymentService {
    private final PaymentRepository paymentRepository;
    private final TaxpayerRepository taxpayerRepository;
    private final TaxAccrualRepository accrualRepository;
    private final PaymentMapper mapper;

    @Transactional
    @Override
    public PaymentResponse save(PaymentRequest request) {
        Taxpayer taxpayer = taxpayerRepository.findById(request.getTaxpayerId())
                .orElseThrow(() -> new EntityNotFoundException("Taxpayer not found"));

        Payment payment = new Payment();
        payment.setTaxpayer(taxpayer);
        payment.setAmount(request.getAmount());
        payment.setPaymentDate(request.getPaymentDate());
        payment.setDocumentNumber(request.getDocumentNumber());

        if (request.getTaxAccrualId() != null) {
            TaxAccrual accrual = accrualRepository.findById(request.getTaxAccrualId())
                    .orElseThrow(() -> new EntityNotFoundException("Accrual not found"));
            payment.setTaxAccrual(accrual);

            BigDecimal newPaid = accrual.getPaidAmount().add(request.getAmount());
            accrual.setPaidAmount(newPaid);

            if (newPaid.compareTo(accrual.getAmount()) >= 0) {
                accrual.setStatus("PAID");
            } else if (newPaid.compareTo(BigDecimal.ZERO) > 0) {
                accrual.setStatus("PARTIALLY_PAID");
            }
            accrualRepository.save(accrual);
        }

        return mapper.toResponse(paymentRepository.save(payment));
    }

    @Transactional(readOnly = true)
    @Override
    public List<PaymentResponse> findByTaxpayerId(Long taxpayerId) {
        return mapper.toResponseList(paymentRepository.findByTaxpayerId(taxpayerId));
    }
}