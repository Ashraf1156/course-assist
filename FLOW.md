# CourseAssist AI – Build Flow (step by step)

This file records **every step** used to build the project, in the same order as the Git commits.
Each step lists: what was done, which files were created, which dependencies were added and why,
and which Spring component or repository was used. Each commit message starts with the step number
(for example `Step 3: ...`), so `git log --oneline` reads like this document.

Read [EXPLAIN.md](EXPLAIN.md) for the architecture and diagrams. Read this file to understand how the
project was built.

---

## Step 1 – Create the Spring Boot project skeleton

**Goal:** a runnable Spring Boot 4.1 application that compiles, with the dependencies of the final
system already declared, so later steps only add code.

### 1.1 Project creation
* The project was created as a Maven project (`pom.xml`) under
  `C:\Users\Ashraf - Dev\Documents\CourseAssistAI`.
* Parent: `spring-boot-starter-parent` **4.1.3**. The parent manages the versions of Spring Framework,
  Hibernate, Flyway, the PostgreSQL driver and JUnit, so none of them are given a version here.
* Java **21** (`<java.version>21</java.version>`), the LTS version installed on the machine.
* Maven coordinates: `com.courseassist:courseassist-ai:0.1.0`.

### 1.2 Dependencies that were added (and why)

| Dependency | Why it is needed |
|---|---|
| `spring-boot-starter-webmvc` | REST controllers (Spring MVC) and the embedded Tomcat server. |
| `spring-boot-starter-validation` | Bean validation annotations (`@NotBlank`, `@Size`) on request bodies. |
| `spring-boot-starter-data-jpa` | Spring Data JPA + Hibernate for courses, lectures and document records. |
| `spring-boot-starter-flyway` + `flyway-database-postgresql` | Versioned SQL migrations (the database schema). |
| `org.postgresql:postgresql` (runtime) | JDBC driver for PostgreSQL. |
| `spring-ai-bom` 2.1.0 (import scope) | Keeps every `spring-ai-*` artifact on the same version. |
| `spring-ai-starter-model-ollama` | Spring AI auto-configuration for the **Ollama** chat model and embedding model. |
| `spring-ai-starter-vector-store-pgvector` | Spring AI `VectorStore` backed by **PostgreSQL + pgvector**. |
| `org.apache.pdfbox:pdfbox` 3.0.8 | Extracts text from PDF course documents. |
| `org.apache.poi:poi-ooxml` 5.5.1 | Reads DOCX files, including paragraph styles (Heading 1, Heading 2 ...). |
| `spring-boot-starter-test` (test scope) | JUnit 5, AssertJ and Mockito for unit tests. |

The Spring AI BOM is imported in `<dependencyManagement>`, so the two Spring AI starters do not need a version.

### 1.3 Main class
* `src/main/java/com/courseassist/CourseAssistApplication.java`
* `@SpringBootApplication` = component scan of `com.courseassist` + auto-configuration.
* `main` calls `SpringApplication.run(...)`, which starts the embedded server.

### 1.4 Configuration
* `src/main/resources/application.yml` holds all settings:
  * **datasource** – PostgreSQL URL, user and password (can be overridden by environment variables).
  * **flyway** – enabled, owns the schema.
  * **jpa.hibernate.ddl-auto=validate** – Hibernate checks that entities match the Flyway schema
    but never changes it.
  * **spring.ai.ollama** – Ollama URL, chat model `gemma4:12b` (already installed on this machine) and
    embedding model `nomic-embed-text` (768 dimensions).
  * **spring.ai.vectorstore.pgvector** – creates the `vector_store` table with an **HNSW** index using
    **cosine distance**.
  * **courseassist.*** – our own settings: retrieval top-k and similarity threshold, chunk sizes,
    and an optional folder to import at start-up.

### 1.5 Local database
* `docker-compose.yml` starts `pgvector/pgvector:pg17` (PostgreSQL 17 with the pgvector extension).
* It is published on host port **5433** so it does not clash with the PostgreSQL server that already
  runs on 5432.

### 1.6 Git hygiene
* `.gitignore` excludes `target/`, IDE folders, secrets (`.env`) and local settings,
  so no local tool files are ever committed.

### Verification
* `mvn compile` finished with exit code 0, which proves that every dependency version resolves.

---

## Step 2 – Course domain: database schema, entities, repositories, service and REST API

**Goal:** a course can be created, listed and fetched through HTTP. Courses are the boundary of all
later searches, so this is the foundation.

### 2.1 Database schema (Flyway)
* File: `src/main/resources/db/migration/V1__create_course_tables.sql`
* Flyway runs every `V<n>__*.sql` file once, in order, and records it in a history table. The schema
  is therefore versioned and repeatable.
* Three tables:
  * `courses` – id (UUID), unique name, code, description, created time.
  * `lectures` – one per lecture (`lecture_number` such as `2.1`, and `title`). Unique per course.
  * `course_documents` – one row per uploaded file: file name, source type, format, **SHA-256 of the
    content**, chunk count. A unique constraint on `(course_id, content_sha256)` stops the same file
    being ingested twice into one course.
* The vector table `vector_store` is **not** in this file. Spring AI creates it at start-up
  (`spring.ai.vectorstore.pgvector.initialize-schema=true`).

> **Correction found in review (step 2 fix commit):** the first version declared `content_sha256` as
> `CHAR(64)`. The entity maps the field to `String` (a `VARCHAR`), and with `ddl-auto: validate` Hibernate
> rejects a column whose type does not match, so the application would not start. The column is now
> `VARCHAR(64)`. Lesson: when Hibernate validates the schema, the Java type and the SQL type must match exactly.

### 2.2 JPA entities (Spring Data JPA / Hibernate)
* `course/Course.java` – `@Entity` mapped to `courses`. `@GeneratedValue(strategy = UUID)` creates the id.
* `lecture/Lecture.java` – `@ManyToOne` to `Course` (lazy loading) with a `@JoinColumn`.
* `document/CourseDocument.java` – `@ManyToOne` to `Course` and optionally to `Lecture`.
  `@Enumerated(EnumType.STRING)` stores enum names as text, so the database stays readable.
* `application.yml` sets `ddl-auto: validate`. Hibernate only checks that the entities match the
  Flyway tables; it never changes them.

### 2.3 Repositories (Spring Data)
* `CourseRepository extends JpaRepository<Course, UUID>` – `existsByNameIgnoreCase` is generated by
  Spring Data from the method name, so no SQL is written by hand.
* `LectureRepository` – `findByCourseIdOrderByLectureNumberAsc`, `findByCourseIdAndLectureNumber`.
* `CourseDocumentRepository` – `existsByCourseIdAndContentSha256` (duplicate check) and a list query.

### 2.4 Service layer
* `course/CourseService.java` – `@Service` with business rules:
  * the name is trimmed **before** the duplicate check (a unit test found that the untrimmed name
    slipped past the check, and this was fixed);
  * a blank code or description is stored as `null`;
  * `@Transactional` on write methods, `@Transactional(readOnly = true)` on reads.
* Constructor injection (`CourseService(CourseRepository ...)`): Spring passes the repository in.
  This makes the class easy to test without Spring.

### 2.5 REST API
* `course/CourseController.java` – `@RestController` on `/api/courses`:
  * `POST /api/courses` → 201 Created, with a `Location` header.
  * `GET /api/courses` → list sorted by name.
  * `GET /api/courses/{courseId}` → one course, or 404.
* Request body is a Java **record** (`CourseDtos.CreateCourseRequest`) with Bean Validation
  annotations. `@Valid` runs the checks before the method body.
* Responses are records too (`CourseDtos.CourseResponse`). Entities are never returned directly, so
  the database model does not leak into the API.

### 2.6 Error handling
* `common/ApiExceptionHandler.java` – `@RestControllerAdvice` returns **RFC 9457 ProblemDetail**
  bodies: `CourseNotFoundException` → 404, `DuplicateCourseException` → 409, and validation errors
  from `ResponseEntityExceptionHandler` → 400.

### 2.7 Tests
* `CourseServiceTest` – JUnit 5 + Mockito (`@ExtendWith(MockitoExtension.class)`), the repository is a
  mock. Three tests: trimming and blank-to-null, duplicate rejection, missing-course error.
* Result: `Tests run: 3, Failures: 0, Errors: 0`.

---

## Step 3 – Read every supported file format (parsers)

**Goal:** turn each uploaded file into plain text that keeps its structure. Headings, PDF pages and
subtitle time codes are kept, because the later steps need them for source attribution.

### 3.1 Why a strategy interface?
* `CourseDocumentParser` (for PDF, DOCX, TXT, MD) and `TranscriptParser` (for VTT, SRT, TXT, MD) are
  **interfaces**. Each format has its own class that implements the interface.
* The ingestion code calls only the interface, so adding a new format means adding one class.
  Nothing else changes (the **Strategy pattern**).
* Every parser is a Spring `@Component`. Spring finds it at start-up, and it can be injected anywhere.

### 3.2 Output records (plain Java `record`s)
* `ParsedSection(heading, pageNumber, text)` – a part of a course document with its location.
* `TranscriptCue(start, end, text)` – one subtitle cue. For TXT/MD transcripts `start` and `end` are `null`.
  The record method `isTimed()` tells the two cases apart.
* Records are immutable and generate `equals`, `hashCode` and getters, so they are short to write and safe to share.

### 3.3 The parsers
| Class | Format | How structure is kept |
|---|---|---|
| `PdfDocumentParser` | PDF (Apache **PDFBox** 3.0.8) | One section per page. The first short line of the page becomes the heading, otherwise `Page N`. The page number is stored. |
| `DocxDocumentParser` | DOCX (Apache **POI** 5.5.1, `XWPFDocument`) | Paragraphs whose style is `Heading1..n` or `Title` start a new section. |
| `PlainTextDocumentParser` | TXT, MD | Markdown `#` headings start sections. Plain text is one section without a heading. |
| `SubtitleTranscriptParser` | VTT, SRT | Each cue keeps its start and end time. `NOTE`, `WEBVTT` header and cue numbers are skipped. Tags like `<c>` are removed. |
| `PlainTextTranscriptParser` | TXT, MD transcripts | Each paragraph is an untimed cue. A Markdown heading ends the paragraph above it. |

### 3.4 Helper classes
* `TimeCodes` – parses `00:02.730` (VTT) and `00:00:02,730` (SRT) into a Java `Duration`, and formats
  it for people as `02:15` (or `1:02:15` after one hour). The timestamp is shown to the student in this format.
* `DocumentReadException` – a corrupt file is reported as a clear error, not as a crash.

### 3.5 Tests (`ParsersTest`, 14 tests)
* Time codes: VTT, SRT, short milliseconds, formatting, invalid input.
* VTT with a `NOTE` block and inline tags; SRT with multi-line text and an HTML entity.
* TXT/MD: Markdown headings, plain text, transcript paragraphs.
* PDF and DOCX files are **generated in memory** inside the test (PDFBox and POI write them), so no
  binary test files are stored in Git.
* A corrupt PDF must raise `DocumentReadException`.
* A bug was found by the test "heading directly under a paragraph": the heading was merged into the
  paragraph below. The fix ends the paragraph at a heading. Result: `Tests run: 17, Failures: 0, Errors: 0`
  (the 3 course tests and these 14).

---

## Step 4 – Chunking, metadata, embeddings and the upload API (ingestion pipeline)

**Goal:** an uploaded file becomes searchable. Every chunk is embedded with Ollama and stored in
PostgreSQL/pgvector with its course id and source document id (and lecture id, timestamps for transcripts).

### 4.1 The pipeline in one picture
```
POST /api/courses/{id}/documents (multipart file)
  -> DocumentController           (reads the upload, HTTP layer only)
  -> IngestionService.ingest()    (@Transactional, the whole pipeline)
       1. DocumentFormat.fromFileName()          extension -> PDF | DOCX | TXT | MD | VTT | SRT
       2. resolveSourceType()                    extension + user choice -> COURSE_DOCUMENT | LECTURE_TRANSCRIPT
       3. SHA-256 of the bytes                   same file twice in one course -> 409 Conflict
       4. parse (strategy per format)            ParsedSection[] or TranscriptCue[]
       5. chunk                                  TextChunker / TranscriptChunker -> Chunk[]
       6. lecture find-or-create                 transcripts only (LectureService)
       7. save CourseDocument                    PostgreSQL row, gives the document id
       8. build Spring AI Document + metadata    one per chunk
       9. VectorStore.add(documents)             Spring AI embeds each text (Ollama) and stores it (pgvector)
```
Steps 7–9 are one database transaction: if the embedding call fails, the document row is rolled back.

### 4.2 Chunking rules
* **`TextChunker`** (course documents):
  * chunks never cross a section, so each chunk knows its heading or PDF page;
  * text is split at sentence ends (`. ! ?`) and line breaks, so **sentences are not cut** in the middle;
  * target size `courseassist.chunking.max-chars` = **1000** characters;
  * neighbouring chunks share up to **150** characters (`overlap-chars`) of whole sentences;
  * the only forced cut is inside one sentence longer than 1000 characters, and it is made at a space.
* **`TranscriptChunker`** (lecture transcripts):
  * cues are added to a chunk until it reaches **900** characters **and** the last cue ends a sentence;
  * a chunk keeps the **start time of its first cue** and the **end time of its last cue**;
  * hard limit = 1.5 × target: auto-generated captions often have no punctuation, so the chunk is closed anyway;
  * untimed TXT/MD transcript paragraphs get the same grouping, without times.

### 4.3 Metadata stored with every chunk (`ChunkMetadata`)
| Key | Meaning | Used for |
|---|---|---|
| `courseId` | course UUID | **mandatory filter**: a search only sees one course |
| `documentId` | `course_documents` row id | source document reference |
| `documentName` | original file name | "Transcript filename" / "Document name" in answers |
| `sourceType` | `COURSE_DOCUMENT` or `LECTURE_TRANSCRIPT` | source type in answers; transcript priority |
| `fileFormat` | PDF, DOCX, TXT, MD, VTT, SRT | information |
| `heading` | section heading (if any) | "Section or heading" in answers |
| `pageNumber` | PDF page | location in PDFs |
| `lectureId`, `lectureNumber`, `lectureTitle` | lecture of a transcript | "Lecture title" and "Lecture number" in answers |
| `startSeconds`, `endSeconds` | exact time in the video | sorting, precision |
| `timestamp` | readable start, e.g. `02:15` | "Timestamp" in answers |
| `chunkIndex` | position of the chunk in the file | ordering |

Null values are **never** written (the metadata map only gets keys that have a value), so nothing is invented.

> **Correction found in review (step 4 fix commit):** a lecture is identified by its **number and title**, not by
> its number alone. The AI-901 export has two files numbered `7.1` (`what-is-responsible-ai` and
> `what-is-secure-ai`). With the number alone, the second file would have been labelled with the first title.
> Migration `V2__lecture_identity_number_and_title.sql` replaces the old unique key. Migration V1 was not
> edited, because a migration that may already have run must never change: a new one is added instead.

### 4.4 Lecture numbers and titles (`LectureNaming`)
* `step-03-what-is-artificial-intelligenceautogenerated.vtt` → number `3`, title `What is artificial intelligence`
  (the `autogenerated` suffix and the `step-` prefix are removed, `-` becomes a space).
* A number typed by the user (`lectureNumber` form field) always wins over the one in the file name.
* A transcript without any number is rejected with 400, instead of being stored with a guessed number.

### 4.5 Duplicate protection
* The SHA-256 checksum of the uploaded bytes is stored in `course_documents.content_sha256`.
* The unique constraint `(course_id, content_sha256)` and the service check `existsByCourseIdAndContentSha256`
  both stop the same file being ingested twice into one course (HTTP 409).

### 4.6 Embeddings and the vector store
* `VectorStore.add(List<Document>)` is the Spring AI API. Spring AI calls the **Ollama embedding model**
  (`nomic-embed-text`, 768 dimensions) for every text and writes the vector into the table `vector_store`
  (pgvector column `embedding`, metadata column `metadata` as JSON).
* The table and its **HNSW** index with **cosine distance** are created by Spring AI at start-up
  (`initialize-schema: true`).

### 4.7 Optional folder importer (`CourseImportRunner`)
* An `ApplicationRunner` that runs once at start-up. It is **off** unless `COURSE_IMPORT_PATH` is set.
* It creates (or reuses) the course, walks the folder and ingests every supported file.
* Lecture number from the folder layout: `section02/step-01-…` → `2.1`.
* Already-imported files are skipped by the checksum, so running it again is safe.
* One failing file is logged and the rest continue.
> **Correction found in the first real run:** the settings were bound under `courseassist.import`, but the
> record component is named `importer`, so the binding was null and start-up failed with a NullPointerException.
> The YAML key is now `courseassist.importer` (and the log text matches). The fix is in the step 4 fix commit.

### 4.8 Endpoints added in this step
* `POST /api/courses/{courseId}/documents` – multipart form: `file` (required), `sourceType` (optional),
  `lectureNumber` (optional), `lectureTitle` (optional). Returns **201** with the ingestion result.
* `GET  /api/courses/{courseId}/documents` – uploaded files, newest first.
* `GET  /api/courses/{courseId}/lectures` – lectures in lecture-number order.

### 4.9 Error mapping (`ApiExceptionHandler`)
| Situation | HTTP |
|---|---|
| unsupported extension, or a VTT file uploaded as a course document | 400 |
| empty file, transcript without a number, no readable text | 400 |
| same file already in the course | 409 |
| corrupt PDF/DOCX | 422 |
| course does not exist | 404 |

### 4.10 Tests (38 tests in total so far)
* `ChunkingTest` (8) – sentence packing, size limit, overlap, very long sentence, timed grouping, hard limit.
* `LectureNamingAndIngestionTest` (9) – number/title from names, source type rules, full ingestion with a
  mocked vector store (checks the metadata written for a VTT file), duplicate rejection, missing number.
* `CourseImportRunnerTest` (4) – lecture number from folder and file name.
* `ParsersTest` (14) and `CourseServiceTest` (3) from earlier steps.

---

## Step 5 – Understanding the question and searching only the selected course (retrieval)

**Goal:** given a question and a course, find the chunks that can answer it, and never look outside that course.

### 5.1 Six query types (`QueryIntent`)
| Intent | Example question | What is searched |
|---|---|---|
| `CONCEPT_EXPLANATION` | "What is a token?" | all sources of the course, best score first |
| `FIND_LECTURE` | "In which lecture is attention explained?" | **transcripts first**, documents only if no transcript matches |
| `LOCATE_TIMESTAMP` | "At what timestamp is embedding defined?" | **transcripts first** (timestamps are kept) |
| `SUMMARIZE_TOPIC` | "Summarize transformers from the course" | all sources of the course, the answer is a summary |
| `COMPARE_CONCEPTS` | "Compare supervised and unsupervised learning" | each side is searched separately, results merged |
| `FIND_DOCUMENTS` | "Which document covers responsible AI?" | course documents only |

### 5.2 Intent classifier (`QueryIntentClassifier`)
* A plain Java class with **ordered keyword rules**. No AI model is used, so the decision is predictable and easy to explain.
* Order: compare → timestamp → lecture → document → summary → concept (default).
* `comparedTerms()` uses two regular expressions to extract both sides of "compare A and B", "difference between A and B" and "A vs B".

### 5.3 Retrieval service (`RetrievalService`)
* Calls Spring AI `VectorStore.similaritySearch(SearchRequest)`.
* `SearchRequest.builder()` sets `query`, `topK` (6, from `courseassist.retrieval.top-k`) and
  `similarityThreshold` (0.45). Chunks below the threshold are not returned, so irrelevant text is never sent to the model.
* **Mandatory course filter:** every search has `courseId == <selected course>`, built with the type-safe
  `FilterExpressionBuilder` (not by joining strings), so a search can never see another course.
* Source-type filters are added with `b.and(...)`: `sourceType == LECTURE_TRANSCRIPT` or `COURSE_DOCUMENT`.
* `RetrievedChunk` is a record with typed getters (`documentName()`, `timestamp()`, `lectureNumber()` ...),
  so the rest of the code never reads raw metadata keys.

### 5.4 Source references (`SourceReference`)
* One record for every source shown to the student:
  * transcript: lecture number, lecture title, timestamp, transcript file name;
  * document: document name, section heading, page number;
  * both: a shortened excerpt (about 320 characters) and the similarity score.
* Fields that do not apply are `null`. Nothing is guessed: a missing timestamp stays missing.

### 5.5 Tests (`QueryIntentClassifierTest`, 14 test cases)
* All six intents, including the trickier wording ("Where is ... explained?" → lecture, "Explain from the
  course materials ..." → concept, not document).
* Comparison term extraction for "compare X and Y" and "difference between X and Y".
* Result after this step: `Tests run: 52, Failures: 0, Errors: 0`.

---

## Step 6 – Answers with sources: the chat API

**Goal:** `POST /api/courses/{courseId}/ask` returns an answer, the detected query type and every source
used, and never answers from outside knowledge.

### 6.1 Request and response
```json
POST /api/courses/{courseId}/ask
{ "question": "In which lecture is attention explained?" }

200 OK
{
  "intent": "FIND_LECTURE",
  "answer": "The topic is discussed in:\n- Lecture 2.1 'What is attention' at 02:15 (file step-01-attention.vtt)\n...",
  "sources": [ { "sourceType": "LECTURE_TRANSCRIPT", "documentName": "...", "lectureNumber": "2.1",
                 "lectureTitle": "What is attention", "timestamp": "02:15", "transcriptFile": "...",
                 "excerpt": "...", "score": 0.83 } ],
  "notice": null
}
```
The request is a record `ChatDtos.AskRequest` with `@NotBlank @Size(max = 1000)`.

### 6.2 The flow inside `ChatService.ask()`
1. `courseService.getCourse(courseId)` – unknown course → 404.
2. `QueryIntentClassifier.classify(question)` → one of the six intents (step 5).
3. `RetrievalService.retrieve(courseId, question, intent)` → chunks of **this course only**.
4. **No chunk?** The answer is the fixed sentence "The uploaded course materials do not contain information…"
   with a `notice`. **The model is not called**, so it cannot make something up.
5. Choose the answer method by intent:
   * `FIND_LECTURE`, `LOCATE_TIMESTAMP`, `FIND_DOCUMENTS` → `LocationAnswerFormatter` writes the answer
     **from the metadata**, without the model. Lecture numbers, titles and timestamps are exactly the stored values.
     If no transcript matches, the answer says so and lists the documents instead.
   * `CONCEPT_EXPLANATION`, `SUMMARIZE_TOPIC`, `COMPARE_CONCEPTS` → the **Ollama chat model** (step 6.3).
6. Build `SourceReference`s from the same chunks and return them with the answer.

### 6.3 Calling the model with Spring AI `ChatClient`
* `ChatClient.Builder` is injected (auto-configured by Spring AI for the Ollama chat model `gemma4:12b`).
  `chatClientBuilder.build()` runs once, in the constructor.
* Call: `chatClient.prompt().system(SYSTEM).user(userMessage).call().content()`.
* `ChatPrompts.SYSTEM` tells the model to:
  * use **only** the numbered excerpts,
  * say the exact sentence above when the excerpts do not contain the answer,
  * refer to excerpts as `[S1]`, `[S2]` ...,
  * never invent lecture numbers, titles, document names, pages or timestamps.
* `ChatPrompts.context()` numbers the excerpts and labels each one, for example
  `[S1] Lecture transcript, lecture 2.1 'What is attention', at 02:15 (file step-01-attention.vtt)`.
  The labels are the same as the sources in the response, so the student can match them.
* For `COMPARE_CONCEPTS` all retrieved chunks are sent (both sides); for other intents at most 8.

### 6.4 Controller and errors
* `ChatController` – `POST /api/courses/{courseId}/ask`.
* Ollama or PostgreSQL unreachable → `ResourceAccessException` → **503** with a message to check the services
  (`ApiExceptionHandler`).

### 6.5 Tests
* `ChatServiceTest` (4 tests):
  * no chunks → the fixed message, and **`verify(chatClient, never()).prompt()`** (the model was not called);
  * a lecture question → the answer is built from metadata, with lecture 2.1, title and timestamp, and no model call;
  * a concept question → the model is called (Mockito deep stubs of the fluent `ChatClient` API) and the
    returned text and the document source are checked;
  * the excerpt label for a transcript names lecture, title, time and file.
* Result after this step: `Tests run: 56, Failures: 0, Errors: 0`.

---

## Step 7 – Basic front end (white background, dark mode)

**Goal:** a simple page to create a course, upload files, ask questions and read the sources.
As requested, it is deliberately plain: a white page, no gradients, no framework and no build step.

### 7.1 Where the files are
* `src/main/resources/static/index.html` – the page structure. Spring Boot serves everything in `static/`
  automatically, so `http://localhost:8080/` opens the page with no controller code.
* `src/main/resources/static/styles.css` – colours and layout. Colours are **CSS custom properties**
  (`--bg`, `--text`, `--panel` ...). The dark theme only overrides these variables under
  `:root[data-theme="dark"]`, so the rest of the CSS does not change.
* `src/main/resources/static/app.js` – calls the REST API with the browser `fetch` function.

### 7.2 Dark mode
* On first visit the theme follows the operating system (`prefers-color-scheme`).
* The button "Dark mode / Light mode" stores the choice in `localStorage`, so it is remembered.
* The attribute `data-theme` on the `<html>` element is the only switch.

### 7.3 What the page does
1. **Course**: choose an existing course, or create one (`POST /api/courses`).
2. **Upload**: pick a file. The type is detected from the extension, or chosen by hand. For a transcript you
   can type the lecture number and title. The page shows the number of chunks that were indexed.
3. **Files and lectures** of the selected course are listed (`GET .../documents`, `GET .../lectures`).
4. **Ask**: the question is sent to `POST /api/courses/{id}/ask`. The page shows the query type, the answer,
   a notice when the materials do not contain the answer, and the sources: lecture number, title,
   timestamp and file for transcripts; document, section and page for documents, with the excerpt.

### 7.4 Error display
* The API returns RFC 9457 problem details (`detail` field). `app.js` shows that message in red,
  so the student sees "The file has already been uploaded to this course" instead of a generic error.

### 7.5 Checks done
* `node --check app.js` – JavaScript syntax is valid.
* `mvn package` – the application jar is built (`target/courseassist-ai-0.1.0.jar`).

---

> **Change after the first run:** the first version of this page was a stacked form. It was replaced with a chat layout
> that looks like a course assistant: a top bar with the title and the dark-mode toggle, a conversation area, and a
> message box at the bottom. Questions appear on the right, answers on the left, and each answer has a collapsible
> "Sources" list. Enter sends a question and Shift+Enter adds a new line. The page uses the first course the server
> returns. A later change removed the sidebar, and the course and upload controls were then moved to a separate
> Manage page. That page was removed again, so the front end now has only the chat. Course creation and uploads are
> done through the REST API (`/api/courses`). The page uses no framework and no gradients, and it supports light and
> dark mode.

> **Logo and theme:** the codeitsu logo (from `https://www.codeitsu.com/media-site/logo.webp`, used with the owner's
> permission) is saved as `static/logo.webp` and shown in the top bar. The colours follow the codeitsu site: ink
> background `#0a0710`, lilac accent `#b897ff`, pill-shaped buttons and the Geist font. Dark mode is the default. In
> light mode the logo is shown as a dark silhouette, because its lettering is white. The site's gradient glows were
> left out, so the page stays flat.

> **Answer display:** the model writes source markers such as `[S1]` and `[S2]` into its answer. The Sources list
> already shows those sources, so the page removes the markers from the displayed answer (`cleanAnswer` in `app.js`),
> and the query-type badge was removed. Sources are collapsed by default, so students read the answer first.
> The backend still sends the markers, so the prompt could be changed later to stop them at the source.

> **Location answers:** "which lecture" answers show the lecture number and the title, each lecture once, and no time or
> file name. Timestamps appear only for "at what time" questions (`LOCATE_TIMESTAMP`). The file names remain in the Sources list. Titles were created from file names, so they came out lowercase
> with demo IDs such as `3000023010`. `LectureNaming.displayTitle` now removes the numeric IDs and applies title case
> (with acronyms such as AI and RLHF) when the answer is written. The stored titles are not changed, so existing data
> does not need re-importing.

> **Deployment:** the whole stack runs in Docker Compose: `postgres` (pgvector), `ollama` (the models, on the GPU when
> Docker can use it) and `app` (the Spring Boot backend). The `Dockerfile` builds the jar in a Maven stage and runs it
> on a Java 21 runtime as a non-root user. Inside the Compose network the app reaches the database at `postgres:5432`
> and Ollama at `ollama:11434`. The models live in a named volume, or in the folder set by `OLLAMA_MODELS_DIR`, so an
> existing Ollama model folder can be reused without downloading the models again.

## Step 8 – Documentation and run guide

**Goal:** a reader who has never seen the code can understand the design, the flows and how to run it.

### 8.1 Files added
* `EXPLAIN.md` – what the project does, the technology stack and the reasons for each choice, the
  architecture diagram, the package structure, the data model (ER diagram), the ingestion sequence,
  the question-answering sequence, the decision diagram for query types, source attribution, the design
  decisions for the interview, the API table, limitations, and how to run.
* `FLOW.md` (this file) – the build steps in order, one section per commit.
* All diagrams are **Mermaid** text inside Markdown, so they render on GitHub without image files.

### 8.2 Checks in this step
* The diagrams are written in Mermaid syntax (flowchart, sequenceDiagram, erDiagram). They were **not rendered
  locally**; GitHub renders them when the file is viewed. If one shows as plain text, that block needs a syntax fix.
* Confirmed every endpoint listed in `EXPLAIN.md` exists in a controller (`CourseController`,
  `DocumentController`, `LectureController`, `ChatController`).

### 8.3 How the project was built and tested
| Step | Commit message starts with | Tests after this step |
|---|---|---|
| 1 | `Step 1:` | compile only |
| 2 | `Step 2:` | 3 |
| 3 | `Step 3:` | 17 |
| 4 | `Step 4:` | 38 |
| 5 | `Step 5:` | 52 |
| 6 | `Step 6:` | 56 |
| 7 | `Step 7:` | 56 (front end checked with `node --check`) |
| 8 | `Step 8:` | 58 (after the step 2 and step 4 fixes) |

### 8.4 Running it (summary; full steps in EXPLAIN.md section 13)
1. `docker compose up -d` – PostgreSQL 17 with pgvector on port 5433.
2. `ollama pull gemma4:12b` and `ollama pull nomic-embed-text` – the chat and embedding models.
3. `mvn spring-boot:run` – starts on port 8080. Flyway creates the tables; Spring AI creates `vector_store`.
4. Optional: set `COURSE_IMPORT_PATH` to the caption folder to load the course on start-up.
5. Open `http://localhost:8080`.

### 8.5 End-to-end run (first real run)
* Pulled `pgvector/pgvector:pg17` and `nomic-embed-text`. `docker compose up` started the database, which reported healthy on port 5433.
* The first start failed: PostgreSQL rejected the JVM time zone `Asia/Calcutta`, which the JDBC driver sends on connect.
  The fix sets the JVM default to UTC in `CourseAssistApplication.main` (step 1 fix commit).
* The second start failed with the importer binding bug described in section 4.7 (step 4 fix commit).
* After both fixes, the importer loaded all 60 files: the PDF and 59 VTT files, 0 failed, 0 skipped.
* Sample questions: "What is responsible AI?" gave a concept answer citing lecture 7.1 with an excerpt. "Which lecture covers what is Microsoft Foundry?" listed lectures 5.1 to 5.4 with timestamps. "What is the capital of France?" was answered from the course PDF, which contains that sentence on a slide.
* Not yet confirmed: "What is at 00:01 in the lecture about large language models?" returned an empty response within the client timeout. Its cause has not been checked.
