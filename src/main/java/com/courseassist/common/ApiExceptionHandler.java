package com.courseassist.common;

import com.courseassist.course.CourseNotFoundException;
import com.courseassist.course.DuplicateCourseException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Central place that turns exceptions into HTTP responses.
 *
 * <p>Responses use Spring's {@link ProblemDetail} (RFC 9457 "problem details" JSON), so every error
 * has the same shape: {@code status}, {@code title}, {@code detail}.
 * Extending {@link ResponseEntityExceptionHandler} also handles Spring MVC's own errors,
 * such as failed bean validation.
 */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler(CourseNotFoundException.class)
    ProblemDetail handleCourseNotFound(CourseNotFoundException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(DuplicateCourseException.class)
    ProblemDetail handleDuplicateCourse(DuplicateCourseException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
    }
}
