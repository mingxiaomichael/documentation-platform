package com.company.docs.search.service;

import com.company.docs.search.dto.SemanticSearchRequest;
import com.company.docs.search.dto.SemanticSearchResponse;
import com.company.docs.search.dto.SemanticSearchResultDto;
import com.company.docs.search.repository.VectorSearchRepository;
import com.company.docs.search.security.DocumentPermissionService;
import com.company.docs.search.service.embedding.EmbeddingService;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class SemanticSearchService {

    private static final Logger log = LoggerFactory.getLogger(SemanticSearchService.class);

    private final EmbeddingService embeddingService;
    private final VectorSearchRepository vectorSearchRepository;
    private final DocumentPermissionService permissionService;

    public SemanticSearchService(
            EmbeddingService embeddingService,
            VectorSearchRepository vectorSearchRepository,
            DocumentPermissionService permissionService
    ) {
        this.embeddingService = embeddingService;
        this.vectorSearchRepository = vectorSearchRepository;
        this.permissionService = permissionService;
    }

    public SemanticSearchResponse search(SemanticSearchRequest request) {
        validateQuery(request.query());
        int topK = validateTopK(request.resolvedTopK());
        log.info("Running semantic search with topK {}", topK);
        float[] embedding = embeddingService.embed(request.query());
        List<SemanticSearchResultDto> results = vectorSearchRepository
                .searchSimilar(embedding, normalize(request.docType()), topK)
                .stream()
                .filter(result -> permissionService.canRead(null, result.documentId()))
                .toList();
        // TODO metrics: record semantic search latency and vector search latency.
        return new SemanticSearchResponse(results);
    }

    public static void validateQuery(String query) {
        if (!StringUtils.hasText(query)) {
            throw new SearchValidationException("query cannot be blank");
        }
    }

    public static int validateTopK(Integer topK) {
        int resolved = topK == null ? 10 : topK;
        if (resolved < 1 || resolved > 50) {
            throw new SearchValidationException("topK must be between 1 and 50");
        }
        return resolved;
    }

    private String normalize(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
