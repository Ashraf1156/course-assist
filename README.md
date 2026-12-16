# CourseAssist AI

A course assistant for students. It answers questions **only** from the uploaded course materials
(PDF, DOCX, TXT, MD) and lecture transcripts (VTT, SRT, TXT, MD). Every answer lists its sources. The
search is limited to the selected course, and the model is told not to use outside knowledge.

Built with Spring Boot 4, Spring AI, PostgreSQL with pgvector, and Ollama (local models).

## Architecture

```mermaid
flowchart LR
    Student["Student<br/>(browser)"] -->|"HTTP"| Page["Chat page<br/>index.html, app.js"]
    Page -->|"REST /api/courses"| API["Spring Boot backend<br/>controllers, services"]

    subgraph Backend["Spring Boot backend"]
        API --> Ingest["Ingestion<br/>parse, chunk, lectures"]
        API --> Chat["Chat<br/>intent, retrieval, answer"]
    end

    Ingest -->|"relational rows"| PG[("PostgreSQL<br/>courses, lectures,<br/>course_documents")]
    Ingest -->|"chunks + embeddings"| VS[("PostgreSQL + pgvector<br/>vector_store")]
    Chat -->|"course-filtered search"| VS
    Chat -->|"find lecture, timestamp,<br/>documents: no model"| Format["Metadata answer"]
    Chat -->|"explain, summarise, compare"| LLM["Ollama<br/>gemma4:12b (chat)<br/>nomic-embed-text (embeddings)"]
    Ingest -->|"embed chunks"| LLM
```

| Layer | Main classes | Job |
|---|---|---|
| Web | `CourseController`, `DocumentController`, `ChatController` | REST endpoints, validation, error responses |
| Ingestion | `IngestionService`, `CourseImportRunner`, parsers, chunkers | Read files, split them into chunks, store them |
| Retrieval | `QueryIntentClassifier`, `RetrievalService` | Find out what the question asks for, search one course |
| Chat | `ChatService`, `ChatPrompts`, `LocationAnswerFormatter` | Build the answer and its sources |
| Data | JPA entities, Spring Data repositories, Flyway migrations, `VectorStore` | Store courses, lectures, files and vectors |

## Question flow

What happens when a student asks a question:

```mermaid
flowchart TD
    Q["Student asks a question<br/>POST /api/courses/{id}/ask"] --> C{"Course exists?"}
    C -->|no| E404["404 Not Found"]
    C -->|yes| I["Classify the question<br/>(six query types)"]
    I --> R["Search the vector store<br/>only chunks of this course"]
    R --> H{"Any chunk above<br/>the similarity threshold?"}
    H -->|no| NA["Answer: not in the materials<br/>(no model call)"]
    H -->|yes| T{"Question type"}
    T -->|"which lecture,<br/>at what time,<br/>which document"| M["Answer built from stored metadata<br/>lecture number, title, timestamp<br/>(no model call)"]
    T -->|"explain, summarise, compare"| P["Send the numbered excerpts and<br/>the rules to the chat model"]
    P --> A["Answer with [S1]-style markers"]
    M --> OUT["Response: answer + sources + notice"]
    A --> OUT
    NA --> OUT
    OUT --> UI["Chat page shows the answer,<br/>markers hidden, sources collapsed"]
```

## Sequence of one question

```mermaid
sequenceDiagram
    actor S as Student
    participant UI as Chat page
    participant CC as ChatController
    participant CS as ChatService
    participant RS as RetrievalService
    participant VS as vector_store (pgvector)
    participant LLM as Ollama chat model

    S->>UI: types a question
    UI->>CC: POST /api/courses/{id}/ask
    CC->>CS: ask(courseId, question)
    CS->>RS: retrieve(courseId, question, intent)
    RS->>VS: similarity search, filter courseId = {id}
    VS-->>RS: chunks with scores and metadata
    RS-->>CS: chunks above the threshold
    alt no chunks
        CS-->>UI: "not in the materials"
    else explain, summarise, compare
        CS->>LLM: rules + numbered excerpts + question
        LLM-->>CS: answer with [S1] markers
        CS-->>UI: answer + sources
    else lecture or timestamp question
        CS-->>UI: answer from metadata + sources
    end
    UI-->>S: answer, sources collapsed
```

## Upload flow

```mermaid
flowchart LR
    F["File upload<br/>POST /api/courses/{id}/documents"] --> D{"Supported format<br/>and size?"}
    D -->|no| X1["400 Bad Request"]
    D -->|yes| SHA{"Same SHA-256<br/>already stored?"}
    SHA -->|yes| X2["409 Conflict"]
    SHA -->|no| P["Parse: PDF, DOCX,<br/>TXT, MD, VTT, SRT"]
    P --> K["Chunk: about 1000 characters<br/>transcripts split by time"]
    K --> L["Find or create the lecture<br/>by number and title"]
    L --> S1["Save the file record<br/>(PostgreSQL)"]
    K --> EM["Embed each chunk<br/>(nomic-embed-text)"]
    EM --> S2["Save chunks with metadata<br/>(vector_store)"]
    S1 --> OK["201 Created"]
    S2 --> OK
```

## Stack

| Part | Technology |
|---|---|
| Backend | Java 21, Spring Boot 4.1, Spring Web MVC, Spring Data JPA, Validation |
| AI | Spring AI 2.1 (Ollama chat and embeddings, PgVector store) |
| Database | PostgreSQL 17 with pgvector, Flyway migrations |
| Parsing | Apache PDFBox 3, Apache POI (DOCX) |
| Front end | Plain HTML, CSS and JavaScript, no framework and no build step |
| Tests | JUnit 5, AssertJ, Mockito |

## Run it

### With Docker Compose (whole stack)

Local paths are set in a `.env` file in the project folder (git-ignored):

```
OLLAMA_MODELS_DIR=E:/Ollama/models
PGDATA_DIR=E:/CourseAssist/postgres
CAPTIONS_DIR=E:/CourseAssist/captions
COURSE_IMPORT_PATH=/imports
```

```powershell
docker compose up -d --build
```

If the models are not in `OLLAMA_MODELS_DIR` yet, pull them into the Ollama container:

```powershell
docker compose exec ollama ollama pull gemma4:12b
docker compose exec ollama ollama pull nomic-embed-text
```

Then open `http://localhost:8080`. The first start creates the tables automatically. With `CAPTIONS_DIR` set, the
caption files are imported on the first start, and the import reports how many files it loaded in the app log.

### Locally (database in Docker, backend on the host)

```powershell
docker compose up -d postgres
mvn spring-boot:run
```

## API

| Method | Path | Purpose |
|---|---|---|
| GET | `/api/courses` | List courses |
| POST | `/api/courses` | Create a course |
| GET | `/api/courses/{id}/documents` | List indexed files |
| POST | `/api/courses/{id}/documents` | Upload a file (multipart) |
| GET | `/api/courses/{id}/lectures` | List lectures |
| POST | `/api/courses/{id}/ask` | Ask a question |

## More detail

- [EXPLAIN.md](EXPLAIN.md): the full design, the diagrams and the reasons for each choice.
- [FLOW.md](FLOW.md): every step of the build, in order, with the reason for each step.
