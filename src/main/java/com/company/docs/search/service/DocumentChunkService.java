package com.company.docs.search.service;

import com.company.docs.entity.Document;
import com.company.docs.exception.DocumentNotFoundException;
import com.company.docs.repository.DocumentRepository;
import com.company.docs.search.config.ChunkingProperties;
import com.company.docs.search.entity.DocumentChunk;
import com.company.docs.search.repository.DocumentChunkRepository;
import com.company.docs.search.repository.VectorSearchRepository;
import com.company.docs.search.service.embedding.EmbeddingService;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DocumentChunkService {

    private static final Logger log = LoggerFactory.getLogger(DocumentChunkService.class);

    private final DocumentRepository documentRepository;
    private final DocumentChunkRepository documentChunkRepository;
    private final VectorSearchRepository vectorSearchRepository;
    private final EmbeddingService embeddingService;
    private final ChunkingProperties properties;

    public DocumentChunkService(
            DocumentRepository documentRepository,
            DocumentChunkRepository documentChunkRepository,
            VectorSearchRepository vectorSearchRepository,
            EmbeddingService embeddingService,
            ChunkingProperties properties
    ) {
        this.documentRepository = documentRepository;
        this.documentChunkRepository = documentChunkRepository;
        this.vectorSearchRepository = vectorSearchRepository;
        this.embeddingService = embeddingService;
        this.properties = properties;
    }

    public List<DocumentChunk> chunkDocument(Document document) {
        String content = document.getContent() == null ? "" : document.getContent();
        int chunkSize = Math.max(1, properties.getChunkSize());
        int overlapSize = Math.max(0, Math.min(properties.getOverlapSize(), chunkSize - 1));
        List<DocumentChunk> chunks = new ArrayList<>();

        if (content.isBlank()) {
            chunks.add(toChunk(document, 0, content));
            return chunks;
        }

        int start = 0;
        int index = 0;
        while (start < content.length()) {
            int end = Math.min(content.length(), start + chunkSize);
            end = chooseNaturalBoundary(content, start, end);
            chunks.add(toChunk(document, index, content.substring(start, end).trim()));
            if (end >= content.length()) {
                break;
            }
            start = chooseNaturalStart(content, start, Math.max(end - overlapSize, start + 1));
            index++;
        }
        return chunks;
    }

    @Transactional
    public void rebuildChunks(UUID documentId) {
        Document document = documentRepository.findById(documentId)
                .orElseThrow(() -> new DocumentNotFoundException(documentId));
        log.info("Rebuilding chunks for document {}", documentId);
        documentChunkRepository.deleteByDocumentId(documentId);
        documentChunkRepository.flush();
        List<DocumentChunk> savedChunks = documentChunkRepository.saveAllAndFlush(chunkDocument(document));
        List<float[]> embeddings = embeddingService.embedBatch(savedChunks.stream().map(DocumentChunk::getContent).toList());
        for (int i = 0; i < savedChunks.size(); i++) {
            vectorSearchRepository.updateEmbedding(savedChunks.get(i).getId(), embeddings.get(i));
        }
        // TODO metrics: record embedding latency, chunk count, and indexing latency.
        log.info("Rebuilt {} chunks for document {}", savedChunks.size(), documentId);
    }

    @Transactional
    public void deleteChunksByDocumentId(UUID documentId) {
        log.info("Deleting chunks for document {}", documentId);
        documentChunkRepository.deleteByDocumentId(documentId);
    }

    @Transactional
    public void rebuildAllChunks() {
        log.info("Rebuilding chunks for all documents");
        documentRepository.findAll().forEach(document -> rebuildChunks(document.getId()));
    }

    private DocumentChunk toChunk(Document document, int index, String content) {
        DocumentChunk chunk = new DocumentChunk();
        chunk.setDocumentId(document.getId());
        chunk.setSpaceId(document.getCategory().getSpace().getId());
        chunk.setCategoryId(document.getCategory().getId());
        chunk.setChunkIndex(index);
        chunk.setTitle(document.getTitle());
        chunk.setContent(content);
        chunk.setSpaceName(document.getCategory().getSpace().getName());
        chunk.setCategoryName(document.getCategory().getName());
        return chunk;
    }

    private int chooseNaturalBoundary(String content, int start, int end) {
        if (end >= content.length()) {
            return end;
        }
        int searchFrom = Math.max(start, end - 300);
        int paragraph = content.lastIndexOf("\n\n", end);
        if (paragraph > searchFrom) {
            return paragraph;
        }
        int sentence = Math.max(lastSentenceBoundary(content, end), content.lastIndexOf("\n", end));
        if (sentence > searchFrom) {
            return sentence + 1;
        }
        return end;
    }

    private int lastSentenceBoundary(String content, int end) {
        int period = content.lastIndexOf(". ", end);
        int question = content.lastIndexOf("? ", end);
        int exclamation = content.lastIndexOf("! ", end);
        return Math.max(period, Math.max(question, exclamation));
    }

    private int chooseNaturalStart(String content, int previousStart, int rawStart) {
        int start = Math.max(rawStart, previousStart + 1);
        if (start >= content.length()) {
            return content.length();
        }
        if (isWordBoundary(content, start)) {
            return skipWhitespace(content, start);
        }

        int searchFrom = Math.max(previousStart + 1, start - 100);
        for (int i = start; i > searchFrom; i--) {
            if (isWordBoundary(content, i)) {
                return skipWhitespace(content, i);
            }
        }

        int searchTo = Math.min(content.length(), start + 100);
        for (int i = start + 1; i < searchTo; i++) {
            if (isWordBoundary(content, i)) {
                return skipWhitespace(content, i);
            }
        }

        return start;
    }

    private boolean isWordBoundary(String content, int index) {
        return index <= 0
                || index >= content.length()
                || Character.isWhitespace(content.charAt(index - 1))
                || Character.isWhitespace(content.charAt(index));
    }

    private int skipWhitespace(String content, int index) {
        int result = index;
        while (result < content.length() && Character.isWhitespace(content.charAt(result))) {
            result++;
        }
        return result;
    }
}
