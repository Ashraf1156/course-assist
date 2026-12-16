package com.courseassist.course;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.UUID;

/**
 * Request and response records for the course API. Records are immutable and short, which keeps
 * the JSON contract easy to read.
 */
public final class CourseDtos {

    private CourseDtos() {
    }

    /** Body of {@code POST /api/courses}. Bean validation runs before the controller method. */
    public record CreateCourseRequest(
            @NotBlank @Size(max = 200) String name,
            @Size(max = 50) String code,
            @Size(max = 2000) String description) {
    }

    /** Body returned for one course. */
    public record CourseResponse(UUID id, String name, String code, String description, Instant createdAt) {

        public static CourseResponse from(Course course) {
            return new CourseResponse(course.getId(), course.getName(), course.getCode(),
                    course.getDescription(), course.getCreatedAt());
        }
    }
}
