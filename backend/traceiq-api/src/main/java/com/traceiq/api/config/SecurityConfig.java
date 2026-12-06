package com.traceiq.api.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import com.traceiq.api.security.JwtAuthenticationFilter;

import jakarta.servlet.http.HttpServletResponse;

@Configuration
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    public SecurityConfig(JwtAuthenticationFilter jwtAuthenticationFilter) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
public SecurityFilterChain securityFilterChain(HttpSecurity http)
        throws Exception {

    http
        .csrf(csrf -> csrf.disable())

        .sessionManagement(session ->
            session.sessionCreationPolicy(
                SessionCreationPolicy.STATELESS
            )
        )

        .authorizeHttpRequests(auth -> auth
        .requestMatchers(
                "/api/v1/users/register",
                "/api/v1/users/login",
                "/swagger-ui/**",
                "/v3/api-docs/**",
                "/diagnostics.html",
                "/investigations.html",
                "/swagger-ui.html"
        )
        .permitAll()
        .requestMatchers(HttpMethod.DELETE, "/api/v1/users/**")
        .hasRole("ADMIN")
        .anyRequest()
        .authenticated()
)

        .exceptionHandling(exception -> exception

            .authenticationEntryPoint(
                (request, response, authException) -> {

                    response.setStatus(
                        HttpServletResponse.SC_UNAUTHORIZED
                    );

                    response.setContentType(
                        "application/json"
                    );

                    response.getWriter().write(
                        "{\"error\":\"Unauthorized\",\"message\":\"Authentication is required\"}"
                    );
                }
            )

            .accessDeniedHandler(
                (request, response, accessDeniedException) -> {

                    response.setStatus(
                        HttpServletResponse.SC_FORBIDDEN
                    );

                    response.setContentType(
                        "application/json"
                    );

                    response.getWriter().write(
                        "{\"error\":\"Forbidden\",\"message\":\"You do not have permission to access this resource\"}"
                    );
                }
            )
        )

        .addFilterBefore(
            jwtAuthenticationFilter,
            UsernamePasswordAuthenticationFilter.class
        );

    return http.build();
}
}
