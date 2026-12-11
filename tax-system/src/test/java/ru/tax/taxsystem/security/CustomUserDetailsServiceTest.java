package ru.tax.taxsystem.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import ru.tax.taxsystem.model.Role;
import ru.tax.taxsystem.model.User;
import ru.tax.taxsystem.repository.UserRepository;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("CustomUserDetailsService: загрузка пользователя для Spring Security")
class CustomUserDetailsServiceTest {
    private final UserRepository repository = mock(UserRepository.class);
    private final CustomUserDetailsService service = new CustomUserDetailsService(repository);

    @Test
    @DisplayName("Роль превращается в полномочие ROLE_*, заблокированный пользователь отключён")
    void loadsUser() {
        when(repository.findByEmail("inspector@tax.ru")).thenReturn(Optional.of(
                User.builder().email("inspector@tax.ru").password("hash").role(Role.INSPECTOR).isActive(false).build()));

        UserDetails details = service.loadUserByUsername("inspector@tax.ru");

        assertThat(details.getAuthorities()).extracting("authority").containsExactly("ROLE_INSPECTOR");
        assertThat(details.isEnabled()).isFalse();
    }

    @Test
    @DisplayName("Неизвестный email — UsernameNotFoundException")
    void unknownUser() {
        when(repository.findByEmail("x@tax.ru")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.loadUserByUsername("x@tax.ru")).isInstanceOf(UsernameNotFoundException.class);
    }
}
