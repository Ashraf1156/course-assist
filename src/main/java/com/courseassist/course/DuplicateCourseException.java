package com.courseassist.course;

/** Thrown when a course with the same name already exists. Mapped to HTTP 409. */
public class DuplicateCourseException extends RuntimeException {

    public DuplicateCourseException(String name) {
        super("A course named '" + name + "' already exists");
    }
}
