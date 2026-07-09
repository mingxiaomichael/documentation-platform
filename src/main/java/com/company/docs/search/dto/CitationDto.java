package com.company.docs.search.dto;

import java.util.UUID;

public record CitationDto(
        UUID documentId,
        Long chunkId,
        String title,
        Integer chunkIndex
) {
}
