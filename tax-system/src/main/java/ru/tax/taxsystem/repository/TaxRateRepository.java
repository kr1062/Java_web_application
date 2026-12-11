package ru.tax.taxsystem.repository;

import ru.tax.taxsystem.model.TaxRate;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface TaxRateRepository extends JpaRepository<TaxRate, Long> {
    List<TaxRate> findByTaxTypeId(Long taxTypeId);
    Optional<TaxRate> findFirstByTaxTypeIdOrderByValidFromDesc(Long taxTypeId);
}