package com.company.docs.search.graphql;

import com.company.docs.search.dto.RagAnswerRequest;
import com.company.docs.search.dto.RagAnswerResponse;
import com.company.docs.search.dto.SemanticSearchRequest;
import com.company.docs.search.dto.SemanticSearchResultDto;
import com.company.docs.search.service.HybridSearchService;
import com.company.docs.search.service.SemanticSearchService;
import com.company.docs.search.service.rag.RagService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.stereotype.Controller;
import org.springframework.validation.annotation.Validated;

@Controller
@Validated
public class SearchGraphqlController {

    private final SemanticSearchService semanticSearchService;
    private final HybridSearchService hybridSearchService;
    private final RagService ragService;

    public SearchGraphqlController(
            SemanticSearchService semanticSearchService,
            HybridSearchService hybridSearchService,
            RagService ragService
    ) {
        this.semanticSearchService = semanticSearchService;
        this.hybridSearchService = hybridSearchService;
        this.ragService = ragService;
    }

    @QueryMapping
    public List<SemanticSearchResultDto> semanticSearch(@Valid @Argument("input") SemanticSearchRequest request) {
        return semanticSearchService.search(request).results();
    }

    @QueryMapping
    public List<SemanticSearchResultDto> hybridSearch(@Valid @Argument("input") SemanticSearchRequest request) {
        return hybridSearchService.search(request).results();
    }

    @QueryMapping
    public RagAnswerResponse askDocumentBot(@Valid @Argument("input") RagAnswerRequest request) {
        return ragService.answer(request);
    }
}
