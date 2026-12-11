package ru.tax.taxsystem.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.tax.taxsystem.dto.TaxAccrualRequest;
import ru.tax.taxsystem.exception.BusinessException;
import ru.tax.taxsystem.exception.EntityNotFoundException;
import ru.tax.taxsystem.mapper.TaxAccrualMapper;
import ru.tax.taxsystem.model.TaxAccrual;
import ru.tax.taxsystem.model.TaxType;
import ru.tax.taxsystem.model.Taxpayer;
import ru.tax.taxsystem.repository.TaxAccrualRepository;
import ru.tax.taxsystem.repository.TaxTypeRepository;
import ru.tax.taxsystem.repository.TaxpayerRepository;
import ru.tax.taxsystem.service.impl.TaxAccrualServiceImpl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("TaxAccrualServiceImpl: начисления")
class TaxAccrualServiceImplTest {
    @Mock TaxAccrualRepository accrualRepository;
    @Mock TaxpayerRepository taxpayerRepository;
    @Mock TaxTypeRepository taxTypeRepository;
    @Mock TaxAccrualMapper mapper;
    @InjectMocks TaxAccrualServiceImpl service;

    @BeforeEach
    void setUp() {
        lenient().when(taxpayerRepository.findById(1L)).thenReturn(Optional.of(Taxpayer.builder().id(1L).build()));
        lenient().when(taxTypeRepository.findById(2L))
                .thenReturn(Optional.of(TaxType.builder().id(2L).name("НДФЛ").category("FEDERAL").build()));
        lenient().when(accrualRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    private TaxAccrualRequest request(LocalDate accrualDate, LocalDate dueDate) {
        return TaxAccrualRequest.builder().taxpayerId(1L).taxTypeId(2L)
                .accrualDate(accrualDate).dueDate(dueDate)
                .amount(new BigDecimal("5000.00")).period(" 2026-Q2 ").build();
    }

    @Test
    @DisplayName("Новое начисление со сроком в будущем получает статус ACCRUED")
    void newAccrualIsAccrued() {
        service.save(request(LocalDate.now(), LocalDate.now().plusDays(30)));

        ArgumentCaptor<TaxAccrual> captor = ArgumentCaptor.forClass(TaxAccrual.class);
        verify(accrualRepository).save(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo("ACCRUED");
        assertThat(captor.getValue().getPeriod()).isEqualTo("2026-Q2");
    }

    @Test
    @DisplayName("Начисление с истёкшим сроком сразу получает статус OVERDUE")
    void pastDueAccrualIsOverdue() {
        service.save(request(LocalDate.now().minusDays(60), LocalDate.now().minusDays(1)));

        ArgumentCaptor<TaxAccrual> captor = ArgumentCaptor.forClass(TaxAccrual.class);
        verify(accrualRepository).save(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo("OVERDUE");
    }

    @Test
    @DisplayName("Срок уплаты раньше даты начисления — ошибка")
    void dueBeforeAccrual() {
        assertThatThrownBy(() -> service.save(request(LocalDate.now(), LocalDate.now().minusDays(1))))
                .isInstanceOf(BusinessException.class);
        verify(accrualRepository, never()).save(any());
    }

    @Test
    @DisplayName("Удаление несуществующего начисления — EntityNotFoundException")
    void deleteMissing() {
        when(accrualRepository.existsById(7L)).thenReturn(false);

        assertThatThrownBy(() -> service.deleteById(7L)).isInstanceOf(EntityNotFoundException.class);
        verify(accrualRepository, never()).deleteById(any());
    }

    @Test
    @DisplayName("markOverdue передаёт в репозиторий текущую дату")
    void markOverdue() {
        when(accrualRepository.markOverdue(eq(LocalDate.now()))).thenReturn(3);

        assertThat(service.markOverdue()).isEqualTo(3);
    }
}
