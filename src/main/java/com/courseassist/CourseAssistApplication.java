package com.courseassist;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Entry point of the CourseAssist AI backend.
 *
 * <p>{@code @SpringBootApplication} enables component scanning for everything under
 * {@code com.courseassist} and turns on Spring Boot auto-configuration (web server,
 * JPA, Flyway, Spring AI Ollama and pgvector).
 */
@SpringBootApplication
@ConfigurationPropertiesScan // registers records such as CourseAssistProperties
public class CourseAssistApplication {

    public static void main(String[] args) {
        SpringApplication.run(CourseAssistApplication.class, args);
    }
}
