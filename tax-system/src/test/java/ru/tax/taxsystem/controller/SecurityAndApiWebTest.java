package ru.tax.taxsystem.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import ru.tax.taxsystem.configuration.SecurityConfig;
import ru.tax.taxsystem.dto.TaxpayerFullResponse;
import ru.tax.taxsystem.dto.TaxpayerResponse;
import ru.tax.taxsystem.dto.TaxpayerResponseList;
import ru.tax.taxsystem.exception.EntityNotFoundException;
import ru.tax.taxsystem.model.Role;
import ru.tax.taxsystem.model.Taxpayer;
import ru.tax.taxsystem.model.User;
import ru.tax.taxsystem.repository.TaxDeclarationRepository;
import ru.tax.taxsystem.repository.TaxpayerRepository;
import ru.tax.taxsystem.security.JsonSecurityHandlers;
import ru.tax.taxsystem.security.JwtService;
import ru.tax.taxsystem.security.TaxpayerAccessGuard;
import ru.tax.taxsystem.service.TaxpayerService;
import ru.tax.taxsystem.service.UserService;

import java.util.List;
import java.util.Optional;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Срез веб-слоя: реальная конфигурация Spring Security, JWT-фильтр и обработчик ошибок,
 * сервисы заменены заглушками. Проверяется разграничение доступа по ролям и формат ошибок.
 */
@WebMvcTest(controllers = {TaxpayerController.class, AuthController.class})
@Import({SecurityConfig.class, JwtService.class, JsonSecurityHandlers.class, TaxpayerAccessGuard.class})
@DisplayName("REST API: аутентификация, роли и формат ошибок")
class SecurityAndApiWebTest {
    private static final String VALID_TAXPAYER_JSON = """
            {"inn":"7701123456","kpp":"770101001","ogrn":"1027700132195","name":"ООО Ромашка",
             "taxpayerType":"LEGAL_ENTITY","registrationDate":"2020-01-15"}
            """;

    @Autowired MockMvc mvc;
    @Autowired JwtService jwtService;
    @Autowired PasswordEncoder passwordEncoder;

    @MockBean TaxpayerService taxpayerService;
    @MockBean UserService userService;
    @MockBean TaxpayerRepository taxpayerRepository;
    @MockBean TaxDeclarationRepository declarationRepository;
    @MockBean UserDetailsService userDetailsService;

    private String token(String email, Role role) {
        return "Bearer " + jwtService.generateToken(User.builder().id(1L).email(email).role(role).fullName("Тест").build());
    }

    @BeforeEach
    void setUp() {
        when(taxpayerService.findAll()).thenReturn(new TaxpayerResponseList(List.of(), 0));
        when(taxpayerService.findMyTaxpayer(anyString())).thenReturn(new TaxpayerResponseList(List.of(), 0));
        when(taxpayerService.findById(anyLong())).thenReturn(TaxpayerFullResponse.builder().id(3L).inn("7701123456").build());
        when(taxpayerService.save(any())).thenReturn(TaxpayerResponse.builder().id(10L).inn("7701123456").build());
        when(taxpayerRepository.findByUserEmail("taxpayer@tax.ru")).thenReturn(Optional.of(Taxpayer.builder().id(3L).build()));
    }

    @Test
    @DisplayName("Без токена API возвращает 401 в формате JSON")
    void noTokenIs401() throws Exception {
        mvc.perform(get("/api/v1/taxpayers"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message").exists());
    }

    @Test
    @DisplayName("Поддельный токен не принимается")
    void forgedTokenIs401() throws Exception {
        mvc.perform(get("/api/v1/taxpayers").header("Authorization", "Bearer abc.def.ghi"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Инспектор получает полный список налогоплательщиков")
    void inspectorSeesAll() throws Exception {
        mvc.perform(get("/api/v1/taxpayers").header("Authorization", token("inspector@tax.ru", Role.INSPECTOR)))
                .andExpect(status().isOk());
        verify(taxpayerService).findAll();
    }

    @Test
    @DisplayName("Налогоплательщик в списке видит только себя")
    void taxpayerSeesOnlyOwn() throws Exception {
        mvc.perform(get("/api/v1/taxpayers").header("Authorization", token("taxpayer@tax.ru", Role.TAXPAYER)))
                .andExpect(status().isOk());
        verify(taxpayerService).findMyTaxpayer("taxpayer@tax.ru");
        verify(taxpayerService, never()).findAll();
    }

    @Test
    @DisplayName("Налогоплательщик открывает свою карточку")
    void taxpayerOpensOwnCard() throws Exception {
        mvc.perform(get("/api/v1/taxpayers/3").header("Authorization", token("taxpayer@tax.ru", Role.TAXPAYER)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(3));
    }

    @Test
    @DisplayName("Налогоплательщик не может открыть чужую карточку — 403")
    void taxpayerForeignCardIs403() throws Exception {
        mvc.perform(get("/api/v1/taxpayers/1").header("Authorization", token("taxpayer@tax.ru", Role.TAXPAYER)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Доступ разрешён только к собственным данным"));
        verify(taxpayerService, never()).findById(any());
    }

    @Test
    @DisplayName("Налогоплательщик не может добавлять налогоплательщиков — 403")
    void taxpayerCannotCreate() throws Exception {
        mvc.perform(post("/api/v1/taxpayers").header("Authorization", token("taxpayer@tax.ru", Role.TAXPAYER))
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_TAXPAYER_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
        verify(taxpayerService, never()).save(any());
    }

    @Test
    @DisplayName("Инспектор добавляет налогоплательщика — 201")
    void inspectorCreates() throws Exception {
        mvc.perform(post("/api/v1/taxpayers").header("Authorization", token("inspector@tax.ru", Role.INSPECTOR))
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_TAXPAYER_JSON))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(10));
    }

    @Test
    @DisplayName("Ошибки валидации возвращаются по полям — 400")
    void validationErrors() throws Exception {
        String bad = """
                {"inn":"123","name":"","taxpayerType":"LEGAL_ENTITY","registrationDate":"2020-01-15"}
                """;
        mvc.perform(post("/api/v1/taxpayers").header("Authorization", token("admin@tax.ru", Role.ADMIN))
                        .contentType(MediaType.APPLICATION_JSON).content(bad))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.inn").exists())
                .andExpect(jsonPath("$.details.name").exists());
        verify(taxpayerService, never()).save(any());
    }

    @Test
    @DisplayName("Удалять может только администратор")
    void deleteOnlyAdmin() throws Exception {
        mvc.perform(delete("/api/v1/taxpayers/3").header("Authorization", token("inspector@tax.ru", Role.INSPECTOR)))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/v1/taxpayers/3").header("Authorization", token("admin@tax.ru", Role.ADMIN)))
                .andExpect(status().isNoContent());
        verify(taxpayerService, times(1)).deleteById(3L);
    }

    @Test
    @DisplayName("Несуществующая запись — 404 с сообщением")
    void notFound() throws Exception {
        when(taxpayerService.findById(99L)).thenThrow(new EntityNotFoundException("Налогоплательщик с ID 99 не найден"));

        mvc.perform(get("/api/v1/taxpayers/99").header("Authorization", token("admin@tax.ru", Role.ADMIN)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message", containsString("99")));
    }

    @Test
    @DisplayName("Вход с верным паролем возвращает JWT")
    void loginOk() throws Exception {
        when(userDetailsService.loadUserByUsername("admin@tax.ru")).thenReturn(
                org.springframework.security.core.userdetails.User.withUsername("admin@tax.ru")
                        .password(passwordEncoder.encode("password")).roles("ADMIN").build());
        when(userService.findByEmail("admin@tax.ru")).thenReturn(
                User.builder().id(1L).email("admin@tax.ru").role(Role.ADMIN).fullName("Администратор").build());

        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\" Admin@Tax.ru \",\"password\":\"password\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.role").value("ADMIN"));
    }

    @Test
    @DisplayName("Неверный пароль — 401 с понятным сообщением")
    void loginWrongPassword() throws Exception {
        when(userDetailsService.loadUserByUsername(eq("admin@tax.ru"))).thenReturn(
                org.springframework.security.core.userdetails.User.withUsername("admin@tax.ru")
                        .password(passwordEncoder.encode("password")).roles("ADMIN").build());

        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"admin@tax.ru\",\"password\":\"wrong\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Неверный email или пароль"));
    }

    @Test
    @DisplayName("Пустые поля входа — 400")
    void loginEmptyFields() throws Exception {
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Заблокированный пользователь не может войти — 403")
    void loginDisabled() throws Exception {
        when(userDetailsService.loadUserByUsername("blocked@tax.ru")).thenReturn(
                org.springframework.security.core.userdetails.User.withUsername("blocked@tax.ru")
                        .password(passwordEncoder.encode("password")).roles("TAXPAYER").disabled(true).build());

        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"blocked@tax.ru\",\"password\":\"password\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Учётная запись заблокирована"));
    }

    @Test
    @DisplayName("/auth/me возвращает роль и привязанную карточку налогоплательщика")
    void me() throws Exception {
        when(userService.findByEmail("taxpayer@tax.ru")).thenReturn(
                User.builder().id(3L).email("taxpayer@tax.ru").role(Role.TAXPAYER).fullName("Петров Петр Петрович").build());

        mvc.perform(get("/api/v1/auth/me").header("Authorization", token("taxpayer@tax.ru", Role.TAXPAYER)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("TAXPAYER"))
                .andExpect(jsonPath("$.taxpayerId").value(3))
                .andExpect(jsonPath("$.token").doesNotExist());
    }

    @Test
    @DisplayName("Поиск: инспектор ищет по всем, налогоплательщик получает только себя")
    void search() throws Exception {
        when(taxpayerService.search("пао", "LEGAL_ENTITY")).thenReturn(new TaxpayerResponseList(List.of(), 0));
        when(taxpayerService.findByType("INDIVIDUAL")).thenReturn(new TaxpayerResponseList(List.of(), 0));
        String inspector = token("inspector@tax.ru", Role.INSPECTOR);
        String taxpayer = token("taxpayer@tax.ru", Role.TAXPAYER);

        mvc.perform(get("/api/v1/taxpayers/search").param("query", "пао").param("type", "LEGAL_ENTITY")
                .header("Authorization", inspector)).andExpect(status().isOk());
        mvc.perform(get("/api/v1/taxpayers/search/type").param("type", "INDIVIDUAL")
                .header("Authorization", inspector)).andExpect(status().isOk());
        mvc.perform(get("/api/v1/taxpayers/search").param("query", "пао").header("Authorization", taxpayer))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/taxpayers/search/type").param("type", "INDIVIDUAL").header("Authorization", taxpayer))
                .andExpect(status().isOk());
        verify(taxpayerService, times(2)).findMyTaxpayer("taxpayer@tax.ru");
        verify(taxpayerService).search("пао", "LEGAL_ENTITY");
    }

    @Test
    @DisplayName("Инспектор изменяет данные налогоплательщика")
    void update() throws Exception {
        when(taxpayerService.update(eq(3L), any())).thenReturn(TaxpayerResponse.builder().id(3L).inn("7701123456").build());

        mvc.perform(put("/api/v1/taxpayers/3").header("Authorization", token("inspector@tax.ru", Role.INSPECTOR))
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_TAXPAYER_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(3));
    }
}
