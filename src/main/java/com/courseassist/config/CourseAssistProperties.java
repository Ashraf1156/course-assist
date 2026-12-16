package com.courseassist.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Typed view of the {@code courseassist.*} section of application.yml.
 *
 * <p>{@code @ConfigurationProperties} binds the YAML values to this record by name and checks their
 * types at start-up, so a typo fails fast instead of at runtime.
 */
@ConfigurationProperties(prefix = "courseassist")
public record CourseAssistProperties(Retrieval retrieval, Chunking chunking, Import importer) {

    public record Retrieval(int topK, double similarityThreshold) {
    }

    public record Chunking(int maxChars, int overlapChars, int transcriptTargetChars) {
    }

    public record Import(String path, String courseName) {
    }
}
