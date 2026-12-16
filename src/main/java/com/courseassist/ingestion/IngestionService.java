package com.courseassist.ingestion;

import com.courseassist.config.CourseAssistProperties;
import com.courseassist.course.Course;
import com.courseassist.course.CourseService;
import com.courseassist.document.CourseDocument;
import com.courseassist.document.CourseDocumentRepository;
import com.courseassist.document.DocumentFormat;
import com.courseassist.document.SourceType;
import com.courseassist.ingestion.chunk.Chunk;
import com.courseassist.ingestion.chunk.TextChunker;
import com.courseassist.ingestion.chunk.TranscriptChunker;
import com.courseassist.ingestion.parse.CourseDocumentParser;
import com.courseassist.ingestion.parse.DocxDocumentParser;
import com.courseassist.ingestion.parse.PdfDocumentParser;
import com.courseassist.ingestion.parse.PlainTextDocumentParser;
import com.courseassist.ingestion.parse.PlainTextTranscriptParser;
import com.courseassist.ingestion.parse.SubtitleTranscriptParser;
import com.courseassist.ingestion.parse.TimeCodes;
import com.courseassist.ingestion.parse.TranscriptCue;
import com.courseassist.ingestion.parse.TranscriptParser;
import com.courseassist.lecture.Lecture;
import com.courseassist.lecture.LectureService;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The ingestion pipeline: a file goes in, searchable chunks come out.
 *
 * <pre>
 *   upload -> checksum (duplicate check) -> parse -> chunk -> metadata -> embed + store (VectorStore)
 *          -> record the document in PostgreSQL
 * </pre>
 *
 * <p>The whole method is one transaction. If embedding or storing the chunks fails, the document
 * record is rolled back too, so the database never says a file was ingested when it was not.
 */
@Service
public class IngestionService {

    private final CourseService courseService;
    private final LectureService lectureService;
    private final CourseDocumentRepository documentRepository;
    private final VectorStore vectorStore;
    private final TextChunker textChunker;
    private final TranscriptChunker transcriptChunker;
    private final PdfDocumentParser pdfParser;
    private final DocxDocumentParser docxParser;
    private final PlainTextDocumentParser plainTextParser;
    private final SubtitleTranscriptParser subtitleParser;
    private final PlainTextTranscriptParser plainTranscriptParser;
    private final CourseAssistProperties properties;

    public IngestionService(CourseService courseService,
                            LectureService lectureService,
                            CourseDocumentRepository documentRepository,
                            VectorStore vectorStore,
                            TextChunker textChunker,
                            TranscriptChunker transcriptChunker,
                            PdfDocumentParser pdfParser,
                            DocxDocumentParser docxParser,
                            PlainTextDocumentParser plainTextParser,
                            SubtitleTranscriptParser subtitleParser,
                            PlainTextTranscriptParser plainTranscriptParser,
                            CourseAssistProperties properties) {
        this.courseService = courseService;
        this.lectureService = lectureService;
        this.documentRepository = documentRepository;
        this.vectorStore = vectorStore;
        this.textChunker = textChunker;
        this.transcriptChunker = transcriptChunker;
        this.pdfParser = pdfParser;
        this.docxParser = docxParser;
        this.plainTextParser = plainTextParser;
        this.subtitleParser = subtitleParser;
        this.plainTranscriptParser = plainTranscriptParser;
        this.properties = properties;
    }

    /**
     * Ingests one file into a course.
     *
     * @param requestedSource        what the file is ("course document" or "lecture transcript"); when
     *                               {@code null} it is decided from the file extension
     * @param requestedLectureNumber lecture number for transcripts; when {@code null} it is read from the file name
     * @param requestedLectureTitle  lecture title for transcripts; when {@code null} it is read from the file name
     */
    @Transactional
    public IngestionResult ingest(UUID courseId, String fileName, byte[] content,
                                  SourceType requestedSource, String requestedLectureNumber,
                                  String requestedLectureTitle) {
        DocumentFormat format = DocumentFormat.fromFileName(fileName)
                .orElseThrow(() -> new IngestionExceptions.UnsupportedFormat(
                        "Unsupported file type for '" + fileName + "'. Supported: PDF, DOCX, TXT, MD, VTT, SRT"));
        SourceType sourceType = resolveSourceType(format, requestedSource);
        if (content.length == 0) {
            throw new IngestionExceptions.UploadRejected("The file '" + fileName + "' is empty");
        }

        Course course = courseService.getCourse(courseId);
        String checksum = sha256(content);
        if (documentRepository.existsByCourseIdAndContentSha256(courseId, checksum)) {
            throw new IngestionExceptions.DuplicateDocument(fileName);
        }

        Lecture lecture = null;
        List<Chunk> chunks;
        if (sourceType == SourceType.LECTURE_TRANSCRIPT) {
            LectureNaming.Inferred inferred = LectureNaming.infer(fileName);
            String number = firstNonBlank(requestedLectureNumber, inferred.lectureNumber());
            String title = firstNonBlank(requestedLectureTitle, inferred.title(), fileName);
            if (number == null) {
                throw new IngestionExceptions.UploadRejected("Transcript '" + fileName
                        + "' needs a lectureNumber: it could not be read from the file name");
            }
            lecture = lectureService.findOrCreate(course, number, title);
            chunks = chunkTranscript(format, content, fileName);
        } else {
            chunks = chunkDocument(format, content, fileName);
        }
        if (chunks.isEmpty()) {
            throw new IngestionExceptions.UploadRejected("No readable text was found in '" + fileName + "'");
        }

        // 1) save the record first so the database id exists and can be written into every chunk
        CourseDocument document = documentRepository.save(new CourseDocument(
                course, lecture, fileName, sourceType, format, checksum, chunks.size()));

        // 2) embed and store the chunks (Spring AI calls Ollama for the embeddings)
        List<Document> documents = toSpringDocuments(course, document, lecture, chunks);
        vectorStore.add(documents);

        return new IngestionResult(document.getId(), fileName, sourceType, format,
                lecture == null ? null : lecture.getLectureNumber(), chunks.size());
    }

    /** Decides the source type: the user's choice wins, otherwise the extension decides. */
    static SourceType resolveSourceType(DocumentFormat format, SourceType requested) {
        return switch (format) {
            case VTT, SRT -> {
                if (requested == SourceType.COURSE_DOCUMENT) {
                    throw new IngestionExceptions.UnsupportedFormat(format + " files can only be lecture transcripts");
                }
                yield SourceType.LECTURE_TRANSCRIPT;
            }
            case PDF, DOCX -> {
                if (requested == SourceType.LECTURE_TRANSCRIPT) {
                    throw new IngestionExceptions.UnsupportedFormat(format + " files can only be course documents");
                }
                yield SourceType.COURSE_DOCUMENT;
            }
            case TXT, MD -> requested != null ? requested : SourceType.COURSE_DOCUMENT;
        };
    }

    private List<Chunk> chunkDocument(DocumentFormat format, byte[] content, String fileName) {
        CourseDocumentParser parser = switch (format) {
            case PDF -> pdfParser;
            case DOCX -> docxParser;
            default -> plainTextParser;
        };
        var sections = parser.parse(content, fileName);
        return textChunker.chunk(sections, properties.chunking().maxChars(), properties.chunking().overlapChars());
    }

    private List<Chunk> chunkTranscript(DocumentFormat format, byte[] content, String fileName) {
        TranscriptParser parser = format.hasTimestamps() ? subtitleParser : plainTranscriptParser;
        List<TranscriptCue> cues = parser.parse(content);
        return transcriptChunker.chunk(cues, properties.chunking().transcriptTargetChars());
    }

    /** Converts chunks to Spring AI {@link Document}s with the metadata the retrieval step needs. */
    private static List<Document> toSpringDocuments(Course course, CourseDocument document,
                                                    Lecture lecture, List<Chunk> chunks) {
        List<Document> result = new ArrayList<>(chunks.size());
        for (int index = 0; index < chunks.size(); index++) {
            Chunk chunk = chunks.get(index);
            Map<String, Object> metadata = new HashMap<>();
            metadata.put(ChunkMetadata.COURSE_ID, course.getId().toString());
            metadata.put(ChunkMetadata.DOCUMENT_ID, document.getId().toString());
            metadata.put(ChunkMetadata.DOCUMENT_NAME, document.getFileName());
            metadata.put(ChunkMetadata.SOURCE_TYPE, document.getSourceType().name());
            metadata.put(ChunkMetadata.FILE_FORMAT, document.getFileFormat().name());
            metadata.put(ChunkMetadata.CHUNK_INDEX, index);
            putIfPresent(metadata, ChunkMetadata.HEADING, chunk.heading());
            putIfPresent(metadata, ChunkMetadata.PAGE_NUMBER, chunk.pageNumber());
            if (lecture != null) {
                metadata.put(ChunkMetadata.LECTURE_ID, lecture.getId().toString());
                metadata.put(ChunkMetadata.LECTURE_NUMBER, lecture.getLectureNumber());
                metadata.put(ChunkMetadata.LECTURE_TITLE, lecture.getTitle());
            }
            if (chunk.start() != null) {
                metadata.put(ChunkMetadata.START_SECONDS, seconds(chunk.start()));
                metadata.put(ChunkMetadata.TIMESTAMP, TimeCodes.format(chunk.start()));
            }
            if (chunk.end() != null) {
                metadata.put(ChunkMetadata.END_SECONDS, seconds(chunk.end()));
            }
            result.add(new Document(chunk.text(), metadata));
        }
        return result;
    }

    private static void putIfPresent(Map<String, Object> metadata, String key, Object value) {
        if (value != null) {
            metadata.put(key, value);
        }
    }

    private static double seconds(Duration duration) {
        return duration.toMillis() / 1000.0;
    }

    static String sha256(byte[] content) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is not available on this JVM", ex);
        }
    }

    private static String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value.strip();
            }
        }
        return null;
    }
}
