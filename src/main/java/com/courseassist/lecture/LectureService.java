package com.courseassist.lecture;

import com.courseassist.course.Course;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * Creates lectures on demand: the first transcript with lecture number "2.1" creates the lecture,
 * later transcripts with the same number reuse it.
 */
@Service
public class LectureService {

    private final LectureRepository lectureRepository;

    public LectureService(LectureRepository lectureRepository) {
        this.lectureRepository = lectureRepository;
    }

    @Transactional
    public Lecture findOrCreate(Course course, String lectureNumber, String title) {
        return lectureRepository.findByCourseIdAndLectureNumber(course.getId(), lectureNumber)
                .orElseGet(() -> lectureRepository.save(new Lecture(course, lectureNumber, title)));
    }

    @Transactional(readOnly = true)
    public List<Lecture> listLectures(UUID courseId) {
        return lectureRepository.findByCourseIdOrderByLectureNumberAsc(courseId);
    }
}
