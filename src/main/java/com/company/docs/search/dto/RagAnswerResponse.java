package com.company.docs.search.dto;

import java.util.List;

public record RagAnswerResponse(
        String answer,
        List<CitationDto> citations
) {
}
