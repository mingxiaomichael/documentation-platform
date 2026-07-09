package com.company.docs.search.service.rag;

import com.company.docs.search.config.RagProperties;
import com.company.docs.search.dto.CitationDto;
import com.company.docs.search.dto.RagAnswerRequest;
import com.company.docs.search.dto.RagAnswerResponse;
import com.company.docs.search.dto.SemanticSearchRequest;
import com.company.docs.search.dto.SemanticSearchResultDto;
import com.company.docs.search.security.DocumentPermissionService;
import com.company.docs.search.service.HybridSearchService;
import com.company.docs.search.service.SearchValidationException;
import com.company.docs.search.service.SemanticSearchService;
import com.company.docs.search.service.llm.LlmClient;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class RagService {

    private static final Logger log = LoggerFactory.getLogger(RagService.class);

    private final HybridSearchService hybridSearchService;
    private final PromptBuilder promptBuilder;
    private final LlmClient llmClient;
    private final DocumentPermissionService permissionService;
    private final RagProperties properties;

    public RagService(
            HybridSearchService hybridSearchService,
            PromptBuilder promptBuilder,
            LlmClient llmClient,
            DocumentPermissionService permissionService,
            RagProperties properties
    ) {
        this.hybridSearchService = hybridSearchService;
        this.promptBuilder = promptBuilder;
        this.llmClient = llmClient;
        this.permissionService = permissionService;
        this.properties = properties;
    }

    public RagAnswerResponse answer(RagAnswerRequest request) {
        if (!StringUtils.hasText(request.question())) {
            throw new SearchValidationException("question cannot be blank");
        }
        int topK = SemanticSearchService.validateTopK(request.topK() == null ? properties.getTopK() : request.topK());
        log.info("Generating RAG answer with topK {}", topK);
        List<SemanticSearchResultDto> chunks = hybridSearchService.search(new SemanticSearchRequest(
                request.question(),
                request.docType(),
                topK
        )).results().stream()
                .filter(result -> permissionService.canRead(null, result.documentId()))
                .toList();

        Map<Long, SemanticSearchResultDto> deduped = new LinkedHashMap<>();
        for (SemanticSearchResultDto chunk : chunks) {
            deduped.putIfAbsent(chunk.chunkId(), chunk);
        }
        List<SemanticSearchResultDto> contextChunks = List.copyOf(deduped.values());
        if (contextChunks.isEmpty()) {
            return new RagAnswerResponse("I do not know based on the available documentation.", List.of());
        }

        String prompt = promptBuilder.build(request.question(), contextChunks);
        String answer = llmClient.generate(prompt);
        List<CitationDto> citations = contextChunks.stream()
                .map(chunk -> new CitationDto(chunk.documentId(), chunk.chunkId(), chunk.title(), chunk.chunkIndex()))
                .toList();
        // TODO metrics: record RAG latency and LLM latency.
        return new RagAnswerResponse(answer, citations);
    }
}
