package ru.tax.taxsystem.configuration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import ru.tax.taxsystem.mapper.TaxTypeMapperImpl;
import ru.tax.taxsystem.model.Role;
import ru.tax.taxsystem.model.TaxType;
import ru.tax.taxsystem.model.User;
import ru.tax.taxsystem.repository.TaxTypeRepository;
import ru.tax.taxsystem.repository.UserRepository;
import ru.tax.taxsystem.service.TaxAccrualService;
import ru.tax.taxsystem.service.impl.TaxTypeServiceImpl;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@DisplayName("Запуск приложения: демо-пользователи, планировщик, справочник налогов")
class StartupAndSchedulingTest {
    private final UserRepository userRepository = mock(UserRepository.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);
    private final TaxAccrualService accrualService = mock(TaxAccrualService.class);

    @Test
    @DisplayName("Отсутствующие демо-пользователи создаются, просроченные начисления помечаются")
    void createsMissingDemoUsers() {
        when(userRepository.findByEmail(anyString())).thenReturn(Optional.empty());
        when(encoder.encode("password")).thenReturn("hash");

        new DataInitializer(userRepository, encoder, accrualService).run();

        verify(userRepository, times(3)).save(any(User.class));
        verify(accrualService).markOverdue();
    }

    @Test
    @DisplayName("Пароль существующего демо-пользователя восстанавливается, только если не совпадает")
    void restoresChangedPassword() {
        User admin = User.builder().email("admin@tax.ru").password("old").role(Role.ADMIN).build();
        User ok = User.builder().email("x").password("good").role(Role.INSPECTOR).build();
        when(userRepository.findByEmail("admin@tax.ru")).thenReturn(Optional.of(admin));
        when(userRepository.findByEmail("inspector@tax.ru")).thenReturn(Optional.of(ok));
        when(userRepository.findByEmail("taxpayer@tax.ru")).thenReturn(Optional.of(ok));
        when(encoder.matches("password", "old")).thenReturn(false);
        when(encoder.matches("password", "good")).thenReturn(true);
        when(encoder.encode("password")).thenReturn("new-hash");

        new DataInitializer(userRepository, encoder, accrualService).run();

        assertThat(admin.getPassword()).isEqualTo("new-hash");
        verify(userRepository, times(1)).save(any(User.class));
    }

    @Test
    @DisplayName("Планировщик вызывает пометку просроченных начислений")
    void scheduler() {
        new OverdueScheduler(accrualService).markOverdue();
        verify(accrualService).markOverdue();
    }

    @Test
    @DisplayName("Справочник возвращает только активные виды налогов")
    void activeTaxTypes() {
        TaxTypeRepository repository = mock(TaxTypeRepository.class);
        when(repository.findByIsActiveTrue()).thenReturn(List.of(TaxType.builder().id(1L).name("НДФЛ").category("FEDERAL").build()));

        assertThat(new TaxTypeServiceImpl(repository, new TaxTypeMapperImpl()).findAllActive())
                .extracting("name").containsExactly("НДФЛ");
    }
}
