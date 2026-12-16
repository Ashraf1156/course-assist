# CourseAssist AI – Explanation of the Project

CourseAssist AI is a study assistant for **one course at a time**. A teacher or student uploads the
course documents (PDF, DOCX, TXT, MD) and the lecture transcripts (VTT, SRT, TXT, MD). A student then asks
questions. The answer is built **only from those uploaded files**, and every answer lists its sources:
the lecture number, the lecture title, the timestamp and the transcript file for videos, or the document
name, the section and the page for documents.

Build steps, one per Git commit, are described in [FLOW.md](FLOW.md).

---

## 1. What the student can ask

| # | Feature | Example question | How it is answered |
|---|---|---|---|
| 1 | Concept explanation | "What is a token?" | Model explains, using only the retrieved excerpts |
| 2 | Find the lecture | "In which lecture is attention explained?" | Built from metadata: lecture number, title, timestamp |
| 3 | Locate by timestamp | "At what timestamp is embedding defined?" | Built from metadata: exact start time from the VTT/SRT |
| 4 | Summarise a topic | "Summarize transformers from the course" | Model summary of the retrieved excerpts, with labels |
| 5 | Compare concepts | "Compare supervised and unsupervised learning" | Each side searched, model compares, with labels |
| 6 | Find documents | "Which document covers responsible AI?" | Built from metadata: document name, section, page |

Two rules apply to every answer:
* **No outside knowledge.** If nothing in the course matches, the student gets
  *"The uploaded course materials do not contain information about this question."* The model is not called.
* **No invented references.** Lecture numbers, titles, timestamps and file names come from the stored metadata,
  never from the model's imagination.

---

## 2. Technology stack and why each piece is used

| Technology | Version | Why it is used |
|---|---|---|
| **Java 21** | LTS | Records, pattern matching in `switch`, text blocks; long-term support |
| **Spring Boot** | 4.1.3 | Auto-configuration, embedded Tomcat, the standard way to build Spring services |
| **Spring Web MVC** | (Boot) | REST controllers, `ProblemDetail` error responses, multipart upload |
| **Spring Data JPA / Hibernate** | (Boot) | Relational records: courses, lectures, uploaded files |
| **Flyway** | (Boot) | Versioned SQL migrations; Hibernate only validates the schema |
| **Spring AI** | 2.1.0 | `VectorStore`, `EmbeddingModel` and `ChatClient` abstractions; Ollama and pgvector auto-configuration |
| **Ollama** | local | Runs the chat model `gemma4:12b` and the embedding model `nomic-embed-text` on the machine |
| **PostgreSQL 17 + pgvector** | Docker image `pgvector/pgvector:pg17` | One database for relational data and vector similarity search (HNSW index, cosine distance) |
| **Apache PDFBox** | 3.0.8 | Text extraction from PDF pages |
| **Apache POI** | 5.5.1 | Reads DOCX paragraphs and their heading styles |
| **JUnit 5, AssertJ, Mockito** | (Boot) | Unit tests without a database |

---

## 3. Architecture

```mermaid
flowchart LR
    UI["Browser page<br/>index.html, app.js<br/>(white, dark mode)"]

    subgraph Spring Boot application
        C1["CourseController<br/>/api/courses"]
        C2["DocumentController<br/>/documents (upload)"]
        C3["ChatController<br/>/ask"]
        C4["LectureController<br/>/lectures"]
        ING["IngestionService<br/>parse - chunk - store"]
        RET["RetrievalService<br/>intent + course filter"]
        CHAT["ChatService<br/>answer + sources"]
        IMP["CourseImportRunner<br/>optional folder import"]
    end

    subgraph Spring AI
        VS["VectorStore<br/>(PgVectorStore)"]
        EM["EmbeddingModel<br/>(Ollama)"]
        CC["ChatClient<br/>(Ollama chat)"]
    end

    PG[("PostgreSQL 17<br/>courses, lectures,<br/>course_documents,<br/>vector_store (pgvector)")]
    OL["Ollama<br/>gemma4:12b<br/>nomic-embed-text"]

    UI -->|REST JSON| C1
    UI -->|multipart| C2
    UI -->|question| C3
    UI --> C4
    C2 --> ING
    IMP --> ING
    C3 --> CHAT
    CHAT --> RET
    CHAT --> CC
    ING --> VS
    RET --> VS
    VS --> EM
    VS --> PG
    ING --> PG
    C1 --> PG
    EM --> OL
    CC --> OL
```

**Layers.** Controllers only translate HTTP to method calls. Services hold the rules. Repositories talk to
PostgreSQL. Spring AI hides the model providers, so changing the model is a configuration change.

---

## 4. Package structure

```
com.courseassist
├── CourseAssistApplication          start-up class
├── config/CourseAssistProperties    typed settings (courseassist.* in application.yml)
├── common/ApiExceptionHandler       every error becomes a ProblemDetail
├── course/                          Course entity, repository, service, controller, DTO records
├── lecture/                         Lecture entity, repository, service, controller
├── document/                        CourseDocument entity, SourceType, DocumentFormat, upload + list API
├── ingestion/                       the pipeline: IngestionService, LectureNaming, ChunkMetadata, importer
│   ├── parse/                       one parser per file format (strategy pattern)
│   └── chunk/                       TextChunker (documents) and TranscriptChunker (transcripts)
├── retrieval/                       QueryIntent, QueryIntentClassifier, RetrievalService, SourceReference
└── chat/                            ChatService, ChatPrompts, LocationAnswerFormatter, ChatController
```

---

## 5. Data model

```mermaid
erDiagram
    COURSES ||--o{ LECTURES : has
    COURSES ||--o{ COURSE_DOCUMENTS : has
    LECTURES o|--o{ COURSE_DOCUMENTS : "transcript of"
    COURSE_DOCUMENTS ||--o{ VECTOR_STORE : "chunks of"

    COURSES {
        uuid id PK
        varchar name "unique"
        varchar code
        timestamptz created_at
    }
    LECTURES {
        uuid id PK
        uuid course_id FK
        varchar lecture_number "e.g. 2.1"
        varchar title
    }
    COURSE_DOCUMENTS {
        uuid id PK
        uuid course_id FK
        uuid lecture_id FK "null for documents"
        varchar file_name
        varchar source_type "COURSE_DOCUMENT or LECTURE_TRANSCRIPT"
        varchar file_format "PDF DOCX TXT MD VTT SRT"
        char sha256 "unique per course"
        int chunk_count
    }
    VECTOR_STORE {
        uuid id PK
        text content "chunk text"
        vector embedding "768 dims, HNSW cosine"
        json metadata "courseId, documentId, lectureNumber, timestamp ..."
    }
```

`VECTOR_STORE` is created by Spring AI (`initialize-schema: true`). Its `metadata` JSON is what makes
the course filter and the source attribution possible.

### Metadata on every chunk

| Key | Example | Written for |
|---|---|---|
| `courseId` | `3f2a…` | every chunk (mandatory search filter) |
| `documentId` | `9b1c…` | every chunk |
| `documentName` | `step-01-attention.vtt` | every chunk |
| `sourceType` | `LECTURE_TRANSCRIPT` | every chunk |
| `heading` | `Neural networks` | documents with headings |
| `pageNumber` | `3` | PDF pages |
| `lectureId`, `lectureNumber`, `lectureTitle` | `2.1`, `What is attention` | transcripts |
| `startSeconds`, `endSeconds`, `timestamp` | `135.0`, `02:15` | timed VTT/SRT transcripts |
| `chunkIndex` | `4` | every chunk |

---

## 6. Ingestion: from a file to searchable chunks

```mermaid
sequenceDiagram
    autonumber
    actor U as Student or teacher
    participant API as DocumentController
    participant ING as IngestionService
    participant PAR as Parser (PDF / DOCX / VTT ...)
    participant CH as Chunker
    participant DB as PostgreSQL
    participant VS as VectorStore (Spring AI)
    participant OL as Ollama (nomic-embed-text)

    U->>API: POST /api/courses/{id}/documents (file)
    API->>ING: ingest(courseId, file bytes, options)
    ING->>ING: detect format and source type from extension
    ING->>DB: exists same SHA-256 in this course?
    alt already uploaded
        ING-->>API: 409 Conflict
    else new file
        ING->>PAR: parse(bytes)
        PAR-->>ING: sections (heading, page) or cues (start, end, text)
        ING->>CH: chunk (sentence-aware, timestamps kept)
        CH-->>ING: chunks
        ING->>DB: find or create lecture (transcripts)
        ING->>DB: save course_documents row (gets id)
        ING->>VS: add(documents with metadata)
        VS->>OL: embed each chunk text
        OL-->>VS: 768-dimension vectors
        VS->>DB: store text, vector and metadata
        ING-->>API: 201 Created (documentId, chunkCount)
    end
```

The whole `IngestionService.ingest()` method runs in **one transaction**: the document row, the lecture row
and the vector writes. If the embedding fails, the document row is rolled back, so the database never claims
that a file is indexed when it is not.

### Chunking, shown on a transcript

```mermaid
flowchart TD
    A["Cue 1  00:00.810 - 00:02.730<br/>Artificial intelligence, machine learning"] --> B
    B["Cue 2  00:02.730 - 00:03.660<br/>generative AI."] --> C
    C["Cue 3 ... 00:03.660 - 00:06.600<br/>These are terms we keep hearing every day,"] --> D
    D{"text ≥ 900 chars<br/>AND ends with . ? !"?}
    D -- no --> E{"text ≥ 1350 chars<br/>(hard limit)?"}
    E -- no --> C
    D -- yes --> F
    E -- yes --> F
    F["Chunk<br/>start = first cue start<br/>end = last cue end<br/>timestamp = 00:00"]
```

### Chunking of documents

* Sections are kept whole: a chunk never crosses a heading or a PDF page.
* Text is split at sentence ends, so a sentence is never cut in the middle (unless it is longer than 1000 characters).
* Neighbouring chunks share up to 150 characters of whole sentences, so an idea on a boundary is still found.

---

## 7. Answering a question

```mermaid
sequenceDiagram
    autonumber
    actor S as Student
    participant API as ChatController
    participant CS as ChatService
    participant IC as QueryIntentClassifier
    participant RS as RetrievalService
    participant VS as VectorStore
    participant LF as LocationAnswerFormatter
    participant CC as ChatClient (Ollama gemma4)

    S->>API: POST /api/courses/{id}/ask
    API->>CS: ask(courseId, question)
    CS->>IC: classify(question)
    IC-->>CS: intent
    CS->>RS: retrieve(courseId, question, intent)
    RS->>VS: similaritySearch(query, topK, threshold, courseId filter)
    VS-->>RS: chunks of this course only
    RS-->>CS: ranked chunks
    alt no chunk above threshold
        CS-->>API: fixed "not in the materials" answer, no model call
    else location question (lecture / timestamp / document)
        CS->>LF: build answer from metadata
        LF-->>CS: lines with lecture, title, timestamp, file
    else explain / summarise / compare
        CS->>CC: system rules + numbered excerpts [S1..Sn] + task
        CC-->>CS: answer citing [S1..Sn]
    end
    CS-->>API: answer + intent + sources
    API-->>S: 200 OK JSON
```

### Decision by query type

```mermaid
flowchart TD
    Q["Question"] --> I{"Intent?"}
    I -->|compare / vs| CMP["Search each side<br/>of the comparison"]
    I -->|timestamp| TS["Search transcripts first"]
    I -->|which lecture / where explained| LEC["Search transcripts first"]
    I -->|which document| DOC["Search documents only"]
    I -->|summarise| SUM["Search all sources"]
    I -->|anything else| CON["Search all sources"]
    TS --> META["Answer from metadata<br/>(no model)"]
    LEC --> META
    DOC --> META
    CMP --> LLM["Model answer<br/>from excerpts"]
    SUM --> LLM
    CON --> LLM
    META --> OUT["Answer + sources"]
    LLM --> OUT
```

---

## 8. Source attribution

| Source | Shown to the student |
|---|---|
| Transcript (VTT / SRT) | lecture number, lecture title, timestamp (e.g. `02:15`), transcript file name, excerpt |
| Transcript (TXT / MD) | lecture number and title when known, file name, excerpt (no timestamp, because the file has none) |
| Document (PDF / DOCX / TXT / MD) | document name, section heading, PDF page, excerpt |

Every field is taken from the stored metadata. If a field does not exist, it is omitted.

---

## 9. Design decisions (for the interview)

| Decision | Why |
|---|---|
| **Course filter on every search** (`courseId == …`) | A question in course A can never be answered with material from course B. |
| **Strategy interfaces for parsers** (`CourseDocumentParser`, `TranscriptParser`) | Each format is one class; the pipeline does not change when a format is added. |
| **Java records for DTOs and results** | Immutable, short, and the JSON shape is obvious from the code. Entities are never returned to the client. |
| **Constructor injection** | Dependencies are final fields; the classes are easy to test with plain Mockito. |
| **`@ConfigurationProperties` record** | Settings are typed and validated at start-up instead of read as strings. |
| **Flyway + `ddl-auto: validate`** | The schema is versioned in SQL. Hibernate cannot change it by accident. |
| **`ProblemDetail` (RFC 9457) for errors** | One error format for the whole API, with the right HTTP status. |
| **SHA-256 checksum for duplicates** | The same file is never stored twice in one course, even under a different name. |
| **One transaction for ingestion** | No half-indexed files. |
| **Rule-based intent classifier** | Predictable and explainable. An AI classifier could be added later behind the same method. |
| **Location answers from metadata** | Lecture numbers and timestamps cannot be invented by the model. |
| **Refusal without a model call** | If nothing matches, the model is never asked, so it cannot answer from its own knowledge. |
| **Similarity threshold** (0.45) | Weak matches are dropped, so irrelevant excerpts are not shown as sources. |

### Spring documentation followed
* Spring AI: `VectorStore.add`, `SearchRequest.builder()`, `FilterExpressionBuilder`, `ChatClient` fluent API,
  PgVector and Ollama auto-configuration properties
  (<https://docs.spring.io/spring-ai/reference/>).
* Spring Boot: `@ConfigurationProperties` and `@ConfigurationPropertiesScan`, Flyway starter with `db/migration`,
  `ProblemDetail` with `ResponseEntityExceptionHandler`, multipart limits
  (<https://docs.spring.io/spring-boot/>).
* Spring Data JPA: derived query methods (`existsByNameIgnoreCase`, `findByCourseIdOrderByLectureNumberAsc`).

---

## 10. Front end

A single page, intentionally simple:
* white background, black text, one accent colour;
* **dark mode** from a button, saved in `localStorage`, defaults to the system setting;
* sections: course, upload and file list, ask and sources.

Files: `src/main/resources/static/index.html`, `styles.css`, `app.js`.

---

## 11. API reference

| Method | Path | Body | Result |
|---|---|---|---|
| `POST` | `/api/courses` | `{name, code?, description?}` | 201 course |
| `GET` | `/api/courses` | – | list of courses |
| `GET` | `/api/courses/{id}` | – | one course or 404 |
| `POST` | `/api/courses/{id}/documents` | multipart: `file`, `sourceType?`, `lectureNumber?`, `lectureTitle?` | 201 ingestion result |
| `GET` | `/api/courses/{id}/documents` | – | uploaded files |
| `GET` | `/api/courses/{id}/lectures` | – | lectures by number |
| `POST` | `/api/courses/{id}/ask` | `{question}` | answer, intent, sources, notice |

Errors: 400 bad upload, 404 unknown course, 409 duplicate course or file, 422 unreadable file, 503 Ollama or database not reachable.

---

## 12. Limitations and next steps (be honest in the interview)

* The **intent classifier is keyword-based**; ambiguous questions fall back to "concept explanation".
* **Answer quality depends on the local model** (`gemma4:12b`). The rules make it stay inside the sources,
  but a small model can still word an answer badly. A larger model is a configuration change.
* **Similarity threshold** 0.45 was chosen by reasoning, not measured on the course. It should be tuned with real questions.
* **Tables inside DOCX files** are not read yet; only paragraphs and headings are.
* **Scanned PDFs** (images without text) produce no text and are reported as "no readable text".
* **Authentication** is not implemented; the API is for a single trusted local user.
* Possible next steps: re-ranking with a cross-encoder, a background job for large uploads, and an
  evaluation set of questions with the expected lecture for each.

---

## 13. How to run it

Prerequisites: Java 21, Maven, Docker Desktop, Ollama.

```powershell
docker compose up -d
```

```powershell
ollama pull gemma4:12b
ollama pull nomic-embed-text
```

```powershell
mvn spring-boot:run
```

Open <http://localhost:8080>. To load the AI-901 captions and the course PDF at start-up, set the folder
before starting the application:

```powershell
$env:COURSE_IMPORT_PATH = "C:\Users\Ashraf - Dev\Downloads\ai900-captions"
mvn spring-boot:run
```

Run the tests:

```powershell
mvn test
```
