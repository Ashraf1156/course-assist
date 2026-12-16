package com.courseassist.document;

import com.courseassist.course.CourseService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/** Read-side operations on uploaded documents. Uploading itself lives in the ingestion package. */
@Service
public class DocumentService {

    private final CourseService courseService;
    private final CourseDocumentRepository documentRepository;

    public DocumentService(CourseService courseService, CourseDocumentRepository documentRepository) {
        this.courseService = courseService;
        this.documentRepository = documentRepository;
    }

    @Transactional(readOnly = true)
    public List<DocumentResponse> listDocuments(UUID courseId) {
        courseService.getCourse(courseId); // 404 when the course does not exist
        return documentRepository.findByCourseIdOrderByUploadedAtDesc(courseId).stream()
                .map(DocumentResponse::from)
                .toList();
    }
}
