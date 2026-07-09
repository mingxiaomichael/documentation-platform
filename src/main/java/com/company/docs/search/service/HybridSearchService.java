package com.company.docs.search.service;

import com.company.docs.search.config.HybridSearchProperties;
import com.company.docs.search.dto.SemanticSearchRequest;
import com.company.docs.search.dto.SemanticSearchResponse;
import com.company.docs.search.dto.SemanticSearchResultDto;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class HybridSearchService {

    private static final Logger log = LoggerFactory.getLogger(HybridSearchService.class);

    private final SemanticSearchService semanticSearchService;
    private final KeywordSearchService keywordSearchService;
    private final HybridSearchProperties properties;

    public HybridSearchService(
            SemanticSearchService semanticSearchService,
            KeywordSearchService keywordSearchService,
            HybridSearchProperties properties
    ) {
        this.semanticSearchService = semanticSearchService;
        this.keywordSearchService = keywordSearchService;
        this.properties = properties;
    }

    public SemanticSearchResponse search(SemanticSearchRequest request) {
        SemanticSearchService.validateQuery(request.query());
        int topK = SemanticSearchService.validateTopK(request.resolvedTopK());
        int candidateK = Math.min(50, topK * 3);
        log.info("Running hybrid search with topK {}", topK);

        List<SemanticSearchResultDto> semanticResults = semanticSearchService
                .search(new SemanticSearchRequest(request.query(), request.docType(), candidateK))
                .results();
        List<SemanticSearchResultDto> keywordResults = keywordSearchService
                .search(request.query(), request.docType(), candidateK);

        Map<Long, MutableScore> scores = new HashMap<>();
        for (SemanticSearchResultDto result : semanticResults) {
            scores.computeIfAbsent(result.chunkId(), ignored -> new MutableScore(result)).semanticScore = result.similarity();
        }
        double maxKeyword = keywordResults.stream().mapToDouble(SemanticSearchResultDto::keywordScore).max().orElse(0.0);
        for (SemanticSearchResultDto result : keywordResults) {
            MutableScore score = scores.computeIfAbsent(result.chunkId(), ignored -> new MutableScore(result));
            score.keywordScore = maxKeyword == 0.0 ? 0.0 : result.keywordScore() / maxKeyword;
        }

        List<SemanticSearchResultDto> results = scores.values().stream()
                .map(this::toResult)
                .sorted(Comparator.comparingDouble(SemanticSearchResultDto::finalScore).reversed())
                .limit(topK)
                .toList();
        // TODO metrics: record hybrid ranker latency.
        return new SemanticSearchResponse(results);
    }

    private SemanticSearchResultDto toResult(MutableScore score) {
        double finalScore = properties.getKeywordWeight() * score.keywordScore
                + properties.getSemanticWeight() * score.semanticScore;
        SemanticSearchResultDto result = score.result;
        return new SemanticSearchResultDto(
                result.documentId(),
                result.chunkId(),
                result.chunkIndex(),
                result.title(),
                result.content(),
                result.docType(),
                score.semanticScore,
                score.keywordScore,
                finalScore
        );
    }

    private static final class MutableScore {
        private final SemanticSearchResultDto result;
        private double semanticScore;
        private double keywordScore;

        private MutableScore(SemanticSearchResultDto result) {
            this.result = result;
        }
    }
}
