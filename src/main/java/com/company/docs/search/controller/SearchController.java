package com.company.docs.search.controller;

import com.company.docs.search.dto.RagAnswerRequest;
import com.company.docs.search.dto.RagAnswerResponse;
import com.company.docs.search.dto.SemanticSearchRequest;
import com.company.docs.search.dto.SemanticSearchResponse;
import com.company.docs.search.service.HybridSearchService;
import com.company.docs.search.service.SemanticSearchService;
import com.company.docs.search.service.rag.RagService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class SearchController {

    private final SemanticSearchService semanticSearchService;
    private final HybridSearchService hybridSearchService;
    private final RagService ragService;

    public SearchController(
            SemanticSearchService semanticSearchService,
            HybridSearchService hybridSearchService,
            RagService ragService
    ) {
        this.semanticSearchService = semanticSearchService;
        this.hybridSearchService = hybridSearchService;
        this.ragService = ragService;
    }

    @PostMapping("/search/semantic")
    public ResponseEntity<SemanticSearchResponse> semanticSearch(@Valid @RequestBody SemanticSearchRequest request) {
        return ResponseEntity.ok(semanticSearchService.search(request));
    }

    @PostMapping("/search/hybrid")
    public ResponseEntity<SemanticSearchResponse> hybridSearch(@Valid @RequestBody SemanticSearchRequest request) {
        return ResponseEntity.ok(hybridSearchService.search(request));
    }

    @PostMapping("/rag/answer")
    public ResponseEntity<RagAnswerResponse> answer(@Valid @RequestBody RagAnswerRequest request) {
        return ResponseEntity.ok(ragService.answer(request));
    }
}
