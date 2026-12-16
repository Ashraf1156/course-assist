package com.courseassist.course;

import java.util.UUID;

/** Thrown when a course id does not exist. Mapped to HTTP 404 by the global exception handler. */
public class CourseNotFoundException extends RuntimeException {

    public CourseNotFoundException(UUID courseId) {
        super("Course not found: " + courseId);
    }
}
