# Documentation Platform

Java 17 Spring Boot foundation for managing engineering documentation.

## Scope

Implemented for V1:

- PostgreSQL schema managed by Flyway
- REST APIs under `/api/documents`
- REST APIs under `/api/spaces` and `/api/categories`
- GraphQL APIs under `/graphql`
- Document CRUD operations
- Case-insensitive keyword search across title and content
- Data-driven document taxonomy: `Space -> Category -> Document -> DocumentChunk`
- Filters for space, category, status, and author
- Pagination and `createdAt` descending sorting
- Validation, global REST exception handling, Actuator health, and Swagger UI
- Semantic search and RAG foundation with pgvector-backed chunks, fake local providers, OpenAI provider hooks, REST APIs, GraphQL APIs, and re-index endpoints

Explicitly not implemented: Elasticsearch, Redis caching, authentication, or production authorization.

## Architecture Designs

- [Semantic Search and RAG](docs/semantic-search-rag-design.md)

## Semantic Search Workflow

```mermaid
flowchart TD
    A["Create or update document"] --> B["DocumentService"]
    B --> C["DocumentChunkService.rebuildChunks"]
    C --> D["Delete old chunks for document"]
    D --> E["Split content into ordered overlapping chunks"]
    E --> F["Save rows in document_chunks"]
    F --> G["EmbeddingService.embedBatch"]
    G --> H{"Provider configured?"}
    H -->|"EMBEDDING_PROVIDER=openai and OPENAI_API_KEY set"| I["OpenAiEmbeddingService"]
    H -->|"Default/local mode"| J["FakeEmbeddingService"]
    I --> K["float[1536] embeddings"]
    J --> K
    K --> L["VectorSearchRepository.updateEmbedding"]
    L --> M["document_chunks.embedding vector(1536)"]

    N["POST /api/search/semantic"] --> O["SemanticSearchService"]
    O --> P["Embed user query"]
    P --> Q["pgvector cosine similarity search"]
    Q --> R["Top K matching chunks"]

    S["POST /api/search/hybrid"] --> T["HybridSearchService"]
    T --> U["KeywordSearchService"]
    T --> O
    U --> V["Merge scores: 0.4 keyword + 0.6 semantic"]
    R --> V
    V --> W["Ranked search results"]

    X["POST /api/rag/answer"] --> Y["RagService"]
    Y --> T
    W --> Z["PromptBuilder + citations"]
    Z --> AA["LlmClient"]
    AA --> AB["Answer with citations"]
```

### Indexing Flow

When a document is created or updated, `DocumentService` calls `DocumentChunkService.rebuildChunks(documentId)`.

That rebuild process:

1. Deletes old chunks for the document.
2. Splits document content into character-based chunks.
3. Saves chunk metadata into `document_chunks`.
4. Generates embeddings for each chunk.
5. Writes vectors into `document_chunks.embedding` with JDBC because JPA does not natively map pgvector cleanly.

Current chunk defaults:

- Chunk size: `3000` characters
- Overlap size: `500` characters

### Embedding Providers

The app can run locally without OpenAI credentials. By default it uses fake deterministic embeddings:

```yaml
embedding:
  provider: ${EMBEDDING_PROVIDER:fake}
  api-key: ${OPENAI_API_KEY:}
```

Use real OpenAI embeddings by setting these in `.env`:

```properties
EMBEDDING_PROVIDER=openai
OPENAI_API_KEY=your_api_key_here
```

For real RAG answer generation, also set:

```properties
RAG_LLM_PROVIDER=openai
```

### Search and RAG Endpoints

- Semantic search: `POST /api/search/semantic`
- Hybrid search: `POST /api/search/hybrid`
- RAG answer: `POST /api/rag/answer`
- Re-index one document: `POST /api/admin/search/reindex/{documentId}`
- Re-index all documents: `POST /api/admin/search/reindex-all`

Example semantic search request:

```bash
curl -X POST http://localhost:8080/api/search/semantic \
  -H "Content-Type: application/json" \
  -d '{"query":"How do I rollback the payment service?","categoryId":"<category-uuid>","topK":5}'
```

An example document payload is available at [docs/example-rag-document.json](docs/example-rag-document.json).

## Run Locally

Start PostgreSQL with a `documentation_platform` database and credentials matching `src/main/resources/application.yml`, or override:

```bash
SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/documentation_platform \
SPRING_DATASOURCE_USERNAME=docs \
SPRING_DATASOURCE_PASSWORD=docs \
mvn spring-boot:run
```

The app also imports a local `.env` file from the project root when present, so IDE runs and `mvn spring-boot:run` can share the same database settings.

You can also run only PostgreSQL with Docker and keep the Spring app local:

```bash
docker compose up -d postgres
mvn spring-boot:run
```

## Run With Docker

Build and run PostgreSQL plus the Spring application:

```bash
docker compose up --build
```

Run in the background:

```bash
docker compose up --build -d
```

Stop the containers:

```bash
docker compose down
```

Remove the PostgreSQL volume as well:

```bash
docker compose down -v
```

Useful endpoints:

- REST: `http://localhost:8080/api/documents`
- GraphQL: `http://localhost:8080/api/graphql`
- GraphiQL: `http://localhost:8080/graphiql`
- Swagger UI: `http://localhost:8080/swagger-ui.html`
- Health: `http://localhost:8080/actuator/health`

## Test

```bash
mvn test
```

Integration tests use Testcontainers with PostgreSQL.
