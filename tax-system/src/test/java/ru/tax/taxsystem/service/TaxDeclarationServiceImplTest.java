package ru.tax.taxsystem.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.tax.taxsystem.dto.TaxDeclarationRequest;
import ru.tax.taxsystem.exception.BusinessException;
import ru.tax.taxsystem.mapper.TaxDeclarationMapper;
import ru.tax.taxsystem.model.*;
import ru.tax.taxsystem.repository.*;
import ru.tax.taxsystem.service.impl.TaxDeclarationServiceImpl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("TaxDeclarationServiceImpl: жизненный цикл декларации")
class TaxDeclarationServiceImplTest {
    @Mock TaxDeclarationRepository declarationRepository;
    @Mock TaxpayerRepository taxpayerRepository;
    @Mock TaxTypeRepository taxTypeRepository;
    @Mock TaxAccrualRepository taxAccrualRepository;
    @Mock TaxRateRepository taxRateRepository;
    @Mock TaxDeclarationMapper mapper;
    @InjectMocks TaxDeclarationServiceImpl service;

    private TaxDeclaration declaration;
    private TaxType vat;

    @BeforeEach
    void setUp() {
        vat = TaxType.builder().id(1L).name("НДС").category("FEDERAL").build();
        declaration = TaxDeclaration.builder().id(5L)
                .taxpayer(Taxpayer.builder().id(1L).build())
                .taxType(vat).period("2026-Q1")
                .declaredAmount(new BigDecimal("100000.00")).status("SUBMITTED").build();
        lenient().when(declarationRepository.findById(5L)).thenReturn(Optional.of(declaration));
        lenient().when(declarationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    @DisplayName("Одобрение создаёт начисление: сумма × ставка / 100")
    void approveCreatesAccrual() {
        when(taxRateRepository.findFirstByTaxTypeIdOrderByValidFromDesc(1L))
                .thenReturn(Optional.of(TaxRate.builder().rate(new BigDecimal("20.00")).build()));

        service.review(5L, "APPROVED", null);

        ArgumentCaptor<TaxAccrual> captor = ArgumentCaptor.forClass(TaxAccrual.class);
        verify(taxAccrualRepository).save(captor.capture());
        TaxAccrual accrual = captor.getValue();
        assertThat(accrual.getAmount()).isEqualByComparingTo("20000.00");
        assertThat(accrual.getStatus()).isEqualTo("ACCRUED");
        assertThat(accrual.getDueDate()).isEqualTo(LocalDate.now().plusMonths(1));
        assertThat(declaration.getStatus()).isEqualTo("APPROVED");
    }

    @Test
    @DisplayName("Одобрение без ставки налога невозможно")
    void approveWithoutRate() {
        when(taxRateRepository.findFirstByTaxTypeIdOrderByValidFromDesc(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.review(5L, "APPROVED", null))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("не задана ставка");
        verify(taxAccrualRepository, never()).save(any());
    }

    @Test
    @DisplayName("Отклонение без причины запрещено")
    void rejectRequiresReason() {
        assertThatThrownBy(() -> service.review(5L, "REJECTED", "  "))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Причина отказа");
    }

    @Test
    @DisplayName("Отклонение сохраняет причину и не создаёт начисление")
    void rejectStoresReason() {
        service.review(5L, "REJECTED", " Неверная сумма ");

        assertThat(declaration.getStatus()).isEqualTo("REJECTED");
        assertThat(declaration.getRejectionReason()).isEqualTo("Неверная сумма");
        verifyNoInteractions(taxAccrualRepository);
    }

    @Test
    @DisplayName("Проверять можно только декларацию со статусом SUBMITTED")
    void reviewOnlySubmitted() {
        declaration.setStatus("DRAFT");

        assertThatThrownBy(() -> service.review(5L, "APPROVED", null))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("Недопустимый результат проверки отклоняется")
    void invalidReviewStatus() {
        assertThatThrownBy(() -> service.review(5L, "DRAFT", null))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("Отправка на проверку: DRAFT → SUBMITTED")
    void submitDraft() {
        declaration.setStatus("DRAFT");

        service.submit(5L);

        assertThat(declaration.getStatus()).isEqualTo("SUBMITTED");
    }

    @Test
    @DisplayName("Новая декларация создаётся черновиком, период обрезается")
    void saveCreatesDraft() {
        when(taxpayerRepository.findById(1L)).thenReturn(Optional.of(Taxpayer.builder().id(1L).build()));
        when(taxTypeRepository.findById(1L)).thenReturn(Optional.of(vat));
        TaxDeclarationRequest request = TaxDeclarationRequest.builder().taxpayerId(1L).taxTypeId(1L)
                .period(" 2026-Q3 ").declaredAmount(new BigDecimal("1000.00")).build();

        service.save(request);

        ArgumentCaptor<TaxDeclaration> captor = ArgumentCaptor.forClass(TaxDeclaration.class);
        verify(declarationRepository).save(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo("DRAFT");
        assertThat(captor.getValue().getPeriod()).isEqualTo("2026-Q3");
    }

    @Test
    @DisplayName("Декларация без периода или с нулевой суммой отклоняется")
    void saveValidation() {
        TaxDeclarationRequest noPeriod = TaxDeclarationRequest.builder().taxpayerId(1L).taxTypeId(1L)
                .period(" ").declaredAmount(BigDecimal.TEN).build();
        TaxDeclarationRequest zero = TaxDeclarationRequest.builder().taxpayerId(1L).taxTypeId(1L)
                .period("2026").declaredAmount(BigDecimal.ZERO).build();

        assertThatThrownBy(() -> service.save(noPeriod)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> service.save(zero)).isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("Списки деклараций берутся из репозитория в порядке убывания ID")
    void finders() {
        when(declarationRepository.findAllByOrderByIdDesc()).thenReturn(java.util.List.of(declaration));
        when(declarationRepository.findByTaxpayerIdOrderByIdDesc(1L)).thenReturn(java.util.List.of(declaration));
        when(declarationRepository.findByStatus("SUBMITTED")).thenReturn(java.util.List.of(declaration));

        service.findAll();
        service.findByTaxpayerId(1L);
        service.findByStatus("SUBMITTED");

        verify(mapper, times(3)).toResponseList(java.util.List.of(declaration));
    }

    @Test
    @DisplayName("Несуществующая декларация — EntityNotFoundException")
    void missingDeclaration() {
        when(declarationRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.submit(99L)).isInstanceOf(ru.tax.taxsystem.exception.EntityNotFoundException.class);
    }

    @Test
    @DisplayName("Повторная отправка на проверку запрещена")
    void submitTwice() {
        assertThatThrownBy(() -> service.submit(5L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("только черновик");
    }
}
