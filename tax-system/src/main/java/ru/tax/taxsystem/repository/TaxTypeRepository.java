package ru.tax.taxsystem.repository;

import ru.tax.taxsystem.model.TaxType;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TaxTypeRepository extends JpaRepository<TaxType, Long> {
}