package com.courseassist.lecture;

import com.courseassist.course.Course;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * Creates lectures on demand. A lecture is identified by its number and title: the first transcript
 * with number "2.1" and title "What is AI" creates the lecture, and later uploads of the same lecture reuse it.
 * A different title with the same number is a different lecture.
 */
@Service
public class LectureService {

    private final LectureRepository lectureRepository;

    public LectureService(LectureRepository lectureRepository) {
        this.lectureRepository = lectureRepository;
    }

    @Transactional
    public Lecture findOrCreate(Course course, String lectureNumber, String title) {
        return lectureRepository.findByCourseIdAndLectureNumberAndTitle(course.getId(), lectureNumber, title)
                .orElseGet(() -> lectureRepository.save(new Lecture(course, lectureNumber, title)));
    }

    @Transactional(readOnly = true)
    public List<Lecture> listLectures(UUID courseId) {
        return lectureRepository.findByCourseIdOrderByLectureNumberAsc(courseId);
    }
}
