package com.courseassist.course;

import com.courseassist.course.CourseDtos.CourseResponse;
import com.courseassist.course.CourseDtos.CreateCourseRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.util.List;
import java.util.UUID;

/**
 * REST endpoints for courses. A course is the boundary of every search in the application.
 */
@RestController
@RequestMapping("/api/courses")
public class CourseController {

    private final CourseService courseService;

    public CourseController(CourseService courseService) {
        this.courseService = courseService;
    }

    @PostMapping
    public ResponseEntity<CourseResponse> create(@Valid @RequestBody CreateCourseRequest request) {
        Course course = courseService.createCourse(request.name(), request.code(), request.description());
        var location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(course.getId()).toUri();
        return ResponseEntity.created(location).body(CourseResponse.from(course));
    }

    @GetMapping
    public List<CourseResponse> list() {
        return courseService.listCourses().stream().map(CourseResponse::from).toList();
    }

    @GetMapping("/{courseId}")
    public CourseResponse get(@PathVariable UUID courseId) {
        return CourseResponse.from(courseService.getCourse(courseId));
    }
}
