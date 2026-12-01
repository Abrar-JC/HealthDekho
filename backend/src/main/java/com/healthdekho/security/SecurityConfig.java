package com.healthdekho.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.Arrays;
import java.util.List;

/**
 * Spring Security setup:
 *  - No sessions: every request must carry a JWT (stateless).
 *  - CSRF is off because we do not use cookies (JWT is sent in a header).
 *  - Which URLs need which role (see authorizeHttpRequests below).
 */
@Configuration
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, JwtService jwtService) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .cors(Customizer.withDefaults())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // Public URLs
                        .requestMatchers("/api/auth/login").permitAll()
                        .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
                        // Elastic Beanstalk health check. Only "health" is exposed, without details (see application.yml).
                        .requestMatchers(HttpMethod.GET, "/actuator/health").permitAll()
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        // Spring forwards errors (e.g. 403) to /error; it must be public or every error becomes 401
                        .requestMatchers("/error").permitAll()

                        // Customer-only features (admin has no policies of their own)
                        .requestMatchers("/api/products/**", "/api/recommendations/**").hasRole("CUSTOMER")
                        .requestMatchers("/api/policies/my", "/api/policies/preview").hasRole("CUSTOMER")
                        .requestMatchers(HttpMethod.POST, "/api/policies").hasRole("CUSTOMER")
                        .requestMatchers("/api/customers/me").hasRole("CUSTOMER")

                        // Everything else (search, policy details, payments): any logged-in user.
                        // The service layer checks that a customer only touches their OWN policies.
                        .anyRequest().authenticated())
                // No/invalid token -> 401 instead of a login page redirect
                .exceptionHandling(ex -> ex.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                // Our JWT filter runs before Spring's default username/password filter
                .addFilterBefore(new JwtAuthFilter(jwtService), UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    /** CORS: allows the React app (a different origin/port) to call this API from the browser. */
    @Bean
    public CorsConfigurationSource corsConfigurationSource(@Value("${app.cors.allowed-origins}") String allowedOrigins) {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(Arrays.stream(allowedOrigins.split(",")).map(String::trim).toList());
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type"));

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}
