package ua.edu.ldubgd.support.config;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.AuthenticationEntryPoint;

@Configuration
@EnableWebSecurity
public class SecurityConfiguration {
    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    @Order(1)
    SecurityFilterChain apiSecurity(HttpSecurity http) throws Exception {
        AuthenticationEntryPoint basicEntryPoint = (request, response, failure) -> {
            response.setHeader("WWW-Authenticate", "Basic realm=\"Family Support API\"");
            problem(response, 401, "Потрібна автентифікація");
        };
        return http.securityMatcher("/api/**")
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .csrf(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.POST, "/api/requests", "/api/requests/*/items").hasRole("FAMILY")
                        .requestMatchers(HttpMethod.PUT, "/api/requests/*").hasRole("FAMILY")
                        .requestMatchers(HttpMethod.DELETE, "/api/requests/*", "/api/requests/*/items/*").hasRole("FAMILY")
                        .requestMatchers(HttpMethod.PUT, "/api/requests/*/review").hasRole("COORDINATOR")
                        .requestMatchers(HttpMethod.PUT, "/api/requests/*/assignment",
                                "/api/requests/*/completion").hasRole("VOLUNTEER")
                        .requestMatchers(HttpMethod.POST, "/api/catalog/items").hasRole("COORDINATOR")
                        .requestMatchers(HttpMethod.PUT, "/api/catalog/items/*").hasRole("COORDINATOR")
                        .requestMatchers(HttpMethod.DELETE, "/api/catalog/items/*").hasRole("COORDINATOR")
                        .anyRequest().authenticated())
                .httpBasic(basic -> basic.authenticationEntryPoint(basicEntryPoint))
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint(basicEntryPoint)
                        .accessDeniedHandler((request, response, failure) ->
                                problem(response, 403, "Дію заборонено")))
                .build();
    }

    @Bean
    @Order(2)
    SecurityFilterChain webSecurity(HttpSecurity http) throws Exception {
        return http.authorizeHttpRequests(auth -> auth
                        .dispatcherTypeMatchers(DispatcherType.ERROR, DispatcherType.FORWARD).permitAll()
                        .requestMatchers("/", "/login", "/css/**", "/actuator/health").permitAll()
                        .requestMatchers("/catalog/new", "/catalog/*/edit", "/catalog/*/delete").hasRole("COORDINATOR")
                        .requestMatchers("/requests/new").hasRole("FAMILY")
                        .anyRequest().authenticated())
                .formLogin(form -> form.loginPage("/login").defaultSuccessUrl("/dashboard"))
                .logout(logout -> logout.logoutSuccessUrl("/"))
                .build();
    }

    private void problem(HttpServletResponse response, int status, String title) throws IOException {
        response.setStatus(status);
        response.setContentType("application/problem+json");
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write("""
                {"type":"about:blank","title":"%s","status":%d}
                """.formatted(title, status));
    }
}
