package ru.tax.taxsystem.security;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import ru.tax.taxsystem.exception.AccessForbiddenException;
import ru.tax.taxsystem.model.Taxpayer;
import ru.tax.taxsystem.repository.TaxDeclarationRepository;
import ru.tax.taxsystem.repository.TaxpayerRepository;

/**
 * Проверка владения данными на уровне бизнес-логики.
 * Администратор и инспектор работают со всеми налогоплательщиками,
 * пользователь с ролью TAXPAYER — только с карточкой, привязанной к его учётной записи.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TaxpayerAccessGuard {
    private final TaxpayerRepository taxpayerRepository;
    private final TaxDeclarationRepository declarationRepository;

    public static boolean isTaxpayer(Authentication authentication) {
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_TAXPAYER".equals(a.getAuthority()));
    }

    /** Проверяет, что пользователь вправе работать с данными налогоплательщика taxpayerId. */
    public void checkTaxpayer(Long taxpayerId, Authentication authentication) {
        if (!isTaxpayer(authentication)) {
            return;
        }
        Long ownId = taxpayerRepository.findByUserEmail(authentication.getName())
                .map(Taxpayer::getId)
                .orElse(null);
        if (ownId == null || !ownId.equals(taxpayerId)) {
            log.warn("Пользователь {} пытался получить данные налогоплательщика {}", authentication.getName(), taxpayerId);
            throw new AccessForbiddenException("Доступ разрешён только к собственным данным");
        }
    }

    /** Проверяет доступ к декларации через её налогоплательщика. */
    public void checkDeclaration(Long declarationId, Authentication authentication) {
        if (!isTaxpayer(authentication)) {
            return;
        }
        Long taxpayerId = declarationRepository.findById(declarationId)
                .map(d -> d.getTaxpayer().getId())
                .orElseThrow(() -> new ru.tax.taxsystem.exception.EntityNotFoundException(
                        "Декларация с ID " + declarationId + " не найдена"));
        checkTaxpayer(taxpayerId, authentication);
    }
}
