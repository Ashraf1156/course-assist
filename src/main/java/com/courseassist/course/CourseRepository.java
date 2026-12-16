package com.courseassist.course;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

/** Spring Data JPA repository for courses. */
public interface CourseRepository extends JpaRepository<Course, UUID> {

    boolean existsByNameIgnoreCase(String name);

    Optional<Course> findByNameIgnoreCase(String name);
}
