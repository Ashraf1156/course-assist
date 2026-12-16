package com.courseassist.document;

import com.courseassist.course.Course;
import com.courseassist.lecture.Lecture;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * Record of one uploaded file. The text of the file is not stored here: it is stored as chunks with
 * embeddings in the vector store. This row lets the API list documents and prevents duplicates.
 */
@Entity
@Table(name = "course_documents")
public class CourseDocument {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "course_id", nullable = false)
    private Course course;

    /** Set only for lecture transcripts. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "lecture_id")
    private Lecture lecture;

    @Column(name = "file_name", nullable = false, length = 300)
    private String fileName;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_type", nullable = false, length = 30)
    private SourceType sourceType;

    @Enumerated(EnumType.STRING)
    @Column(name = "file_format", nullable = false, length = 10)
    private DocumentFormat fileFormat;

    @Column(name = "content_sha256", nullable = false, length = 64)
    private String contentSha256;

    @Column(name = "chunk_count", nullable = false)
    private int chunkCount;

    @Column(name = "uploaded_at", nullable = false)
    private Instant uploadedAt;

    /** Required by JPA. */
    protected CourseDocument() {
    }

    public CourseDocument(Course course, Lecture lecture, String fileName, SourceType sourceType,
                          DocumentFormat fileFormat, String contentSha256, int chunkCount) {
        this.course = course;
        this.lecture = lecture;
        this.fileName = fileName;
        this.sourceType = sourceType;
        this.fileFormat = fileFormat;
        this.contentSha256 = contentSha256;
        this.chunkCount = chunkCount;
        this.uploadedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public Course getCourse() {
        return course;
    }

    public Lecture getLecture() {
        return lecture;
    }

    public String getFileName() {
        return fileName;
    }

    public SourceType getSourceType() {
        return sourceType;
    }

    public DocumentFormat getFileFormat() {
        return fileFormat;
    }

    public String getContentSha256() {
        return contentSha256;
    }

    public int getChunkCount() {
        return chunkCount;
    }

    public Instant getUploadedAt() {
        return uploadedAt;
    }
}
