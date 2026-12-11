package ru.tax.taxsystem.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import ru.tax.taxsystem.dto.user.UserRequest;
import ru.tax.taxsystem.dto.user.UserResponse;
import ru.tax.taxsystem.exception.BusinessException;
import ru.tax.taxsystem.exception.EmailAlreadyExistsException;
import ru.tax.taxsystem.exception.EntityNotFoundException;
import ru.tax.taxsystem.mapper.UserMapperImpl;
import ru.tax.taxsystem.model.Role;
import ru.tax.taxsystem.model.Taxpayer;
import ru.tax.taxsystem.model.User;
import ru.tax.taxsystem.repository.TaxpayerRepository;
import ru.tax.taxsystem.repository.UserRepository;
import ru.tax.taxsystem.service.impl.UserServiceImpl;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("UserServiceImpl: учётные записи")
class UserServiceImplTest {
    @Mock UserRepository userRepository;
    @Mock TaxpayerRepository taxpayerRepository;
    @Mock PasswordEncoder passwordEncoder;
    private UserServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new UserServiceImpl(userRepository, new UserMapperImpl(), passwordEncoder, taxpayerRepository);
        lenient().when(userRepository.save(any())).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(10L);
            return u;
        });
        lenient().when(passwordEncoder.encode(anyString())).thenReturn("$2a$10$hash");
    }

    private static UserRequest request(Role role) {
        return UserRequest.builder().email(" New.User@Tax.RU ").password("secret1").fullName(" Новый Пользователь ").role(role).build();
    }

    @Test
    @DisplayName("Инспектор создаётся без карточки, email приводится к нижнему регистру, пароль хешируется")
    void createInspector() {
        UserResponse response = service.save(request(Role.INSPECTOR));

        assertThat(response.getEmail()).isEqualTo("new.user@tax.ru");
        assertThat(response.getFullName()).isEqualTo("Новый Пользователь");
        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        assertThat(captor.getValue().getPassword()).isEqualTo("$2a$10$hash");
        verifyNoInteractions(taxpayerRepository);
    }

    @Test
    @DisplayName("Для налогоплательщика создаётся привязанная карточка с временным ИНН")
    void createTaxpayerWithCard() {
        when(taxpayerRepository.existsByInn(anyString())).thenReturn(true, false);

        service.save(request(Role.TAXPAYER));

        ArgumentCaptor<Taxpayer> captor = ArgumentCaptor.forClass(Taxpayer.class);
        verify(taxpayerRepository).save(captor.capture());
        Taxpayer card = captor.getValue();
        assertThat(card.getInn()).hasSize(12).startsWith("000");
        assertThat(card.getTaxpayerType()).isEqualTo("INDIVIDUAL");
        assertThat(card.getUser().getEmail()).isEqualTo("new.user@tax.ru");
        verify(taxpayerRepository, times(2)).existsByInn(anyString());
    }

    @Test
    @DisplayName("Повторный email запрещён")
    void duplicateEmail() {
        when(userRepository.existsByEmail("new.user@tax.ru")).thenReturn(true);

        assertThatThrownBy(() -> service.save(request(Role.ADMIN))).isInstanceOf(EmailAlreadyExistsException.class);
    }

    @Test
    @DisplayName("Администратор не может удалить сам себя")
    void cannotDeleteSelf() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(User.builder().id(1L).email("admin@tax.ru").build()));

        assertThatThrownBy(() -> service.deleteById(1L, "ADMIN@tax.ru")).isInstanceOf(BusinessException.class);
        verify(userRepository, never()).delete(any());
    }

    @Test
    @DisplayName("При удалении пользователя карточка налогоплательщика отвязывается")
    void deleteUnlinksTaxpayer() {
        User user = User.builder().id(3L).email("taxpayer@tax.ru").build();
        Taxpayer card = Taxpayer.builder().id(7L).user(user).build();
        when(userRepository.findById(3L)).thenReturn(Optional.of(user));
        when(taxpayerRepository.findByUserEmail("taxpayer@tax.ru")).thenReturn(Optional.of(card));

        service.deleteById(3L, "admin@tax.ru");

        assertThat(card.getUser()).isNull();
        verify(userRepository).delete(user);
    }

    @Test
    @DisplayName("Поиск пользователей: список, по ID, по email")
    void finders() {
        User admin = User.builder().id(1L).email("admin@tax.ru").role(Role.ADMIN).build();
        User inspector = User.builder().id(2L).email("inspector@tax.ru").role(Role.INSPECTOR).build();
        when(userRepository.findAll()).thenReturn(List.of(inspector, admin));
        when(userRepository.findById(2L)).thenReturn(Optional.of(inspector));
        when(userRepository.findByEmail("x@tax.ru")).thenReturn(Optional.empty());
        when(userRepository.existsByEmail("admin@tax.ru")).thenReturn(true);

        assertThat(service.findAll().getResponses()).extracting("id").containsExactly(1L, 2L);
        assertThat(service.findById(2L).getRole()).isEqualTo(Role.INSPECTOR);
        assertThat(service.existsByEmail("admin@tax.ru")).isTrue();
        assertThatThrownBy(() -> service.findByEmail("x@tax.ru")).isInstanceOf(EntityNotFoundException.class);
    }
}
