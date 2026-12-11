package ru.tax.taxsystem.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import ru.tax.taxsystem.exception.AccessForbiddenException;
import ru.tax.taxsystem.model.TaxDeclaration;
import ru.tax.taxsystem.model.Taxpayer;
import ru.tax.taxsystem.repository.TaxDeclarationRepository;
import ru.tax.taxsystem.repository.TaxpayerRepository;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("TaxpayerAccessGuard: доступ только к своим данным")
class TaxpayerAccessGuardTest {
    @Mock TaxpayerRepository taxpayerRepository;
    @Mock TaxDeclarationRepository declarationRepository;
    @InjectMocks TaxpayerAccessGuard guard;

    private static Authentication auth(String email, String role) {
        return new UsernamePasswordAuthenticationToken(email, null, List.of(new SimpleGrantedAuthority("ROLE_" + role)));
    }

    @Test
    @DisplayName("Инспектор имеет доступ к любому налогоплательщику")
    void inspectorAllowed() {
        assertThatCode(() -> guard.checkTaxpayer(42L, auth("inspector@tax.ru", "INSPECTOR"))).doesNotThrowAnyException();
        verifyNoInteractions(taxpayerRepository);
    }

    @Test
    @DisplayName("Налогоплательщик имеет доступ к своей карточке")
    void ownDataAllowed() {
        when(taxpayerRepository.findByUserEmail("taxpayer@tax.ru")).thenReturn(Optional.of(Taxpayer.builder().id(3L).build()));

        assertThatCode(() -> guard.checkTaxpayer(3L, auth("taxpayer@tax.ru", "TAXPAYER"))).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("Налогоплательщик не может открыть чужую карточку")
    void foreignDataForbidden() {
        when(taxpayerRepository.findByUserEmail("taxpayer@tax.ru")).thenReturn(Optional.of(Taxpayer.builder().id(3L).build()));

        assertThatThrownBy(() -> guard.checkTaxpayer(1L, auth("taxpayer@tax.ru", "TAXPAYER")))
                .isInstanceOf(AccessForbiddenException.class);
    }

    @Test
    @DisplayName("Пользователь без привязанной карточки не получает доступ")
    void noLinkedTaxpayer() {
        when(taxpayerRepository.findByUserEmail("new@tax.ru")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> guard.checkTaxpayer(1L, auth("new@tax.ru", "TAXPAYER")))
                .isInstanceOf(AccessForbiddenException.class);
    }

    @Test
    @DisplayName("Доступ к декларации проверяется через её налогоплательщика")
    void declarationOfAnotherTaxpayer() {
        when(declarationRepository.findById(9L)).thenReturn(Optional.of(
                TaxDeclaration.builder().id(9L).taxpayer(Taxpayer.builder().id(1L).build()).build()));
        when(taxpayerRepository.findByUserEmail("taxpayer@tax.ru")).thenReturn(Optional.of(Taxpayer.builder().id(3L).build()));

        assertThatThrownBy(() -> guard.checkDeclaration(9L, auth("taxpayer@tax.ru", "TAXPAYER")))
                .isInstanceOf(AccessForbiddenException.class);
    }
}
