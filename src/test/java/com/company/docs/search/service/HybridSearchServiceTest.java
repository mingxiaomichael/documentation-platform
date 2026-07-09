package com.company.docs.search.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.company.docs.search.config.HybridSearchProperties;
import com.company.docs.search.dto.SemanticSearchRequest;
import com.company.docs.search.dto.SemanticSearchResponse;
import com.company.docs.search.dto.SemanticSearchResultDto;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

class HybridSearchServiceTest {

    @Test
    void mergesScoresAndSortsByFinalScore() {
        SemanticSearchService semanticSearchService = Mockito.mock(SemanticSearchService.class);
        KeywordSearchService keywordSearchService = Mockito.mock(KeywordSearchService.class);
        HybridSearchProperties properties = new HybridSearchProperties();
        HybridSearchService service = new HybridSearchService(semanticSearchService, keywordSearchService, properties);
        UUID documentId = UUID.randomUUID();
        SemanticSearchRequest request = new SemanticSearchRequest("rollback", null, 10);

        SemanticSearchResultDto semanticOnly = result(documentId, 1L, 0.9, 0.0);
        SemanticSearchResultDto keywordBoosted = result(documentId, 2L, 0.4, 10.0);
        when(semanticSearchService.search(Mockito.any())).thenReturn(new SemanticSearchResponse(List.of(semanticOnly, keywordBoosted)));
        when(keywordSearchService.search("rollback", null, 30)).thenReturn(List.of(keywordBoosted));

        List<SemanticSearchResultDto> results = service.search(request).results();

        assertThat(results).hasSize(2);
        assertThat(results.get(0).chunkId()).isEqualTo(2L);
        assertThat(results.get(0).finalScore()).isCloseTo(0.64, org.assertj.core.data.Offset.offset(0.001));
    }

    private SemanticSearchResultDto result(UUID documentId, Long chunkId, double semanticScore, double keywordScore) {
        return new SemanticSearchResultDto(
                documentId,
                chunkId,
                0,
                "Deployment Guide",
                "Rollback steps",
                "DEPLOYMENT",
                semanticScore,
                keywordScore,
                semanticScore
        );
    }
}
