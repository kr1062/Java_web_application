package ru.tax.taxsystem.mapper;

import org.springframework.stereotype.Component;
import ru.tax.taxsystem.dto.PaymentResponse;
import ru.tax.taxsystem.model.Payment;
import java.util.List;

@Component
public class PaymentMapperImpl implements PaymentMapper {
    @Override
    public PaymentResponse toResponse(Payment p) {
        return new PaymentResponse(
                p.getId(),
                p.getTaxpayer().getId(),
                p.getTaxAccrual() != null ? p.getTaxAccrual().getId() : null,
                p.getAmount(),
                p.getPaymentDate(),
                p.getDocumentNumber()
        );
    }
    @Override
    public List<PaymentResponse> toResponseList(List<Payment> payments) {
        return payments.stream().map(this::toResponse).toList();
    }
}