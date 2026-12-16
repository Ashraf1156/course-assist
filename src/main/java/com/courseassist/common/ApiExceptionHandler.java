package com.courseassist.common;

import com.courseassist.course.CourseNotFoundException;
import com.courseassist.course.DuplicateCourseException;
import com.courseassist.ingestion.IngestionExceptions;
import com.courseassist.ingestion.parse.DocumentReadException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.ResourceAccessException;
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
        return problem(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(DuplicateCourseException.class)
    ProblemDetail handleDuplicateCourse(DuplicateCourseException ex) {
        return problem(HttpStatus.CONFLICT, ex.getMessage());
    }

    @ExceptionHandler(IngestionExceptions.DuplicateDocument.class)
    ProblemDetail handleDuplicateDocument(IngestionExceptions.DuplicateDocument ex) {
        return problem(HttpStatus.CONFLICT, ex.getMessage());
    }

    @ExceptionHandler({IngestionExceptions.UnsupportedFormat.class, IngestionExceptions.UploadRejected.class})
    ProblemDetail handleRejectedUpload(RuntimeException ex) {
        return problem(HttpStatus.BAD_REQUEST, ex.getMessage());
    }

    /** The file has the right extension but its content cannot be read (corrupt PDF, broken DOCX ...). */
    @ExceptionHandler(DocumentReadException.class)
    ProblemDetail handleUnreadableDocument(DocumentReadException ex) {
        return problem(HttpStatus.UNPROCESSABLE_CONTENT, ex.getMessage());
    }

    /** Ollama (or the database) cannot be reached: the request is fine, the service is not available right now. */
    @ExceptionHandler(ResourceAccessException.class)
    ProblemDetail handleUnreachableService(ResourceAccessException ex) {
        return problem(HttpStatus.SERVICE_UNAVAILABLE,
                "A required service is not reachable. Check that Ollama and PostgreSQL are running. (" + ex.getMessage() + ")");
    }

    private static ProblemDetail problem(HttpStatus status, String detail) {
        return ProblemDetail.forStatusAndDetail(status, detail);
    }
}
