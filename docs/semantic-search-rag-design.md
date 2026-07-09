# Semantic Search and RAG Design

## Purpose

This design extends the current Spring Boot documentation platform with enterprise semantic search, hybrid retrieval, and retrieval-augmented generation (RAG). The current platform already owns document CRUD, REST APIs, GraphQL APIs, PostgreSQL storage, keyword search, and Flyway migrations. The new module should fit that architecture while remaining modular enough to support additional embedding models, vector stores, and LLM providers.

Target capabilities:

- Semantic search over document chunks using vector embeddings.
- Hybrid search that merges PostgreSQL keyword/full-text search with semantic vector search.
- AI document assistant through REST, GraphQL, and future CLI/chat clients.
- Asynchronous indexing with retries, dead-letter handling, batch embedding, and re-indexing.
- Strict permission filtering before returning results or sending context to an LLM.

## High-Level Architecture

```text
User Query
    |
    v
REST API / GraphQL
    |
    +-- Keyword Search: PostgreSQL full-text search
    |
    +-- Semantic Search: query embedding + vector search
    |
    v
Hybrid Ranker
    |
    v
Top K Document Chunks
    |
    +-- Search Results
    |
    +-- RAG Pipeline
            |
            v
       Large Language Model
            |
            v
   Generated Answer + Citations
```

Primary backend packages:

```text
com.company.docs.chunk
com.company.docs.embedding
com.company.docs.search.keyword
com.company.docs.search.semantic
com.company.docs.search.hybrid
com.company.docs.vector
com.company.docs.rag
com.company.docs.llm
com.company.docs.security
com.company.docs.indexing
com.company.docs.config
```

The package split keeps provider-specific integrations behind interfaces and keeps the RAG flow separate from retrieval. Search should be useful without RAG, and RAG should be able to swap retrieval strategies.

## Document Chunking

Documents must be embedded as chunks, not as complete documents. The chunking module should split content into approximately 500 to 800 tokens with a configurable overlap of 100 to 150 tokens. Defaults:

```yaml
docs:
  chunking:
    target-tokens: 650
    min-tokens: 500
    max-tokens: 800
    overlap-tokens: 125
```

Chunking requirements:

- Preserve original document order.
- Store a stable `chunk_index` starting at `0`.
- Keep every chunk linked to its source document.
- Include enough metadata for filtering, authorization, citations, and display.
- Rebuild all chunks for a document atomically when the source content changes.

Initial chunk fields:

- `id`
- `document_id`
- `chunk_index`
- `title`
- `content`
- `doc_type`
- `author`
- `status`
- `embedding`
- `embedding_model`
- `embedding_dimensions`
- `content_hash`
- `created_at`
- `updated_at`

`DocumentChunkService` responsibilities:

- `List<DocumentChunkDraft> split(Document document)`
- `void rebuildChunks(UUID documentId)`
- `void updateChunks(Document document)`
- `void deleteChunks(UUID documentId)`
- `void rebuildAllChunks(ReindexRequest request)`

Implementation guidance:

- Use a tokenizer-aware splitter if available for the selected embedding model. If not, start with paragraph-aware splitting and estimate tokens conservatively.
- Prefer splitting on headings, paragraphs, list boundaries, and sentence boundaries before falling back to hard token windows.
- Store `content_hash` to skip embedding unchanged chunks during re-indexing.
- Treat chunk rebuilding as transactional database work, but keep external embedding calls outside long database transactions.

## Database Design

Use PostgreSQL with `pgvector`. Add a second Flyway migration for vector support and document chunks.

```sql
CREATE EXTENSION IF NOT EXISTS vector;

CREATE TABLE document_chunks (
    id UUID PRIMARY KEY,
    document_id UUID NOT NULL REFERENCES documents(id) ON DELETE CASCADE,
    chunk_index INTEGER NOT NULL,
    title VARCHAR(255) NOT NULL,
    content TEXT NOT NULL,
    doc_type VARCHAR(50) NOT NULL,
    author VARCHAR(255) NOT NULL,
    status VARCHAR(50) NOT NULL,
    embedding vector(1536),
    embedding_model VARCHAR(100) NOT NULL,
    embedding_dimensions INTEGER NOT NULL,
    content_hash VARCHAR(64) NOT NULL,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    CONSTRAINT uk_document_chunks_document_index UNIQUE (document_id, chunk_index)
);

CREATE INDEX idx_document_chunks_document_id ON document_chunks (document_id);
CREATE INDEX idx_document_chunks_doc_type ON document_chunks (doc_type);
CREATE INDEX idx_document_chunks_author ON document_chunks (author);
CREATE INDEX idx_document_chunks_status ON document_chunks (status);
CREATE INDEX idx_document_chunks_updated_at ON document_chunks (updated_at);

CREATE INDEX idx_document_chunks_embedding_hnsw
    ON document_chunks
    USING hnsw (embedding vector_cosine_ops);
```

Why these indexes matter:

- `document_id`: fast chunk lookup, rebuild, delete, citation hydration, and cascading document workflows.
- `doc_type`: common metadata filter for enterprise search. It reduces candidate chunks before or after vector search depending on query shape.
- `author`, `status`, and `updated_at`: support requested filters and avoid scanning all chunks for access-controlled or date-bounded searches.
- HNSW vector index: provides low-latency approximate nearest-neighbor search for production query volume.
- Unique `(document_id, chunk_index)`: preserves deterministic order and prevents duplicate chunks during retries.

If multiple embedding dimensions must coexist, use either separate embedding columns per dimension, separate vector tables by model, or a generalized `document_chunk_embeddings` table. For the first implementation, one `vector(1536)` column is sufficient for OpenAI `text-embedding-3-small`.

## Embedding Module

Provider-neutral interfaces:

```java
public interface EmbeddingService {
    EmbeddingVector embed(String text);
    List<EmbeddingVector> embedBatch(List<String> texts);
}

public interface EmbeddingProvider {
    String providerName();
    String modelName();
    int dimensions();
    EmbeddingVector embed(String text);
    List<EmbeddingVector> embedBatch(List<String> texts);
}
```

Initial provider:

- OpenAI `text-embedding-3-small`
- Dimensions: `1536`
- Batch API usage for indexing

Future providers:

- Azure OpenAI
- Voyage AI
- Cohere
- Local embedding models

Provider selection should be configuration-driven:

```yaml
docs:
  embedding:
    provider: openai
    model: text-embedding-3-small
    dimensions: 1536
    batch-size: 64
    timeout: 10s
```

`EmbeddingService` should handle validation, batching, metrics, cache lookup for query embeddings, and provider delegation. Provider clients should handle authentication, request mapping, response mapping, timeouts, and provider-specific retryable errors.

## Asynchronous Embedding Pipeline

Document writes should publish indexing events after successful database commit.

```text
Document Created / Updated / Deleted
    |
    v
Publish Event
    |
    v
Embedding Worker
    |
    v
Chunk Document
    |
    v
Generate Embeddings in Batches
    |
    v
Save document_chunks
```

Event types:

```java
public record DocumentCreatedEvent(
        UUID eventId,
        UUID documentId,
        Instant occurredAt,
        String triggeredBy
) {}

public record DocumentUpdatedEvent(
        UUID eventId,
        UUID documentId,
        Instant occurredAt,
        String triggeredBy,
        long version
) {}

public record DocumentDeletedEvent(
        UUID eventId,
        UUID documentId,
        Instant occurredAt,
        String triggeredBy
) {}

public record DocumentReindexRequestedEvent(
        UUID eventId,
        UUID documentId,
        Instant occurredAt,
        String reason,
        String targetEmbeddingModel
) {}
```

Operational requirements:

- Publish events only after commit using `@TransactionalEventListener(phase = AFTER_COMMIT)` or an outbox table.
- Prefer the outbox pattern for production so events are not lost when the app crashes after database commit.
- Workers must be idempotent: duplicate events should not create duplicate chunks.
- Use retry with exponential backoff for transient provider errors.
- Send permanently failing jobs to a dead-letter queue with `eventId`, `documentId`, error class, error message, retry count, and timestamps.
- Use batch embedding for chunk indexing, bounded by provider token and request limits.
- Support full re-indexing by scanning published documents and emitting `DocumentReindexRequestedEvent`.

Recommended implementation path:

1. Start with Spring events and an async executor for local development.
2. Move to a durable queue such as Kafka, RabbitMQ, or SQS plus an outbox table for production.
3. Keep worker logic in `DocumentEmbeddingIndexer` so the transport can change without rewriting indexing behavior.

## Vector Store and Repository Layer

Core interfaces:

```java
public interface VectorStoreService {
    List<VectorSearchResult> search(VectorSearchRequest request);
    void upsertChunks(List<DocumentChunkEmbedding> chunks);
    void deleteByDocumentId(UUID documentId);
}

public interface DocumentChunkRepository extends JpaRepository<DocumentChunk, UUID> {
    List<DocumentChunk> findByDocumentIdOrderByChunkIndex(UUID documentId);
    void deleteByDocumentId(UUID documentId);
}

public interface VectorRepository {
    List<VectorSearchResult> search(float[] embedding, SearchFilters filters, int topK);
}
```

PostgreSQL vector search query shape:

```sql
SELECT
    dc.*,
    1 - (dc.embedding <=> CAST(:queryEmbedding AS vector)) AS similarity
FROM document_chunks dc
WHERE dc.embedding IS NOT NULL
  AND (:docType IS NULL OR dc.doc_type = :docType)
  AND (:author IS NULL OR dc.author = :author)
  AND (:status IS NULL OR dc.status = :status)
  AND (:createdAfter IS NULL OR dc.created_at >= :createdAfter)
  AND (:createdBefore IS NULL OR dc.created_at <= :createdBefore)
ORDER BY dc.embedding <=> CAST(:queryEmbedding AS vector)
LIMIT :topK;
```

The SQL should be implemented with a custom repository and parameter binding. If pgvector Java support is not sufficient through JPA, use `JdbcTemplate` for the vector query while keeping entity CRUD in JPA.

## Semantic Search

`SemanticSearchService` flow:

1. Validate request and normalize `topK`.
2. Authorize the user and build permission constraints.
3. Generate or retrieve cached query embedding.
4. Execute vector similarity search with metadata and permission filters.
5. Hydrate chunk metadata and return top K matches.

Filters:

- document type
- author
- status
- date range
- permission scope

Search result shape:

```java
public record ChunkSearchResult(
        UUID chunkId,
        UUID documentId,
        int chunkIndex,
        String title,
        String contentSnippet,
        DocumentType docType,
        String author,
        DocumentStatus status,
        double similarityScore,
        LocalDateTime updatedAt
) {}
```

`topK` should default to `10` and be capped, for example at `50`, to control latency and LLM context cost.

## Keyword Search

The existing keyword search is case-insensitive matching. For hybrid search, introduce PostgreSQL full-text search:

```sql
ALTER TABLE documents
ADD COLUMN search_vector tsvector
GENERATED ALWAYS AS (
    setweight(to_tsvector('english', coalesce(title, '')), 'A') ||
    setweight(to_tsvector('english', coalesce(content, '')), 'B')
) STORED;

CREATE INDEX idx_documents_search_vector
    ON documents
    USING gin (search_vector);
```

For chunk-level hybrid search, either add a generated `search_vector` column to `document_chunks` or calculate rank from chunk title/content. Chunk-level ranking is recommended so keyword and semantic results merge at the same granularity.

## Hybrid Search

`HybridSearchService` runs keyword search and semantic search concurrently, then merges chunk-level results.

Default score:

```text
final_score = 0.4 * normalized_keyword_score + 0.6 * normalized_vector_score
```

Ranking requirements:

- Normalize keyword rank and vector similarity to `0.0..1.0` before merging.
- Deduplicate by `chunkId`.
- Preserve both component scores for debugging and tuning.
- Make weights configurable:

```yaml
docs:
  search:
    hybrid:
      keyword-weight: 0.4
      semantic-weight: 0.6
      candidate-multiplier: 3
```

Candidate strategy:

- Request `topK * candidateMultiplier` from keyword search.
- Request `topK * candidateMultiplier` from semantic search.
- Merge, score, sort by `finalScore`, and return `topK`.

Future ranking extensions:

- Reciprocal Rank Fusion.
- Cross-encoder reranking.
- Learning-to-rank based on click and feedback signals.
- Per-document-group weighting.

## RAG Pipeline

`RagService` flow:

```text
User Question
    |
    v
Hybrid or Semantic Retrieval
    |
    v
Top K Authorized Chunks
    |
    v
Deduplicate and Fit Context Budget
    |
    v
Prompt Builder
    |
    v
LLM Client
    |
    v
Answer + Citations
```

Use hybrid retrieval by default for better enterprise search behavior. Semantic-only retrieval should remain available for experimentation.

`PromptBuilder` inputs:

- system prompt
- retrieved context
- user question
- citation markers
- maximum context tokens

Prompt structure:

```text
System:
You are an internal documentation assistant. Answer only from the provided context.
If the context does not contain enough information, say that the documentation does not provide enough evidence.
Always cite sources using the provided citation ids.

Context:
[C1] title=... documentId=... chunkId=...
...

Question:
...
```

RAG safeguards:

- Drop unauthorized chunks before prompt construction.
- Remove duplicate or near-duplicate chunks.
- Prefer diverse documents when many chunks from one document crowd out other relevant sources.
- Enforce context size limits before calling the LLM.
- Return citations with document id, chunk id, title, chunk index, and optional snippet.
- Log prompt metadata and token counts, not full sensitive prompts by default.

LLM abstraction:

```java
public interface LLMClient {
    LLMResponse generate(LLMRequest request);
}
```

Future providers:

- OpenAI
- Azure OpenAI
- Anthropic
- local models

## REST API Design

### Semantic Search

`POST /api/search/semantic`

Request:

```json
{
  "query": "How do we deploy the payment service?",
  "topK": 10,
  "filters": {
    "docType": "DEPLOYMENT",
    "author": "alice@example.com",
    "status": "PUBLISHED",
    "createdAfter": "2026-01-01T00:00:00",
    "createdBefore": "2026-12-31T23:59:59"
  }
}
```

Response:

```json
{
  "results": [
    {
      "chunkId": "7ee01a6a-91df-4dc7-9dc0-2da73bda9e60",
      "documentId": "6d341f4d-12df-4894-a856-b8a084f3fe72",
      "chunkIndex": 3,
      "title": "Payment Deployment Runbook",
      "contentSnippet": "Deploy the payment service by...",
      "docType": "DEPLOYMENT",
      "similarityScore": 0.87,
      "metadata": {
        "author": "alice@example.com",
        "status": "PUBLISHED",
        "updatedAt": "2026-06-20T15:30:00"
      }
    }
  ]
}
```

### Hybrid Search

`POST /api/search/hybrid`

Response should include final and component scores:

```json
{
  "results": [
    {
      "chunkId": "7ee01a6a-91df-4dc7-9dc0-2da73bda9e60",
      "documentId": "6d341f4d-12df-4894-a856-b8a084f3fe72",
      "chunkIndex": 3,
      "title": "Payment Deployment Runbook",
      "contentSnippet": "Deploy the payment service by...",
      "finalScore": 0.82,
      "keywordScore": 0.74,
      "semanticScore": 0.88,
      "metadata": {
        "docType": "DEPLOYMENT",
        "author": "alice@example.com",
        "status": "PUBLISHED"
      }
    }
  ]
}
```

### RAG Answer

`POST /api/rag/answer`

Request:

```json
{
  "question": "What are the payment deployment rollback steps?",
  "topK": 8,
  "filters": {
    "status": "PUBLISHED"
  }
}
```

Response:

```json
{
  "answer": "The rollback process is...",
  "citations": [
    {
      "citationId": "C1",
      "documentId": "6d341f4d-12df-4894-a856-b8a084f3fe72",
      "chunkId": "7ee01a6a-91df-4dc7-9dc0-2da73bda9e60",
      "chunkIndex": 3,
      "title": "Payment Deployment Runbook",
      "snippet": "Rollback starts by..."
    }
  ],
  "referencedDocuments": [
    {
      "documentId": "6d341f4d-12df-4894-a856-b8a084f3fe72",
      "title": "Payment Deployment Runbook"
    }
  ]
}
```

## GraphQL Design

Add these types to `schema.graphqls` when implementing the module:

```graphql
input SearchFiltersInput {
  docType: DocumentType
  author: String
  status: DocumentStatus
  createdAfter: String
  createdBefore: String
}

input SemanticSearchInput {
  query: String!
  filters: SearchFiltersInput
  topK: Int = 10
}

input HybridSearchInput {
  query: String!
  filters: SearchFiltersInput
  topK: Int = 10
}

input AskDocumentBotInput {
  question: String!
  filters: SearchFiltersInput
  topK: Int = 8
}

type DocumentChunkResult {
  chunkId: ID!
  documentId: ID!
  chunkIndex: Int!
  title: String!
  contentSnippet: String!
  docType: DocumentType!
  author: String!
  status: DocumentStatus!
  similarityScore: Float
  keywordScore: Float
  finalScore: Float
  updatedAt: String!
}

type Citation {
  citationId: String!
  documentId: ID!
  chunkId: ID!
  chunkIndex: Int!
  title: String!
  snippet: String
}

type ReferencedDocument {
  documentId: ID!
  title: String!
}

type RagAnswer {
  answer: String!
  citations: [Citation!]!
  referencedDocuments: [ReferencedDocument!]!
}

extend type Query {
  semanticSearch(input: SemanticSearchInput!): [DocumentChunkResult!]!
  hybridSearch(input: HybridSearchInput!): [DocumentChunkResult!]!
  askDocumentBot(input: AskDocumentBotInput!): RagAnswer!
}
```

## Configuration

Configuration classes:

- `EmbeddingProperties`
- `ChunkingProperties`
- `VectorSearchProperties`
- `RagProperties`
- `HybridSearchProperties`
- `LlmProperties`

Example `application.yml`:

```yaml
docs:
  chunking:
    target-tokens: 650
    min-tokens: 500
    max-tokens: 800
    overlap-tokens: 125
  embedding:
    provider: openai
    model: text-embedding-3-small
    dimensions: 1536
    batch-size: 64
    query-cache-ttl: 1h
  vector-search:
    default-top-k: 10
    max-top-k: 50
    min-similarity: 0.2
  search:
    hybrid:
      keyword-weight: 0.4
      semantic-weight: 0.6
      candidate-multiplier: 3
  rag:
    retrieval-mode: hybrid
    default-top-k: 8
    max-context-tokens: 12000
    answer-cache-ttl: 10m
  llm:
    provider: openai
    model: gpt-4.1-mini
    timeout: 30s
```

Secrets such as API keys must come from environment variables or a secret manager, not from committed YAML.

## Caching

Use Redis through Spring Cache or a dedicated Redis service.

Cache candidates:

- Query embeddings keyed by normalized query, embedding provider, model, and dimensions.
- Popular semantic/hybrid search results keyed by normalized query, filters, top K, user permission scope, and index version.
- LLM responses keyed by normalized question, filters, top K, model, prompt version, permission scope, and source chunk ids.

Expiration strategy:

- Query embeddings: 1 to 24 hours. They are deterministic enough to reuse but should expire when provider/model changes.
- Search results: 1 to 5 minutes. Keep short because documents change.
- LLM responses: 5 to 15 minutes. Include source chunk ids and prompt version to avoid stale or cross-permission answers.

Never share cached search or RAG results across different permission scopes.

## Security and Permissions

Security must be applied before vector results are returned and before any context is sent to an LLM.

Design:

- Introduce `DocumentPermissionService`.
- Convert the current authenticated user into a `PermissionScope`.
- Add permission constraints to keyword and vector searches.
- Filter hydrated chunks again before RAG prompt construction as a defense-in-depth check.

Example interface:

```java
public interface DocumentPermissionService {
    PermissionScope scopeFor(CurrentUser user);
    boolean canRead(CurrentUser user, UUID documentId);
    List<UUID> filterReadableDocumentIds(CurrentUser user, Collection<UUID> documentIds);
}
```

If permissions become group-based, add document ACL tables and include ACL joins in search queries. RAG must fail closed: if no authorized chunks remain, return a no-evidence answer rather than calling the LLM with unauthorized context.

## Observability

Metrics:

- embedding generation latency
- embedding batch size
- embedding provider error rate
- vector search latency
- keyword search latency
- hybrid ranker latency
- RAG end-to-end latency
- LLM latency
- cache hit rate
- retrieval top K count
- retrieval precision from feedback or evaluation jobs
- dead-letter event count
- indexing lag

Tracing:

- Trace REST/GraphQL request through embedding, retrieval, ranking, prompt building, and LLM call.
- Add tags for provider, model, top K, retrieval mode, cache hit/miss, and chunk count.

Logging:

- Log request ids, document ids, chunk ids, timings, and error classes.
- Do not log raw document content, full prompts, or generated answers by default if documents may contain sensitive internal information.

## Testing Strategy

Unit tests:

- chunk splitting preserves order, overlap, and metadata
- embedding provider request/response mapping
- hybrid score normalization and deduplication
- prompt builder citation formatting and context budget enforcement
- permission filtering

Integration tests:

- Flyway migration with pgvector enabled
- vector search query with metadata filters
- document create/update/delete emits indexing events
- indexing worker rebuilds chunks idempotently
- REST and GraphQL search contracts

End-to-end tests:

- create document, index chunks, run semantic search, verify result
- ask RAG question, verify answer includes citations and only authorized chunks

Evaluation:

- Maintain a golden set of questions and expected source documents.
- Track retrieval recall@K and citation accuracy before changing models, chunking, or ranking weights.

## Future Extensions

The design supports:

- multiple vector databases through `VectorStoreService`
- multiple embedding providers through `EmbeddingProvider`
- multiple LLM providers through `LLMClient`
- reranking models after hybrid candidate retrieval
- multi-language embeddings
- OCR documents
- PDF, Word, Markdown, and Confluence ingestion
- document group ACLs
- tenant-aware indexing
- streaming chat responses
- CLI document assistant backed by the same REST APIs

## Implementation Phases

1. Add `pgvector`, `document_chunks`, chunk entity, repositories, and chunking service.
2. Add embedding abstractions and OpenAI embedding provider.
3. Add asynchronous indexing events and worker.
4. Add vector search repository and semantic search REST endpoint.
5. Add chunk-level full-text search and hybrid ranker.
6. Add GraphQL search fields.
7. Add RAG service, prompt builder, LLM client, citations, and `/api/rag/answer`.
8. Add Redis caching, permission enforcement, metrics, tracing, and production queue/outbox hardening.
