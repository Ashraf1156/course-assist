package com.courseassist.lecture;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Spring Data JPA repository: the implementation is generated at start-up from the method names. */
public interface LectureRepository extends JpaRepository<Lecture, UUID> {

    List<Lecture> findByCourseIdOrderByLectureNumberAsc(UUID courseId);

    Optional<Lecture> findByCourseIdAndLectureNumberAndTitle(UUID courseId, String lectureNumber, String title);
}
