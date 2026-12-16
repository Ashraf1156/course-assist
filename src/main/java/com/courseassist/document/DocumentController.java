package com.courseassist.document;

import com.courseassist.ingestion.IngestionResult;
import com.courseassist.ingestion.IngestionService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

/**
 * Upload and list the files of a course. Uploading is the only way knowledge enters the system.
 */
@RestController
@RequestMapping("/api/courses/{courseId}/documents")
public class DocumentController {

    private final IngestionService ingestionService;
    private final DocumentService documentService;

    public DocumentController(IngestionService ingestionService, DocumentService documentService) {
        this.ingestionService = ingestionService;
        this.documentService = documentService;
    }

    /**
     * Uploads one file (multipart/form-data).
     *
     * @param sourceType       optional: COURSE_DOCUMENT or LECTURE_TRANSCRIPT; decided by the extension when omitted
     * @param lectureNumber    optional: lecture number for transcripts, for example {@code 2.1}
     * @param lectureTitle     optional: lecture title for transcripts
     */
    @PostMapping(consumes = "multipart/form-data")
    public ResponseEntity<IngestionResult> upload(@PathVariable UUID courseId,
                                                  @RequestParam("file") MultipartFile file,
                                                  @RequestParam(value = "sourceType", required = false) SourceType sourceType,
                                                  @RequestParam(value = "lectureNumber", required = false) String lectureNumber,
                                                  @RequestParam(value = "lectureTitle", required = false) String lectureTitle)
            throws IOException {
        IngestionResult result = ingestionService.ingest(courseId, file.getOriginalFilename(), file.getBytes(),
                sourceType, lectureNumber, lectureTitle);
        return ResponseEntity.status(HttpStatus.CREATED).body(result);
    }

    @GetMapping
    public List<DocumentResponse> list(@PathVariable UUID courseId) {
        return documentService.listDocuments(courseId);
    }
}
