package com.company.docs.dto;

import com.company.docs.entity.DocumentStatus;
import java.time.LocalDateTime;
import java.util.UUID;

public record DocumentResponse(
        UUID id,
        String title,
        UUID spaceId,
        String spaceName,
        UUID categoryId,
        String categoryName,
        String content,
        DocumentStatus status,
        String author,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
