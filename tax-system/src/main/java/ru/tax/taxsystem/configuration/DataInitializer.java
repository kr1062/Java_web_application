package ru.tax.taxsystem.configuration;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import ru.tax.taxsystem.model.Role;
import ru.tax.taxsystem.model.User;
import ru.tax.taxsystem.repository.UserRepository;

@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(String... args) {
        updateOrCreateUser("admin@tax.ru", "Администратор Системы", Role.ADMIN);
        updateOrCreateUser("inspector@tax.ru", "Иванов Иван Иванович", Role.INSPECTOR);
        updateOrCreateUser("taxpayer@tax.ru", "Петров Петр Петрович", Role.TAXPAYER);
    }

    private void updateOrCreateUser(String email, String fullName, Role role) {
        userRepository.findByEmail(email).ifPresentOrElse(
                user -> {
                    user.setPassword(passwordEncoder.encode("password"));
                    user.setFullName(fullName);
                    user.setRole(role);
                    userRepository.save(user);
                    System.out.println(">>> Updated password for: " + email);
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
}