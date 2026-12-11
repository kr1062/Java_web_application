package ru.tax.taxsystem.repository;

import ru.tax.taxsystem.model.TaxDeclaration;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface TaxDeclarationRepository extends JpaRepository<TaxDeclaration, Long> {
    List<TaxDeclaration> findByTaxpayerId(Long taxpayerId);
    List<TaxDeclaration> findByStatus(String status);
    long countByStatus(String status);
}