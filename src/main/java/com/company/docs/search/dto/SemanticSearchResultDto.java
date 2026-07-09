package com.company.docs.search.dto;

import java.util.UUID;

public record SemanticSearchResultDto(
        UUID documentId,
        Long chunkId,
        Integer chunkIndex,
        String title,
        String content,
        String docType,
        double similarity,
        double keywordScore,
        double finalScore
) {
}
