package ru.tax.taxsystem.configuration;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import ru.tax.taxsystem.security.JwtFilter;

import java.util.List;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {
    private final JwtFilter jwtFilter;
    private final UserDetailsService userDetailsService;

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/v1/auth/**").permitAll()
                        .requestMatchers("/", "/*.css", "/*.js", "/*.html", "/favicon.ico", "/static/**").permitAll()

                        .requestMatchers("/api/v1/admin/**").hasRole("ADMIN")

                        .requestMatchers(HttpMethod.GET, "/api/v1/tax-types/**").authenticated()

                        .requestMatchers(HttpMethod.POST, "/api/v1/taxpayers/**").hasAnyRole("ADMIN", "INSPECTOR")
                        .requestMatchers(HttpMethod.PUT, "/api/v1/taxpayers/**").hasAnyRole("ADMIN", "INSPECTOR")
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/taxpayers/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/v1/taxpayers/**").authenticated()

                        .requestMatchers(HttpMethod.POST, "/api/v1/accruals/**").hasAnyRole("ADMIN", "INSPECTOR")
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/accruals/**").hasAnyRole("ADMIN", "INSPECTOR")
                        .requestMatchers(HttpMethod.GET, "/api/v1/accruals/**").authenticated()

                        .requestMatchers(HttpMethod.PUT, "/api/v1/declarations/*/review").hasAnyRole("ADMIN", "INSPECTOR")
                        .requestMatchers(HttpMethod.POST, "/api/v1/declarations/**").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/v1/declarations/**").authenticated()

                        .requestMatchers("/api/v1/payments/**").authenticated()

                        .requestMatchers("/api/v1/statistics/**").hasAnyRole("ADMIN", "INSPECTOR")

                        .anyRequest().authenticated()
                )
                .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(List.of("http://localhost:5173", "http://localhost:8080"));
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    @Bean
    public AuthenticationManager authenticationManager(PasswordEncoder passwordEncoder) {
        DaoAuthenticationProvider authProvider = new DaoAuthenticationProvider();
        authProvider.setUserDetailsService(userDetailsService);
        authProvider.setPasswordEncoder(passwordEncoder);
        return new ProviderManager(authProvider);
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}