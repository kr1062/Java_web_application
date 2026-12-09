package ru.tax.taxsystem.mapper;

import ru.tax.taxsystem.dto.PaymentResponse;
import ru.tax.taxsystem.model.Payment;
import java.util.List;

public interface PaymentMapper {
    PaymentResponse toResponse(Payment payment);
    List<PaymentResponse> toResponseList(List<Payment> payments);
}