package ru.tax.taxsystem.mapper;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ru.tax.taxsystem.dto.*;
import ru.tax.taxsystem.model.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Мапперы: преобразование сущностей в DTO")
class MappersTest {
    private final Taxpayer taxpayer = Taxpayer.builder().id(1L).inn("7707083893").name("ПАО Сбербанк").build();
    private final TaxType vat = TaxType.builder().id(2L).name("НДС").category("FEDERAL").description("Налог на добавленную стоимость").build();

    @Test
    @DisplayName("Начисление: название налога и суммы переносятся в ответ")
    void accrual() {
        TaxAccrual a = TaxAccrual.builder().id(10L).taxpayer(taxpayer).taxType(vat).amount(new BigDecimal("500.00"))
                .paidAmount(new BigDecimal("100.00")).status("PARTIALLY_PAID").period("2026-Q1")
                .accrualDate(LocalDate.of(2026, 1, 1)).dueDate(LocalDate.of(2026, 2, 1)).build();
        TaxAccrualMapperImpl mapper = new TaxAccrualMapperImpl();

        TaxAccrualResponse r = mapper.toResponse(a);
        TaxAccrualResponseForList l = mapper.toResponseForList(a);

        assertThat(r.getTaxpayerId()).isEqualTo(1L);
        assertThat(r.getTaxTypeName()).isEqualTo("НДС");
        assertThat(r.getPaidAmount()).isEqualByComparingTo("100.00");
        assertThat(l.getStatus()).isEqualTo("PARTIALLY_PAID");
        assertThat(mapper.toResponseList(List.of(a, a))).hasSize(2);
    }

    @Test
    @DisplayName("Платёж без начисления: taxAccrualId = null")
    void payment() {
        PaymentMapperImpl mapper = new PaymentMapperImpl();
        Payment withoutAccrual = Payment.builder().id(1L).taxpayer(taxpayer).amount(BigDecimal.TEN).documentNumber("№ 1").build();
        Payment withAccrual = Payment.builder().id(2L).taxpayer(taxpayer).taxAccrual(TaxAccrual.builder().id(10L).build())
                .amount(BigDecimal.ONE).build();

        assertThat(mapper.toResponse(withoutAccrual).getTaxAccrualId()).isNull();
        assertThat(mapper.toResponseList(List.of(withAccrual)).get(0).getTaxAccrualId()).isEqualTo(10L);
    }

    @Test
    @DisplayName("Декларация, ставка и вид налога")
    void declarationRateType() {
        TaxDeclaration d = TaxDeclaration.builder().id(4L).taxpayer(taxpayer).taxType(vat).period("2026-Q2")
                .declaredAmount(new BigDecimal("1800000.00")).status("REJECTED").rejectionReason("Неверно указан код ОКТМО").build();
        TaxRate rate = TaxRate.builder().id(1L).taxType(vat).rate(new BigDecimal("22.00")).validFrom(LocalDate.of(2024, 1, 1)).regionCode("77").build();

        TaxDeclarationResponse dr = new TaxDeclarationMapperImpl().toResponseList(List.of(d)).get(0);
        TaxRateResponse rr = new TaxRateMapperImpl().toResponse(rate);
        TaxTypeResponse tr = new TaxTypeMapperImpl().toResponseList(List.of(vat)).get(0);

        assertThat(dr.getRejectionReason()).isEqualTo("Неверно указан код ОКТМО");
        assertThat(dr.getTaxTypeName()).isEqualTo("НДС");
        assertThat(rr.getRate()).isEqualByComparingTo("22.00");
        assertThat(rr.getRegionCode()).isEqualTo("77");
        assertThat(tr.getCategory()).isEqualTo("FEDERAL");
    }
}
