package ru.tax.taxsystem.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import ru.tax.taxsystem.model.Role;
import ru.tax.taxsystem.model.User;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("JwtService: выпуск и проверка токенов")
class JwtServiceTest {
    private static final String SECRET = "testSecretKeyForUnitTestsOnlyMustBeAtLeast256BitsLong_0123456789";

    private JwtService jwtService;
    private final User user = User.builder().id(1L).email("inspector@tax.ru").role(Role.INSPECTOR).fullName("Инспектор").build();

    @BeforeEach
    void setUp() {
        jwtService = new JwtService();
        ReflectionTestUtils.setField(jwtService, "secret", SECRET);
        ReflectionTestUtils.setField(jwtService, "expiration", 60_000L);
    }

    @Test
    @DisplayName("Токен содержит email и роль пользователя")
    void tokenContainsClaims() {
        String token = jwtService.generateToken(user);

        assertThat(jwtService.validateToken(token)).isTrue();
        assertThat(jwtService.getEmailFromToken(token)).isEqualTo("inspector@tax.ru");
        assertThat(jwtService.getRoleFromToken(token)).isEqualTo("INSPECTOR");
    }

    @Test
    @DisplayName("Изменённый токен не проходит проверку подписи")
    void tamperedTokenRejected() {
        String token = jwtService.generateToken(user);
        String tampered = token.substring(0, token.length() - 2) + (token.endsWith("A") ? "BB" : "AA");

        assertThat(jwtService.validateToken(tampered)).isFalse();
    }

    @Test
    @DisplayName("Просроченный токен недействителен")
    void expiredTokenRejected() {
        ReflectionTestUtils.setField(jwtService, "expiration", -1_000L);
        String token = jwtService.generateToken(user);

        assertThat(jwtService.validateToken(token)).isFalse();
    }

    @Test
    @DisplayName("Мусор вместо токена не вызывает исключения")
    void garbageRejected() {
        assertThat(jwtService.validateToken("not-a-jwt")).isFalse();
        assertThat(jwtService.validateToken("")).isFalse();
    }
}
