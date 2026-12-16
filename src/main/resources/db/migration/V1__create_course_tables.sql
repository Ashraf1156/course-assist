-- V1: relational tables for courses, lectures and the documents that were ingested.
-- The vector embeddings live in the Spring AI table "vector_store" (created by Spring AI, see application.yml).

CREATE TABLE courses (
    id          UUID PRIMARY KEY,
    name        VARCHAR(200) NOT NULL,
    code        VARCHAR(50),
    description VARCHAR(2000),
    created_at  TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uk_courses_name UNIQUE (name)
);

-- A lecture groups one transcript (for example "2.1 What is artificial intelligence").
CREATE TABLE lectures (
    id             UUID PRIMARY KEY,
    course_id      UUID         NOT NULL REFERENCES courses (id) ON DELETE CASCADE,
    lecture_number VARCHAR(20)  NOT NULL,
    title          VARCHAR(300) NOT NULL,
    CONSTRAINT uk_lectures_course_number UNIQUE (course_id, lecture_number)
);

-- One row per uploaded file (course document or lecture transcript).
CREATE TABLE course_documents (
    id             UUID PRIMARY KEY,
    course_id      UUID         NOT NULL REFERENCES courses (id) ON DELETE CASCADE,
    lecture_id     UUID REFERENCES lectures (id) ON DELETE SET NULL,
    file_name      VARCHAR(300) NOT NULL,
    source_type    VARCHAR(30)  NOT NULL,
    file_format    VARCHAR(10)  NOT NULL,
    content_sha256 CHAR(64)     NOT NULL,
    chunk_count    INTEGER      NOT NULL DEFAULT 0,
    uploaded_at    TIMESTAMPTZ  NOT NULL,
    -- the same file cannot be ingested twice into the same course
    CONSTRAINT uk_documents_course_hash UNIQUE (course_id, content_sha256)
);

CREATE INDEX idx_lectures_course ON lectures (course_id);
CREATE INDEX idx_documents_course ON course_documents (course_id);
