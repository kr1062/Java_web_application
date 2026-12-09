package ru.tax.taxsystem.service;

import ru.tax.taxsystem.dto.PaymentRequest;
import ru.tax.taxsystem.dto.PaymentResponse;
import java.util.List;

public interface PaymentService {
    PaymentResponse save(PaymentRequest request);
    List<PaymentResponse> findByTaxpayerId(Long taxpayerId);
}