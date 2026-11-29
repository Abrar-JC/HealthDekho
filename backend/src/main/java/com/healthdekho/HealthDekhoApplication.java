package com.healthdekho;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Entry point of the backend. Run this class (or "mvnw spring-boot:run")
 * to start the REST API on http://localhost:8080.
 */
@SpringBootApplication
public class HealthDekhoApplication {

    public static void main(String[] args) {
        SpringApplication.run(HealthDekhoApplication.class, args);
    }
}
