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
import org.springframework.test.web.servlet.MockMvc;
import ru.tax.taxsystem.configuration.SecurityConfig;
import ru.tax.taxsystem.dto.PaymentResponse;
import ru.tax.taxsystem.dto.TaxAccrualResponse;
import ru.tax.taxsystem.dto.TaxDeclarationResponse;
import ru.tax.taxsystem.dto.TaxTypeResponse;
import ru.tax.taxsystem.dto.user.UserResponse;
import ru.tax.taxsystem.dto.user.UserResponseList;
import ru.tax.taxsystem.exception.BusinessException;
import ru.tax.taxsystem.exception.EmailAlreadyExistsException;
import ru.tax.taxsystem.mapper.TaxRateMapperImpl;
import ru.tax.taxsystem.model.*;
import ru.tax.taxsystem.repository.TaxAccrualRepository;
import ru.tax.taxsystem.repository.TaxDeclarationRepository;
import ru.tax.taxsystem.repository.TaxRateRepository;
import ru.tax.taxsystem.repository.TaxpayerRepository;
import ru.tax.taxsystem.security.JsonSecurityHandlers;
import ru.tax.taxsystem.security.JwtService;
import ru.tax.taxsystem.security.TaxpayerAccessGuard;
import ru.tax.taxsystem.service.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Веб-слой начислений, деклараций, платежей, пользователей, статистики и справочников:
 * права ролей, владение данными, коды ответов и формат ошибок.
 */
@WebMvcTest(controllers = {TaxAccrualController.class, TaxDeclarationController.class, PaymentController.class,
        UserController.class, StatisticsController.class, TaxRateController.class, TaxTypeController.class})
@Import({SecurityConfig.class, JwtService.class, JsonSecurityHandlers.class, TaxpayerAccessGuard.class, TaxRateMapperImpl.class})
@DisplayName("REST API: начисления, декларации, платежи, пользователи, статистика")
class ApiControllersWebTest {
    private static final String ACCRUAL_JSON = """
            {"taxpayerId":1,"taxTypeId":2,"accrualDate":"2026-12-01","dueDate":"2026-12-28","amount":1000.50,"period":"2026-Q4"}""";

    @Autowired MockMvc mvc;
    @Autowired JwtService jwtService;

    @MockBean TaxAccrualService accrualService;
    @MockBean TaxDeclarationService declarationService;
    @MockBean PaymentService paymentService;
    @MockBean UserService userService;
    @MockBean TaxTypeService taxTypeService;
    @MockBean TaxAccrualRepository accrualRepository;
    @MockBean TaxpayerRepository taxpayerRepository;
    @MockBean TaxDeclarationRepository declarationRepository;
    @MockBean TaxRateRepository taxRateRepository;
    @MockBean UserDetailsService userDetailsService;

    private String admin, inspector, taxpayer;

    @BeforeEach
    void setUp() {
        admin = bearer("admin@tax.ru", Role.ADMIN);
        inspector = bearer("inspector@tax.ru", Role.INSPECTOR);
        taxpayer = bearer("taxpayer@tax.ru", Role.TAXPAYER);
        when(taxpayerRepository.findByUserEmail("taxpayer@tax.ru")).thenReturn(Optional.of(Taxpayer.builder().id(7L).build()));
    }

    private String bearer(String email, Role role) {
        return "Bearer " + jwtService.generateToken(User.builder().id(1L).email(email).role(role).fullName("Тест").build());
    }

    private static TaxAccrualResponse accrual() {
        return new TaxAccrualResponse(1L, 1L, 2L, "НДС", LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 28),
                new BigDecimal("1000.50"), BigDecimal.ZERO, BigDecimal.ZERO, "ACCRUED", "2026-Q4");
    }

    private static TaxDeclarationResponse declaration(String status) {
        return new TaxDeclarationResponse(4L, 7L, 1L, "НДФЛ", "2026", new BigDecimal("250000.00"), status, null);
    }

    /* ---------- Начисления ---------- */

    @Test
    @DisplayName("Инспектор создаёт начисление — 201")
    void inspectorCreatesAccrual() throws Exception {
        when(accrualService.save(any())).thenReturn(accrual());
        mvc.perform(post("/api/v1/accruals").header("Authorization", inspector)
                        .contentType(MediaType.APPLICATION_JSON).content(ACCRUAL_JSON))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.taxTypeName").value("НДС"));
    }

    @Test
    @DisplayName("Налогоплательщик не может создавать и удалять начисления — 403")
    void taxpayerCannotManageAccruals() throws Exception {
        mvc.perform(post("/api/v1/accruals").header("Authorization", taxpayer)
                        .contentType(MediaType.APPLICATION_JSON).content(ACCRUAL_JSON))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/v1/accruals/1").header("Authorization", taxpayer))
                .andExpect(status().isForbidden());
        verifyNoInteractions(accrualService);
    }

    @Test
    @DisplayName("Начисление с отрицательной суммой и без периода — 400 с деталями")
    void invalidAccrual() throws Exception {
        mvc.perform(post("/api/v1/accruals").header("Authorization", inspector).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"taxpayerId\":1,\"taxTypeId\":2,\"accrualDate\":\"2026-12-01\",\"dueDate\":\"2026-12-28\",\"amount\":-5}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.amount").exists())
                .andExpect(jsonPath("$.details.period").exists());
    }

    @Test
    @DisplayName("Налогоплательщик видит свои начисления, но не чужие")
    void accrualsOwnership() throws Exception {
        when(accrualService.findByTaxpayerId(7L)).thenReturn(List.of(accrual()));
        mvc.perform(get("/api/v1/accruals/taxpayer/7").header("Authorization", taxpayer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].amount").value(1000.50));
        mvc.perform(get("/api/v1/accruals/taxpayer/1").header("Authorization", taxpayer))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Выборка по статусу доступна инспектору и закрыта для налогоплательщика")
    void accrualsByStatus() throws Exception {
        when(accrualService.findByStatus("OVERDUE")).thenReturn(List.of());
        mvc.perform(get("/api/v1/accruals/status/OVERDUE").header("Authorization", inspector)).andExpect(status().isOk());
        mvc.perform(get("/api/v1/accruals/status/OVERDUE").header("Authorization", taxpayer))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Недостаточно прав для выполнения операции"));
    }

    @Test
    @DisplayName("Удаление начисления — 204; неверный ID в адресе — 400")
    void deleteAccrual() throws Exception {
        mvc.perform(delete("/api/v1/accruals/5").header("Authorization", admin)).andExpect(status().isNoContent());
        verify(accrualService).deleteById(5L);
        mvc.perform(get("/api/v1/accruals/taxpayer/abc").header("Authorization", admin)).andExpect(status().isBadRequest());
    }

    /* ---------- Декларации ---------- */

    @Test
    @DisplayName("Налогоплательщик подаёт декларацию только от своего имени")
    void taxpayerCreatesOwnDeclaration() throws Exception {
        when(declarationService.save(any())).thenReturn(declaration("DRAFT"));
        String own = "{\"taxpayerId\":7,\"taxTypeId\":1,\"period\":\"2026\",\"declaredAmount\":250000}";
        String foreign = own.replace("\"taxpayerId\":7", "\"taxpayerId\":1");

        mvc.perform(post("/api/v1/declarations").header("Authorization", taxpayer)
                        .contentType(MediaType.APPLICATION_JSON).content(own))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DRAFT"));
        mvc.perform(post("/api/v1/declarations").header("Authorization", taxpayer)
                        .contentType(MediaType.APPLICATION_JSON).content(foreign))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Список всех деклараций закрыт для налогоплательщика")
    void allDeclarations() throws Exception {
        when(declarationService.findAll()).thenReturn(List.of(declaration("SUBMITTED")));
        mvc.perform(get("/api/v1/declarations").header("Authorization", inspector))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get("/api/v1/declarations").header("Authorization", taxpayer)).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/declarations/status/SUBMITTED").header("Authorization", inspector)).andExpect(status().isOk());
        mvc.perform(get("/api/v1/declarations/taxpayer/7").header("Authorization", taxpayer)).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Проверка декларации инспектором; ошибка бизнес-правила — 400")
    void reviewDeclaration() throws Exception {
        when(declarationService.review(4L, "APPROVED", null)).thenReturn(declaration("APPROVED"));
        when(declarationService.review(4L, "REJECTED", null))
                .thenThrow(new BusinessException("Причина отказа обязательна при отклонении декларации"));

        mvc.perform(put("/api/v1/declarations/4/review").param("status", "APPROVED").header("Authorization", inspector))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("APPROVED"));
        mvc.perform(put("/api/v1/declarations/4/review").param("status", "REJECTED").header("Authorization", inspector))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Причина отказа обязательна при отклонении декларации"));
        mvc.perform(put("/api/v1/declarations/4/review").param("status", "APPROVED").header("Authorization", taxpayer))
                .andExpect(status().isForbidden());
        mvc.perform(put("/api/v1/declarations/4/review").header("Authorization", inspector))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Отправка на проверку своей и чужой декларации")
    void submitDeclaration() throws Exception {
        when(declarationRepository.findById(4L)).thenReturn(Optional.of(
                TaxDeclaration.builder().id(4L).taxpayer(Taxpayer.builder().id(7L).build()).build()));
        when(declarationRepository.findById(1L)).thenReturn(Optional.of(
                TaxDeclaration.builder().id(1L).taxpayer(Taxpayer.builder().id(1L).build()).build()));
        when(declarationService.submit(4L)).thenReturn(declaration("SUBMITTED"));

        mvc.perform(put("/api/v1/declarations/4/submit").header("Authorization", taxpayer)).andExpect(status().isOk());
        mvc.perform(put("/api/v1/declarations/1/submit").header("Authorization", taxpayer)).andExpect(status().isForbidden());
        mvc.perform(put("/api/v1/declarations/99/submit").header("Authorization", taxpayer)).andExpect(status().isNotFound());
    }

    /* ---------- Платежи ---------- */

    @Test
    @DisplayName("Налогоплательщик оплачивает своё начисление, чужие платежи ему недоступны")
    void payments() throws Exception {
        when(paymentService.save(any())).thenReturn(new PaymentResponse(1L, 7L, 25L, new BigDecimal("100.00"), LocalDate.now(), "Чек № 1"));
        String body = "{\"taxpayerId\":7,\"taxAccrualId\":25,\"amount\":100,\"paymentDate\":\"" + LocalDate.now() + "\",\"documentNumber\":\"Чек № 1\"}";

        mvc.perform(post("/api/v1/payments").header("Authorization", taxpayer).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.taxAccrualId").value(25));
        mvc.perform(get("/api/v1/payments/taxpayer/1").header("Authorization", taxpayer)).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/payments/taxpayer/1").header("Authorization", inspector)).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Платёж с датой в будущем и некорректный JSON — 400")
    void invalidPayment() throws Exception {
        String future = "{\"taxpayerId\":7,\"amount\":100,\"paymentDate\":\"" + LocalDate.now().plusDays(5) + "\",\"documentNumber\":\"1\"}";
        mvc.perform(post("/api/v1/payments").header("Authorization", taxpayer).contentType(MediaType.APPLICATION_JSON).content(future))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.details.paymentDate").exists());
        mvc.perform(post("/api/v1/payments").header("Authorization", taxpayer).contentType(MediaType.APPLICATION_JSON).content("{oops"))
                .andExpect(status().isBadRequest());
        mvc.perform(patch("/api/v1/payments").header("Authorization", taxpayer)).andExpect(status().isMethodNotAllowed());
    }

    /* ---------- Пользователи ---------- */

    @Test
    @DisplayName("Управление пользователями доступно только администратору")
    void usersAdminOnly() throws Exception {
        when(userService.findAll()).thenReturn(new UserResponseList(
                List.of(new UserResponse(1L, "admin@tax.ru", "Администратор", Role.ADMIN, true)), 1));
        when(userService.findById(1L)).thenReturn(new UserResponse(1L, "admin@tax.ru", "Администратор", Role.ADMIN, true));

        mvc.perform(get("/api/v1/admin/users").header("Authorization", admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.responses[0].role").value("ADMIN"));
        mvc.perform(get("/api/v1/admin/users/1").header("Authorization", admin)).andExpect(status().isOk());
        mvc.perform(get("/api/v1/admin/users").header("Authorization", inspector)).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Создание пользователя: успех 201, дубликат email 409, короткий пароль 400")
    void createUser() throws Exception {
        String ok = "{\"email\":\"new@tax.ru\",\"password\":\"secret1\",\"fullName\":\"Новый\",\"role\":\"INSPECTOR\"}";
        String dup = ok.replace("new@", "dup@");
        when(userService.save(argThat(r -> r != null && r.getEmail().startsWith("new"))))
                .thenReturn(new UserResponse(5L, "new@tax.ru", "Новый", Role.INSPECTOR, true));
        when(userService.save(argThat(r -> r != null && r.getEmail().startsWith("dup"))))
                .thenThrow(new EmailAlreadyExistsException("Пользователь с email dup@tax.ru уже существует"));

        mvc.perform(post("/api/v1/admin/users").header("Authorization", admin).contentType(MediaType.APPLICATION_JSON).content(ok))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/v1/admin/users").header("Authorization", admin).contentType(MediaType.APPLICATION_JSON).content(dup))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/v1/admin/users").header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                        .content(ok.replace("secret1", "123")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.details.password").exists());
    }

    @Test
    @DisplayName("Удаление пользователя передаёт в сервис email текущего администратора")
    void deleteUser() throws Exception {
        mvc.perform(delete("/api/v1/admin/users/2").header("Authorization", admin)).andExpect(status().isNoContent());
        verify(userService).deleteById(2L, "admin@tax.ru");
    }

    /* ---------- Статистика и справочники ---------- */

    @Test
    @DisplayName("Сводная статистика: пустая база не приводит к ошибке")
    void statistics() throws Exception {
        when(taxpayerRepository.count()).thenReturn(10L);
        when(declarationRepository.countByStatus("SUBMITTED")).thenReturn(2L);
        when(accrualRepository.sumTotalAmount()).thenReturn(new BigDecimal("1000.00"));
        when(accrualRepository.countByStatus("PAID")).thenReturn(5L);
        when(taxpayerRepository.countByTaxpayerType("INDIVIDUAL")).thenReturn(3L);

        mvc.perform(get("/api/v1/statistics/summary").header("Authorization", inspector))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalTaxpayers").value(10))
                .andExpect(jsonPath("$.pendingDeclarations").value(2))
                .andExpect(jsonPath("$.totalAmount").value(1000.00))
                .andExpect(jsonPath("$.totalDebt").value(0));
        mvc.perform(get("/api/v1/statistics/by-status").header("Authorization", admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.PAID").value(5));
        mvc.perform(get("/api/v1/statistics/by-type").header("Authorization", admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.INDIVIDUAL").value(3));
        mvc.perform(get("/api/v1/statistics/summary").header("Authorization", taxpayer)).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Справочники налогов и ставок доступны всем авторизованным")
    void dictionaries() throws Exception {
        TaxType vat = TaxType.builder().id(2L).name("НДС").category("FEDERAL").build();
        when(taxRateRepository.findAllWithTaxType()).thenReturn(List.of(
                TaxRate.builder().id(1L).taxType(vat).rate(new BigDecimal("22.00")).validFrom(LocalDate.of(2024, 1, 1)).build()));
        when(taxTypeService.findAllActive()).thenReturn(List.of(new TaxTypeResponse(2L, "НДС", "FEDERAL", null, true)));

        mvc.perform(get("/api/v1/tax-rates").header("Authorization", taxpayer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].taxTypeName").value("НДС"))
                .andExpect(jsonPath("$[0].rate").value(22.00));
        mvc.perform(get("/api/v1/tax-types").header("Authorization", taxpayer))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].name").value("НДС"));
        mvc.perform(get("/api/v1/tax-types")).andExpect(status().isUnauthorized());
    }
}
