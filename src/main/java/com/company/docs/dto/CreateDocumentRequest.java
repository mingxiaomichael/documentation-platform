package com.company.docs.dto;

import com.company.docs.entity.DocumentStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record CreateDocumentRequest(
        @NotBlank @Size(max = 255) String title,
        @NotNull UUID categoryId,
        @NotBlank String content,
        @NotNull DocumentStatus status,
        @NotBlank @Size(max = 255) String author
) {
}
