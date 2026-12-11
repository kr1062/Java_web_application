package ru.tax.taxsystem.configuration;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Описание REST API для Swagger UI (/swagger-ui.html).
 * Для проверки защищённых методов нужно получить токен через POST /api/v1/auth/login
 * и ввести его в окне «Authorize».
 */
@Configuration
public class OpenApiConfig {

    public static final String BEARER = "bearerAuth";

    @Bean
    public OpenAPI taxSystemOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("ИСНУ — REST API системы налогового учёта")
                        .version("1.0")
                        .description("Методы для работы с налогоплательщиками, начислениями, декларациями, "
                                + "платежами, справочниками и пользователями. Авторизация — JWT-токен в заголовке "
                                + "Authorization: Bearer <токен>."))
                .components(new Components().addSecuritySchemes(BEARER, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")
                        .description("Токен из ответа POST /api/v1/auth/login")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER));
    }
}
