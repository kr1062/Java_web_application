package ru.tax.taxsystem.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.tax.taxsystem.model.TaxDeclaration;

import java.util.List;

public interface TaxDeclarationRepository extends JpaRepository<TaxDeclaration, Long> {
    List<TaxDeclaration> findByTaxpayerId(Long taxpayerId);
    List<TaxDeclaration> findByTaxpayerIdOrderByIdDesc(Long taxpayerId);
    List<TaxDeclaration> findAllByOrderByIdDesc();
    List<TaxDeclaration> findByStatus(String status);
    long countByStatus(String status);
}
