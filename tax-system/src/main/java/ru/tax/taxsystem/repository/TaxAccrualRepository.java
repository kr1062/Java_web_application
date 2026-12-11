package ru.tax.taxsystem.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.tax.taxsystem.model.TaxAccrual;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public interface TaxAccrualRepository extends JpaRepository<TaxAccrual, Long> {
    List<TaxAccrual> findByTaxpayerId(Long taxpayerId);
    List<TaxAccrual> findByTaxpayerIdOrderByDueDateDesc(Long taxpayerId);
    List<TaxAccrual> findByStatus(String status);
    List<TaxAccrual> findByPeriod(String period);
    long countByStatus(String status);

    @Query("SELECT SUM(a.amount) FROM TaxAccrual a")
    BigDecimal sumTotalAmount();

    @Query("SELECT SUM(a.paidAmount) FROM TaxAccrual a")
    BigDecimal sumTotalPaid();

    @Query("SELECT SUM(a.amount - a.paidAmount) FROM TaxAccrual a WHERE a.status <> 'PAID'")
    BigDecimal sumTotalDebt();

    /** Параметризованный запрос: значение даты передаётся в СУБД отдельно от текста запроса. */
    @Modifying
    @Query("UPDATE TaxAccrual a SET a.status = 'OVERDUE' "
            + "WHERE a.dueDate < :today AND a.status IN ('ACCRUED', 'PARTIALLY_PAID')")
    int markOverdue(@Param("today") LocalDate today);
}
