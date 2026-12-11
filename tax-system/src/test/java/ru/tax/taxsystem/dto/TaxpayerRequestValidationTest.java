package ru.tax.taxsystem.dto;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("TaxpayerRequest: проверка входных данных")
class TaxpayerRequestValidationTest {
    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void init() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void close() {
        factory.close();
    }

    private static TaxpayerRequest valid() {
        return TaxpayerRequest.builder()
                .inn("7701123456").kpp("770101001").ogrn("1027700132195")
                .name("ООО Ромашка").taxpayerType("LEGAL_ENTITY")
                .email("info@romashka.ru").phone("+7 (495) 123-45-67")
                .registrationDate(LocalDate.of(2020, 1, 15)).build();
    }

    private static Set<String> invalidFields(TaxpayerRequest r) {
        Set<ConstraintViolation<TaxpayerRequest>> v = validator.validate(r);
        return v.stream().map(c -> c.getPropertyPath().toString()).collect(java.util.stream.Collectors.toSet());
    }

    @Test
    @DisplayName("Корректные данные проходят проверку")
    void validRequest() {
        assertThat(invalidFields(valid())).isEmpty();
    }

    @ParameterizedTest(name = "ИНН «{0}» отклоняется")
    @ValueSource(strings = {"123", "77011234567", "770112345A", ""})
    void invalidInn(String inn) {
        TaxpayerRequest r = valid();
        r.setInn(inn);
        assertThat(invalidFields(r)).contains("inn");
    }

    @Test
    @DisplayName("12-значный ИНН физического лица допустим")
    void individualInn() {
        TaxpayerRequest r = valid();
        r.setInn("500100732259");
        r.setTaxpayerType("INDIVIDUAL");
        r.setKpp(null);
        r.setOgrn(null);
        assertThat(invalidFields(r)).isEmpty();
    }

    @Test
    @DisplayName("Неверные КПП, ОГРН, email и тип отклоняются")
    void invalidOtherFields() {
        TaxpayerRequest r = valid();
        r.setKpp("12345");
        r.setOgrn("123");
        r.setEmail("not-an-email");
        r.setTaxpayerType("COMPANY");
        assertThat(invalidFields(r)).contains("kpp", "ogrn", "email", "taxpayerType");
    }

    @Test
    @DisplayName("Дата регистрации в будущем отклоняется")
    void futureRegistrationDate() {
        TaxpayerRequest r = valid();
        r.setRegistrationDate(LocalDate.now().plusDays(1));
        assertThat(invalidFields(r)).contains("registrationDate");
    }
}
