package ru.tax.taxsystem.configuration;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import ru.tax.taxsystem.model.Role;
import ru.tax.taxsystem.model.TaxType;
import ru.tax.taxsystem.model.User;
import ru.tax.taxsystem.repository.TaxTypeRepository;
import ru.tax.taxsystem.repository.UserRepository;

@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {
    private final UserRepository userRepository;
    private final TaxTypeRepository taxTypeRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(String... args) {
        // Если data.sql уже отработал, пользователи найдутся, и мы просто обновим пароли
        updateOrCreateUser("admin@tax.ru", "Администратор Системы", Role.ADMIN);
        updateOrCreateUser("inspector@tax.ru", "Иванов Иван Иванович", Role.INSPECTOR);
        updateOrCreateUser("taxpayer@tax.ru", "Петров Петр Петрович", Role.TAXPAYER);

        // На случай, если tax_types пуст
        createTaxTypeIfMissing("НДФЛ", "FEDERAL", "Налог на доходы физических лиц");
        createTaxTypeIfMissing("НДС", "FEDERAL", "Налог на добавленную стоимость");
        createTaxTypeIfMissing("Налог на прибыль", "FEDERAL", "Налог на прибыль организаций");
        createTaxTypeIfMissing("Транспортный налог", "REGIONAL", "Налог на транспортные средства");
        createTaxTypeIfMissing("Земельный налог", "LOCAL", "Налог на земельные участки");
        createTaxTypeIfMissing("УСН", "FEDERAL", "Упрощенная система налогообложения");
    }

    private void updateOrCreateUser(String email, String fullName, Role role) {
        userRepository.findByEmail(email).ifPresentOrElse(
                user -> {
                    user.setPassword(passwordEncoder.encode("password"));
                    user.setFullName(fullName);
                    user.setRole(role);
                    userRepository.save(user);
                },
                () -> {
                    User user = new User();
                    user.setEmail(email);
                    user.setPassword(passwordEncoder.encode("password"));
                    user.setFullName(fullName);
                    user.setRole(role);
                    userRepository.save(user);
                    System.out.println(">>> Created user: " + email);
                }
        );
    }

    private void createTaxTypeIfMissing(String name, String category, String description) {
        boolean exists = taxTypeRepository.findAll().stream()
                .anyMatch(t -> t.getName().equalsIgnoreCase(name));
        if (exists) return;

        TaxType taxType = TaxType.builder()
                .name(name)
                .category(category)
                .description(description)
                .isActive(true)
                .build();
        taxTypeRepository.save(taxType);
        System.out.println(">>> Created tax type: " + name);
    }
}