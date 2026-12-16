package com.courseassist.ingestion;

/**
 * Names of the metadata keys stored with every chunk in the vector store.
 *
 * <p>Keeping the names in one place means the ingestion code (which writes them) and the retrieval code
 * (which filters on them and reads them back) can never drift apart.
 */
public final class ChunkMetadata {

    public static final String COURSE_ID = "courseId";
    public static final String DOCUMENT_ID = "documentId";
    public static final String DOCUMENT_NAME = "documentName";
    public static final String SOURCE_TYPE = "sourceType";
    public static final String FILE_FORMAT = "fileFormat";
    public static final String HEADING = "heading";
    public static final String PAGE_NUMBER = "pageNumber";
    public static final String LECTURE_ID = "lectureId";
    public static final String LECTURE_NUMBER = "lectureNumber";
    public static final String LECTURE_TITLE = "lectureTitle";
    public static final String START_SECONDS = "startSeconds";
    public static final String END_SECONDS = "endSeconds";
    public static final String TIMESTAMP = "timestamp";
    public static final String CHUNK_INDEX = "chunkIndex";

    private ChunkMetadata() {
    }
}
