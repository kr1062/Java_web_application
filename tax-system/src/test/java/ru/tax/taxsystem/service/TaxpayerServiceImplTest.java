package ru.tax.taxsystem.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.tax.taxsystem.dto.TaxpayerFullResponse;
import ru.tax.taxsystem.dto.TaxpayerRequest;
import ru.tax.taxsystem.dto.TaxpayerResponseList;
import ru.tax.taxsystem.exception.EntityNotFoundException;
import ru.tax.taxsystem.exception.InnAlreadyExistsException;
import ru.tax.taxsystem.mapper.TaxAccrualMapperImpl;
import ru.tax.taxsystem.mapper.TaxpayerMapperImpl;
import ru.tax.taxsystem.model.TaxAccrual;
import ru.tax.taxsystem.model.TaxType;
import ru.tax.taxsystem.model.Taxpayer;
import ru.tax.taxsystem.repository.TaxpayerRepository;
import ru.tax.taxsystem.service.impl.TaxpayerServiceImpl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("TaxpayerServiceImpl: реестр налогоплательщиков")
class TaxpayerServiceImplTest {
    @Mock TaxpayerRepository repository;
    private TaxpayerServiceImpl service;

    private final Taxpayer sber = Taxpayer.builder().id(1L).inn("7707083893").name("ПАО Сбербанк")
            .taxpayerType("LEGAL_ENTITY").registrationDate(LocalDate.of(1991, 6, 24)).build();
    private final Taxpayer ivanov = Taxpayer.builder().id(6L).inn("502712345678").name("Иванов Иван Иванович")
            .taxpayerType("INDIVIDUAL").registrationDate(LocalDate.of(2020, 1, 15)).build();
    private final Taxpayer kuznetsov = Taxpayer.builder().id(9L).inn("771512345678").name("ИП Кузнецов А.В.")
            .taxpayerType("INDIVIDUAL_ENTREPRENEUR").registrationDate(LocalDate.of(2018, 9, 12)).build();

    @BeforeEach
    void setUp() {
        service = new TaxpayerServiceImpl(repository, new TaxpayerMapperImpl(new TaxAccrualMapperImpl()));
        lenient().when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    private static TaxpayerRequest request(String inn) {
        return TaxpayerRequest.builder().inn(inn).kpp(" ").ogrn("1157746123456").name("  ООО Ромашка ")
                .taxpayerType("LEGAL_ENTITY").address("г. Москва").email("").registrationDate(LocalDate.of(2015, 5, 15))
                .taxInspectorateCode("7701").build();
    }

    @Test
    @DisplayName("Добавление: пустые строки сохраняются как NULL, название обрезается")
    void saveNormalizesFields() {
        when(repository.existsByInn("7701123456")).thenReturn(false);

        service.save(request("7701123456"));

        ArgumentCaptor<Taxpayer> captor = ArgumentCaptor.forClass(Taxpayer.class);
        verify(repository).save(captor.capture());
        Taxpayer saved = captor.getValue();
        assertThat(saved.getName()).isEqualTo("ООО Ромашка");
        assertThat(saved.getKpp()).isNull();
        assertThat(saved.getEmail()).isNull();
        assertThat(saved.getTaxInspectorateCode()).isEqualTo("7701");
    }

    @Test
    @DisplayName("Добавление с существующим ИНН запрещено")
    void saveDuplicateInn() {
        when(repository.existsByInn("7707083893")).thenReturn(true);

        assertThatThrownBy(() -> service.save(request("7707083893"))).isInstanceOf(InnAlreadyExistsException.class);
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("Изменение обновляет все поля, включая тип и дату регистрации")
    void updateAllFields() {
        when(repository.findById(1L)).thenReturn(Optional.of(sber));
        TaxpayerRequest r = request("7707083893");
        r.setTaxpayerType("INDIVIDUAL_ENTREPRENEUR");

        service.update(1L, r);

        assertThat(sber.getTaxpayerType()).isEqualTo("INDIVIDUAL_ENTREPRENEUR");
        assertThat(sber.getRegistrationDate()).isEqualTo(LocalDate.of(2015, 5, 15));
        assertThat(sber.getAddress()).isEqualTo("г. Москва");
        verify(repository, never()).existsByInn(any());
    }

    @Test
    @DisplayName("Смена ИНН на занятый запрещена")
    void updateToBusyInn() {
        when(repository.findById(1L)).thenReturn(Optional.of(sber));
        when(repository.existsByInn("7736050003")).thenReturn(true);

        assertThatThrownBy(() -> service.update(1L, request("7736050003"))).isInstanceOf(InnAlreadyExistsException.class);
    }

    @Test
    @DisplayName("Поиск по строке и типу одновременно")
    void searchCombinesQueryAndType() {
        when(repository.findByNameContainingIgnoreCaseOrInnContaining("77", "77")).thenReturn(List.of(kuznetsov, sber));

        TaxpayerResponseList result = service.search(" 77 ", "LEGAL_ENTITY");

        assertThat(result.getTotalCount()).isEqualTo(1);
        assertThat(result.getResponses().get(0).getName()).isEqualTo("ПАО Сбербанк");
    }

    @Test
    @DisplayName("Пустой запрос возвращает всех, отсортированных по ID")
    void searchEmptyQuery() {
        when(repository.findAll()).thenReturn(List.of(kuznetsov, sber, ivanov));

        TaxpayerResponseList result = service.search(null, null);

        assertThat(result.getResponses()).extracting("id").containsExactly(1L, 6L, 9L);
    }

    @Test
    @DisplayName("Фильтр по типу и полный список")
    void findByTypeAndAll() {
        when(repository.findByTaxpayerType("INDIVIDUAL")).thenReturn(List.of(ivanov));
        when(repository.findAll()).thenReturn(List.of(ivanov, sber));

        assertThat(service.findByType("INDIVIDUAL").getTotalCount()).isEqualTo(1);
        assertThat(service.findAll().getResponses()).extracting("id").containsExactly(1L, 6L);
    }

    @Test
    @DisplayName("Карточка содержит реквизиты и начисления")
    void findByIdWithAccruals() {
        sber.setKpp("773601001");
        sber.getAccruals().add(TaxAccrual.builder().id(5L).taxpayer(sber)
                .taxType(TaxType.builder().id(2L).name("НДС").build())
                .amount(new BigDecimal("100.00")).status("ACCRUED").period("2026-Q1").build());
        when(repository.findById(1L)).thenReturn(Optional.of(sber));

        TaxpayerFullResponse card = service.findById(1L);

        assertThat(card.getKpp()).isEqualTo("773601001");
        assertThat(card.getAccruals()).hasSize(1);
        assertThat(card.getAccruals().get(0).getTaxTypeName()).isEqualTo("НДС");
    }

    @Test
    @DisplayName("Своя карточка: найдена или пустой список")
    void findMyTaxpayer() {
        when(repository.findByUserEmail("taxpayer@tax.ru")).thenReturn(Optional.of(ivanov));
        when(repository.findByUserEmail("nobody@tax.ru")).thenReturn(Optional.empty());

        assertThat(service.findMyTaxpayer("taxpayer@tax.ru").getTotalCount()).isEqualTo(1);
        assertThat(service.findMyTaxpayer("nobody@tax.ru").getTotalCount()).isZero();
    }

    @Test
    @DisplayName("Удаление несуществующего — EntityNotFoundException")
    void deleteMissing() {
        when(repository.findById(42L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.deleteById(42L)).isInstanceOf(EntityNotFoundException.class);
    }

    @Test
    @DisplayName("Удаление существующего налогоплательщика")
    void deleteExisting() {
        when(repository.findById(1L)).thenReturn(Optional.of(sber));

        service.deleteById(1L);

        verify(repository).delete(sber);
    }
}
