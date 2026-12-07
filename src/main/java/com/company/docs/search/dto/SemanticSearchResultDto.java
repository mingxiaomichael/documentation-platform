package com.company.docs.search.dto;

import java.util.UUID;

public record SemanticSearchResultDto(
        UUID documentId,
        Long chunkId,
        Integer chunkIndex,
        String title,
        String content,
        UUID spaceId,
        String spaceName,
        UUID categoryId,
        String categoryName,
        double similarity,
        double keywordScore,
        double finalScore
) {
}
