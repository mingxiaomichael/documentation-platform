package com.company.docs.search.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

public record RagAnswerRequest(
        @NotBlank(message = "question cannot be blank")
        String question,
        String docType,
        @Min(value = 1, message = "topK must be between 1 and 50")
        @Max(value = 50, message = "topK must be between 1 and 50")
        Integer topK
) {
}
