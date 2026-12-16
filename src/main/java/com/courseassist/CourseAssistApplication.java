package com.courseassist;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

import java.util.TimeZone;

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
        // The PostgreSQL JDBC driver sends the JVM time zone to the server on connect.
        // Some local zone names (for example "Asia/Calcutta") are rejected by the server,
        // so the JVM always runs in UTC and the database stores timestamps in UTC.
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        SpringApplication.run(CourseAssistApplication.class, args);
    }
}
