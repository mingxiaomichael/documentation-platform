package com.company.docs.search.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

public record SemanticSearchRequest(
        @NotBlank(message = "query cannot be blank")
        String query,
        String docType,
        @Min(value = 1, message = "topK must be between 1 and 50")
        @Max(value = 50, message = "topK must be between 1 and 50")
        Integer topK
) {
    public int resolvedTopK() {
        return topK == null ? 10 : topK;
    }
}
