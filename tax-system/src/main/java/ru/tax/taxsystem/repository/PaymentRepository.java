package ru.tax.taxsystem.repository;

import ru.tax.taxsystem.model.Payment;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface PaymentRepository extends JpaRepository<Payment, Long> {
    List<Payment> findByTaxpayerId(Long taxpayerId);
    List<Payment> findByTaxAccrualId(Long taxAccrualId);
}