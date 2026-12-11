package ru.tax.taxsystem.configuration;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import ru.tax.taxsystem.security.JwtFilter;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

/**
 * Журналирует каждый запрос к REST API: метод, адрес, пользователь, код ответа и длительность.
 * Каждому запросу присваивается короткий идентификатор (MDC requestId), по которому
 * в журнале можно найти все связанные с ним записи.
 */
@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestLoggingFilter extends OncePerRequestFilter {

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        long start = System.currentTimeMillis();
        MDC.put("requestId", UUID.randomUUID().toString().substring(0, 8));
        try {
            chain.doFilter(request, response);
        } finally {
            long duration = System.currentTimeMillis() - start;
            int status = response.getStatus();
            String user = currentUser(request);
            if (status >= 500) {
                log.error("{} {} → {} ({} мс), пользователь: {}", request.getMethod(), request.getRequestURI(), status, duration, user);
            } else if (status >= 400) {
                log.warn("{} {} → {} ({} мс), пользователь: {}", request.getMethod(), request.getRequestURI(), status, duration, user);
            } else {
                log.info("{} {} → {} ({} мс), пользователь: {}", request.getMethod(), request.getRequestURI(), status, duration, user);
            }
            MDC.remove("requestId");
        }
    }

    /**
     * Пользователя запоминает JwtFilter в атрибуте запроса: к моменту записи в журнал
     * Spring Security уже очищает свой контекст, поэтому брать имя оттуда нельзя.
     */
    private String currentUser(HttpServletRequest request) {
        Object user = request.getAttribute(JwtFilter.USER_ATTRIBUTE);
        return user != null ? user.toString() : "anonymous";
    }
}
