package ru.tax.taxsystem;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.boot.autoconfigure.jdbc.DataSourceTransactionManagerAutoConfiguration;
import org.springframework.boot.autoconfigure.liquibase.LiquibaseAutoConfiguration;
import org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration;
import org.springframework.boot.autoconfigure.data.jpa.JpaRepositoriesAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import ru.tax.taxsystem.repository.*;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.hamcrest.Matchers.hasKey;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Проверяет, что весь контекст приложения поднимается (без базы данных: репозитории заменены заглушками)
 * и что springdoc формирует документацию OpenAPI с описанием всех разделов API и схемой авторизации JWT.
 * Полученная спецификация сохраняется в target/openapi.json.
 */
@SpringBootTest(properties = {"app.init-demo-users=false", "spring.liquibase.enabled=false"})
@AutoConfigureMockMvc
@EnableAutoConfiguration(exclude = {DataSourceAutoConfiguration.class, DataSourceTransactionManagerAutoConfiguration.class,
        HibernateJpaAutoConfiguration.class, JpaRepositoriesAutoConfiguration.class, LiquibaseAutoConfiguration.class})
@DisplayName("Swagger / OpenAPI: документация REST API")
class OpenApiDocumentationTest {
    @Autowired MockMvc mvc;

    @MockBean UserRepository userRepository;
    @MockBean TaxpayerRepository taxpayerRepository;
    @MockBean TaxTypeRepository taxTypeRepository;
    @MockBean TaxRateRepository taxRateRepository;
    @MockBean TaxAccrualRepository taxAccrualRepository;
    @MockBean TaxDeclarationRepository taxDeclarationRepository;
    @MockBean PaymentRepository paymentRepository;

    @Test
    @DisplayName("Спецификация OpenAPI доступна без входа и описывает все разделы API")
    void apiDocsGenerated() throws Exception {
        MvcResult result = mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").exists())
                .andExpect(jsonPath("$.components.securitySchemes", hasKey("bearerAuth")))
                .andExpect(jsonPath("$.paths", hasKey("/api/v1/auth/login")))
                .andExpect(jsonPath("$.paths", hasKey("/api/v1/taxpayers")))
                .andExpect(jsonPath("$.paths", hasKey("/api/v1/declarations/{id}/review")))
                .andExpect(jsonPath("$.paths", hasKey("/api/v1/payments")))
                .andReturn();
        Files.writeString(Path.of("target", "openapi.json"),
                result.getResponse().getContentAsString(StandardCharsets.UTF_8), StandardCharsets.UTF_8);
    }

    @Test
    @DisplayName("Swagger UI открывается без входа")
    void swaggerUiAvailable() throws Exception {
        mvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Проверка состояния (actuator/health) доступна без входа")
    void healthEndpointPublic() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }
}
