package com.healthdekho;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;

/**
 * Entry point of the backend. Run this class (or "mvnw spring-boot:run")
 * to start the REST API on http://localhost:8080.
 *
 * UserDetailsServiceAutoConfiguration is excluded because we check the login ourselves
 * (AuthService); otherwise Spring Boot would create an unused default user and print its password.
 */
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class HealthDekhoApplication {

    public static void main(String[] args) {
        SpringApplication.run(HealthDekhoApplication.class, args);
    }
}
