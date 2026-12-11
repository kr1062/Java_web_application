package ru.tax.taxsystem.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.tax.taxsystem.dto.PaymentRequest;
import ru.tax.taxsystem.exception.BusinessException;
import ru.tax.taxsystem.exception.EntityNotFoundException;
import ru.tax.taxsystem.mapper.PaymentMapper;
import ru.tax.taxsystem.model.Payment;
import ru.tax.taxsystem.model.TaxAccrual;
import ru.tax.taxsystem.model.Taxpayer;
import ru.tax.taxsystem.repository.PaymentRepository;
import ru.tax.taxsystem.repository.TaxAccrualRepository;
import ru.tax.taxsystem.repository.TaxpayerRepository;
import ru.tax.taxsystem.service.impl.PaymentServiceImpl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("PaymentServiceImpl: регистрация платежей")
class PaymentServiceImplTest {
    @Mock PaymentRepository paymentRepository;
    @Mock TaxpayerRepository taxpayerRepository;
    @Mock TaxAccrualRepository accrualRepository;
    @Mock PaymentMapper mapper;
    @InjectMocks PaymentServiceImpl service;

    private Taxpayer taxpayer;
    private TaxAccrual accrual;

    @BeforeEach
    void setUp() {
        taxpayer = Taxpayer.builder().id(1L).inn("7707083893").name("ПАО Сбербанк").build();
        accrual = TaxAccrual.builder().id(10L).taxpayer(taxpayer)
                .amount(new BigDecimal("1000.00")).paidAmount(BigDecimal.ZERO).status("ACCRUED").build();
        lenient().when(taxpayerRepository.findById(1L)).thenReturn(Optional.of(taxpayer));
        lenient().when(accrualRepository.findById(10L)).thenReturn(Optional.of(accrual));
        lenient().when(paymentRepository.save(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private PaymentRequest request(String amount, Long accrualId) {
        return PaymentRequest.builder().taxpayerId(1L).taxAccrualId(accrualId)
                .amount(new BigDecimal(amount)).paymentDate(LocalDate.now()).documentNumber("П/П 1").build();
    }

    @Test
    @DisplayName("Полная оплата переводит начисление в статус PAID")
    void fullPaymentMarksAccrualPaid() {
        service.save(request("1000.00", 10L));

        assertThat(accrual.getPaidAmount()).isEqualByComparingTo("1000.00");
        assertThat(accrual.getStatus()).isEqualTo("PAID");
        verify(accrualRepository).save(accrual);
        verify(paymentRepository).save(any(Payment.class));
    }

    @Test
    @DisplayName("Частичная оплата переводит начисление в статус PARTIALLY_PAID")
    void partialPayment() {
        service.save(request("400.00", 10L));

        assertThat(accrual.getPaidAmount()).isEqualByComparingTo("400.00");
        assertThat(accrual.getStatus()).isEqualTo("PARTIALLY_PAID");
    }

    @Test
    @DisplayName("Платёж больше остатка долга отклоняется")
    void overpaymentRejected() {
        accrual.setPaidAmount(new BigDecimal("900.00"));

        assertThatThrownBy(() -> service.save(request("200.00", 10L)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("превышает остаток");
        verify(paymentRepository, never()).save(any());
    }

    @Test
    @DisplayName("Нельзя оплатить уже оплаченное начисление")
    void alreadyPaidRejected() {
        accrual.setStatus("PAID");

        assertThatThrownBy(() -> service.save(request("1.00", 10L)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("уже полностью оплачено");
    }

    @Test
    @DisplayName("Нельзя оплатить начисление другого налогоплательщика")
    void foreignAccrualRejected() {
        accrual.setTaxpayer(Taxpayer.builder().id(2L).build());

        assertThatThrownBy(() -> service.save(request("10.00", 10L)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("другому налогоплательщику");
    }

    @Test
    @DisplayName("Платёж без начисления сохраняется без изменения начислений")
    void paymentWithoutAccrual() {
        service.save(request("50.00", null));

        verify(accrualRepository, never()).save(any());
        verify(paymentRepository).save(any(Payment.class));
    }

    @Test
    @DisplayName("Неизвестный налогоплательщик — EntityNotFoundException")
    void unknownTaxpayer() {
        when(taxpayerRepository.findById(99L)).thenReturn(Optional.empty());
        PaymentRequest r = request("10.00", null);
        r.setTaxpayerId(99L);

        assertThatThrownBy(() -> service.save(r)).isInstanceOf(EntityNotFoundException.class);
    }
}
