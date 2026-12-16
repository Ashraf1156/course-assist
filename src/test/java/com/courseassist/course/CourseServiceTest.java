package com.courseassist.course;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit test: the repository is replaced by a Mockito mock, so no database is needed.
 */
@ExtendWith(MockitoExtension.class)
class CourseServiceTest {

    @Mock
    private CourseRepository courseRepository;

    @InjectMocks
    private CourseService courseService;

    @Test
    void createCourseTrimsValuesAndStoresBlankCodeAsNull() {
        when(courseRepository.existsByNameIgnoreCase("AI-901")).thenReturn(false);
        when(courseRepository.save(any(Course.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Course saved = courseService.createCourse("  AI-901  ", "   ", null);

        ArgumentCaptor<Course> captor = ArgumentCaptor.forClass(Course.class);
        verify(courseRepository).save(captor.capture());
        assertThat(captor.getValue().getName()).isEqualTo("AI-901");
        assertThat(captor.getValue().getCode()).isNull();
        assertThat(saved.getCreatedAt()).isNotNull();
    }

    @Test
    void createCourseRejectsDuplicateNamesWithoutSaving() {
        when(courseRepository.existsByNameIgnoreCase("AI-901")).thenReturn(true);

        assertThatThrownBy(() -> courseService.createCourse("AI-901", null, null))
                .isInstanceOf(DuplicateCourseException.class);
        verify(courseRepository, never()).save(any());
    }

    @Test
    void getCourseThrowsWhenMissing() {
        UUID missing = UUID.randomUUID();
        when(courseRepository.findById(missing)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> courseService.getCourse(missing))
                .isInstanceOf(CourseNotFoundException.class);
    }
}
