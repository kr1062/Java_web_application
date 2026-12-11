package ru.tax.taxsystem.repository;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.tax.taxsystem.model.TaxAccrual;
import org.springframework.data.jpa.repository.JpaRepository;
import java.math.BigDecimal;
import java.util.List;

public interface TaxAccrualRepository extends JpaRepository<TaxAccrual, Long> {
    List<TaxAccrual> findByTaxpayerId(Long taxpayerId);
    List<TaxAccrual> findByStatus(String status);
    List<TaxAccrual> findByPeriod(String period);
    long countByStatus(String status);

    @Query("SELECT SUM(a.amount) FROM TaxAccrual a")
    BigDecimal sumTotalAmount();

    @Query("SELECT SUM(a.amount - a.paidAmount) FROM TaxAccrual a WHERE a.status != 'PAID'")
    BigDecimal sumTotalDebt();
}