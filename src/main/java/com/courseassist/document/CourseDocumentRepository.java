package com.courseassist.document;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

/** Spring Data JPA repository for uploaded-file records. */
public interface CourseDocumentRepository extends JpaRepository<CourseDocument, UUID> {

    boolean existsByCourseIdAndContentSha256(UUID courseId, String contentSha256);

    List<CourseDocument> findByCourseIdOrderByUploadedAtDesc(UUID courseId);
}
