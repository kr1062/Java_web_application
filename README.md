# ИСНУ — информационно-справочная система налогового учёта

Веб-приложение на Spring Boot 3.2 (Java 21) с PostgreSQL. Интерфейс написан на HTML и JavaScript и работает через REST API.

## Запуск в Docker

```bash
cp .env.example .env          # при необходимости поменять пароли и секрет JWT
docker compose up -d --build
```

- Приложение: http://localhost:8080
- Swagger UI: http://localhost:8080/swagger-ui.html
- Проверка состояния: http://localhost:8080/actuator/health

Схему базы данных создают миграции Liquibase (`tax-system/src/main/resources/db/changelog`). Журналы пишутся в `./logs`.

## Запуск без Docker

Нужна PostgreSQL с базой `tax_accounting_system`. Параметры подключения задаются переменными `DB_URL`, `DB_USERNAME` и `DB_PASSWORD`.

```bash
cd tax-system
mvn spring-boot:run
```

## Тесты

```bash
cd tax-system
mvn verify            # тесты + отчёт JaCoCo (target/site/jacoco), порог покрытия строк 90 %
mvn test -Dit=true    # дополнительно интеграционный тест миграций (нужен Docker, Testcontainers)
```

## Демо-пользователи (пароль `password`)

| Роль | Email |
|---|---|
| Администратор | admin@tax.ru |
| Инспектор | inspector@tax.ru |
| Налогоплательщик | taxpayer@tax.ru |

Пояснительная записка лежит в каталоге `docs/`.
