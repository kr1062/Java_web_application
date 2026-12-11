package ru.tax.taxsystem;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import ru.tax.taxsystem.repository.TaxRateRepository;
import ru.tax.taxsystem.repository.TaxTypeRepository;
import ru.tax.taxsystem.repository.UserRepository;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Интеграционный тест: поднимает чистый PostgreSQL 16 в контейнере, применяет changelog Liquibase
 * и проверяет, что схема совпадает с JPA-сущностями (ddl-auto: validate) и загружены справочники.
 *
 * Требует Docker, поэтому по умолчанию пропускается. Запуск: mvn test -Dit=true
 */
@SpringBootTest
@Testcontainers(disabledWithoutDocker = true)
@EnabledIfSystemProperty(named = "it", matches = "true")
@DisplayName("Liquibase: миграции на чистой базе PostgreSQL")
class LiquibaseMigrationIntegrationTest {
    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired UserRepository userRepository;
    @Autowired TaxTypeRepository taxTypeRepository;
    @Autowired TaxRateRepository taxRateRepository;

    @Test
    @DisplayName("Схема создана, справочники и демо-пользователи загружены")
    void migrationsApplied() {
        assertThat(userRepository.count()).isGreaterThanOrEqualTo(3);
        assertThat(taxTypeRepository.count()).isGreaterThan(0);
        assertThat(taxRateRepository.findAllWithTaxType()).isNotEmpty();
    }
}
