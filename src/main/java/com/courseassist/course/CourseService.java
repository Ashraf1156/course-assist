package com.courseassist.course;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Business logic for courses. Controllers call this service; the service calls the repository.
 */
@Service
public class CourseService {

    private final CourseRepository courseRepository;

    public CourseService(CourseRepository courseRepository) {
        this.courseRepository = courseRepository;
    }

    @Transactional
    public Course createCourse(String name, String code, String description) {
        String cleanName = name.trim();
        if (courseRepository.existsByNameIgnoreCase(cleanName)) {
            throw new DuplicateCourseException(cleanName);
        }
        return courseRepository.save(new Course(cleanName, blankToNull(code), blankToNull(description)));
    }

    @Transactional(readOnly = true)
    public List<Course> listCourses() {
        return courseRepository.findAll(Sort.by("name"));
    }

    @Transactional(readOnly = true)
    public Optional<Course> findByName(String name) {
        return courseRepository.findByNameIgnoreCase(name);
    }

    @Transactional(readOnly = true)
    public Course getCourse(UUID courseId) {
        return courseRepository.findById(courseId).orElseThrow(() -> new CourseNotFoundException(courseId));
    }

    private static String blankToNull(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }
}
