package ru.tax.taxsystem.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import ru.tax.taxsystem.model.TaxRate;

import java.util.List;
import java.util.Optional;

public interface TaxRateRepository extends JpaRepository<TaxRate, Long> {
    List<TaxRate> findByTaxTypeId(Long taxTypeId);
    Optional<TaxRate> findFirstByTaxTypeIdOrderByValidFromDesc(Long taxTypeId);

    /** Ставки вместе с видом налога одним запросом (без «ленивой» догрузки). */
    @Query("SELECT r FROM TaxRate r JOIN FETCH r.taxType t ORDER BY t.name, r.validFrom DESC")
    List<TaxRate> findAllWithTaxType();
}
