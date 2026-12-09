package ru.tax.taxsystem.repository;

import ru.tax.taxsystem.model.TaxAccrual;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface TaxAccrualRepository extends JpaRepository<TaxAccrual, Long> {
    List<TaxAccrual> findByTaxpayerId(Long taxpayerId);
    List<TaxAccrual> findByStatus(String status);
    List<TaxAccrual> findByPeriod(String period);
}