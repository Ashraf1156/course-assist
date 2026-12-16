package com.courseassist.lecture;

import com.courseassist.course.Course;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.util.UUID;

/**
 * A lecture of a course, identified by its lecture number (for example "2.1").
 * Transcript chunks point to a lecture so that answers can name the lecture and its number.
 */
@Entity
@Table(name = "lectures")
public class Lecture {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "course_id", nullable = false)
    private Course course;

    @Column(name = "lecture_number", nullable = false, length = 20)
    private String lectureNumber;

    @Column(nullable = false, length = 300)
    private String title;

    /** Required by JPA. */
    protected Lecture() {
    }

    public Lecture(Course course, String lectureNumber, String title) {
        this.course = course;
        this.lectureNumber = lectureNumber;
        this.title = title;
    }

    public UUID getId() {
        return id;
    }

    public Course getCourse() {
        return course;
    }

    public String getLectureNumber() {
        return lectureNumber;
    }

    public String getTitle() {
        return title;
    }

    /** Lets the title be corrected later, for example after re-uploading a transcript. */
    public void rename(String newTitle) {
        this.title = newTitle;
    }
}
