package com.courseassist.lecture;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Lists the lectures of a course, in lecture-number order. */
@RestController
@RequestMapping("/api/courses/{courseId}/lectures")
public class LectureController {

    /** Lecture as shown to students: number and title, without the internal course reference. */
    public record LectureResponse(UUID id, String lectureNumber, String title) {
    }

    private final LectureService lectureService;

    public LectureController(LectureService lectureService) {
        this.lectureService = lectureService;
    }

    @GetMapping
    public List<LectureResponse> list(@PathVariable UUID courseId) {
        return lectureService.listLectures(courseId).stream()
                .map(lecture -> new LectureResponse(lecture.getId(), lecture.getLectureNumber(), lecture.getTitle()))
                .toList();
    }
}
