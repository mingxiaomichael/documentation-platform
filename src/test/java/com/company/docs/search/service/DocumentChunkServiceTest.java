package com.company.docs.search.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.company.docs.entity.Document;
import com.company.docs.entity.DocumentStatus;
import com.company.docs.entity.DocumentType;
import com.company.docs.repository.DocumentRepository;
import com.company.docs.search.config.ChunkingProperties;
import com.company.docs.search.entity.DocumentChunk;
import com.company.docs.search.repository.DocumentChunkRepository;
import com.company.docs.search.repository.VectorSearchRepository;
import com.company.docs.search.service.embedding.FakeEmbeddingService;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class DocumentChunkServiceTest {

    @Test
    void chunksDocumentWithOverlapAndOrder() {
        ChunkingProperties properties = new ChunkingProperties();
        properties.setChunkSize(10);
        properties.setOverlapSize(3);
        DocumentChunkService service = new DocumentChunkService(
                org.mockito.Mockito.mock(DocumentRepository.class),
                org.mockito.Mockito.mock(DocumentChunkRepository.class),
                org.mockito.Mockito.mock(VectorSearchRepository.class),
                new FakeEmbeddingService(8),
                properties
        );

        List<DocumentChunk> chunks = service.chunkDocument(document("abcdefghijklmnopqrstuvwxyz"));

        assertThat(chunks).hasSizeGreaterThan(1);
        assertThat(chunks.get(0).getChunkIndex()).isZero();
        assertThat(chunks.get(1).getChunkIndex()).isEqualTo(1);
        assertThat(chunks.get(0).getContent()).contains("abcdefghij");
        assertThat(chunks.get(1).getContent()).startsWith("hij");
    }

    @Test
    void startsOverlappingChunkAtWordBoundaryWhenPossible() {
        ChunkingProperties properties = new ChunkingProperties();
        properties.setChunkSize(18);
        properties.setOverlapSize(6);
        DocumentChunkService service = new DocumentChunkService(
                org.mockito.Mockito.mock(DocumentRepository.class),
                org.mockito.Mockito.mock(DocumentChunkRepository.class),
                org.mockito.Mockito.mock(VectorSearchRepository.class),
                new FakeEmbeddingService(8),
                properties
        );

        List<DocumentChunk> chunks = service.chunkDocument(document("alpha beta gamma delta epsilon zeta"));

        assertThat(chunks).hasSizeGreaterThan(1);
        assertThat(chunks.get(1).getContent()).startsWith("gamma");
    }

    @Test
    void endsChunkAtQuestionOrExclamationSentenceBoundary() {
        ChunkingProperties properties = new ChunkingProperties();
        properties.setChunkSize(28);
        properties.setOverlapSize(5);
        DocumentChunkService service = new DocumentChunkService(
                org.mockito.Mockito.mock(DocumentRepository.class),
                org.mockito.Mockito.mock(DocumentChunkRepository.class),
                org.mockito.Mockito.mock(VectorSearchRepository.class),
                new FakeEmbeddingService(8),
                properties
        );

        List<DocumentChunk> questionChunks = service.chunkDocument(document("How do we deploy APIs? Follow the release checklist."));
        List<DocumentChunk> exclamationChunks = service.chunkDocument(document("Deploy succeeded! Verify metrics after rollout."));

        assertThat(questionChunks.get(0).getContent()).isEqualTo("How do we deploy APIs?");
        assertThat(exclamationChunks.get(0).getContent()).isEqualTo("Deploy succeeded!");
    }

    private Document document(String content) {
        Document document = new Document();
        document.setId(UUID.randomUUID());
        document.setTitle("Deployment Guide");
        document.setDocType(DocumentType.DEPLOYMENT);
        document.setStatus(DocumentStatus.PUBLISHED);
        document.setAuthor("Avery");
        document.setContent(content);
        document.setCreatedAt(LocalDateTime.now());
        document.setUpdatedAt(LocalDateTime.now());
        return document;
    }
}
