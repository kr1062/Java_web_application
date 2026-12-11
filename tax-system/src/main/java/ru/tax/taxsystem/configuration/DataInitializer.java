package ru.tax.taxsystem.configuration;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import ru.tax.taxsystem.model.Role;
import ru.tax.taxsystem.model.User;
import ru.tax.taxsystem.repository.UserRepository;
import ru.tax.taxsystem.service.TaxAccrualService;

/**
 * Начальная настройка при запуске: гарантирует наличие демонстрационных учётных записей
 * (пароль «password») и обновляет статусы просроченных начислений.
 * Схема и справочники создаются миграциями Liquibase.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.init-demo-users", havingValue = "true", matchIfMissing = true)
public class DataInitializer implements CommandLineRunner {
    static final String DEMO_PASSWORD = "password";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final TaxAccrualService accrualService;

    @Override
    public void run(String... args) {
        ensureUser("admin@tax.ru", "Администратор Системы", Role.ADMIN);
        ensureUser("inspector@tax.ru", "Иванов Иван Иванович", Role.INSPECTOR);
        ensureUser("taxpayer@tax.ru", "Петров Петр Петрович", Role.TAXPAYER);
        accrualService.markOverdue();
    }

    private void ensureUser(String email, String fullName, Role role) {
        userRepository.findByEmail(email).ifPresentOrElse(
                user -> {
                    if (!passwordEncoder.matches(DEMO_PASSWORD, user.getPassword())) {
                        user.setPassword(passwordEncoder.encode(DEMO_PASSWORD));
                        userRepository.save(user);
                        log.info("Восстановлен пароль демо-пользователя {}", email);
                    }
                },
                () -> {
                    User user = new User();
                    user.setEmail(email);
                    user.setPassword(passwordEncoder.encode(DEMO_PASSWORD));
                    user.setFullName(fullName);
                    user.setRole(role);
                    userRepository.save(user);
                    log.info("Создан демо-пользователь {} ({})", email, role);
                }
        );
    }
}
