package com.courseassist.lecture;

import com.courseassist.course.Course;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Two files numbered 7.1 with different titles must become two lectures. */
class LectureServiceTest {

    @Test
    void sameNumberAndTitleReusesTheExistingLecture() {
        LectureRepository repository = mock(LectureRepository.class);
        Course course = mock(Course.class);
        UUID courseId = UUID.randomUUID();
        when(course.getId()).thenReturn(courseId);
        Lecture existing = new Lecture(course, "7.1", "What is responsible AI");
        when(repository.findByCourseIdAndLectureNumberAndTitle(courseId, "7.1", "What is responsible AI"))
                .thenReturn(Optional.of(existing));

        Lecture result = new LectureService(repository).findOrCreate(course, "7.1", "What is responsible AI");

        assertThat(result).isSameAs(existing);
        verify(repository, never()).save(any());
    }

    @Test
    void sameNumberWithDifferentTitleCreatesANewLecture() {
        LectureRepository repository = mock(LectureRepository.class);
        Course course = mock(Course.class);
        UUID courseId = UUID.randomUUID();
        when(course.getId()).thenReturn(courseId);
        when(repository.findByCourseIdAndLectureNumberAndTitle(courseId, "7.1", "What is secure AI"))
                .thenReturn(Optional.empty());
        when(repository.save(any(Lecture.class))).thenAnswer(inv -> inv.getArgument(0));

        Lecture result = new LectureService(repository).findOrCreate(course, "7.1", "What is secure AI");

        assertThat(result.getTitle()).isEqualTo("What is secure AI");
        assertThat(result.getLectureNumber()).isEqualTo("7.1");
    }
}
