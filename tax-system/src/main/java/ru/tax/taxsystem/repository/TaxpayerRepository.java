package ru.tax.taxsystem.repository;

import ru.tax.taxsystem.model.Taxpayer;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface TaxpayerRepository extends JpaRepository<Taxpayer, Long> {
    Optional<Taxpayer> findByInn(String inn);
    boolean existsByInn(String inn);
    List<Taxpayer> findByTaxpayerType(String taxpayerType);

    List<Taxpayer> findByNameContainingIgnoreCaseOrInnContaining(String name, String inn);

    Optional<Taxpayer> findByUserEmail(String email);
}