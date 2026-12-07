package com.company.docs.mapper;

import com.company.docs.dto.CreateDocumentRequest;
import com.company.docs.dto.DocumentResponse;
import com.company.docs.dto.UpdateDocumentRequest;
import com.company.docs.entity.Category;
import com.company.docs.entity.Document;
import org.springframework.stereotype.Component;

@Component
public class DocumentMapper {

    public Document toEntity(CreateDocumentRequest request, Category category) {
        Document document = new Document();
        document.setTitle(request.title());
        document.setCategory(category);
        document.setContent(request.content());
        document.setStatus(request.status());
        document.setAuthor(request.author());
        return document;
    }

    public void updateEntity(Document document, UpdateDocumentRequest request, Category category) {
        document.setTitle(request.title());
        document.setCategory(category);
        document.setContent(request.content());
        document.setStatus(request.status());
        document.setAuthor(request.author());
    }

    public DocumentResponse toResponse(Document document) {
        Category category = document.getCategory();
        return new DocumentResponse(
                document.getId(),
                document.getTitle(),
                category.getSpace().getId(),
                category.getSpace().getName(),
                category.getId(),
                category.getName(),
                document.getContent(),
                document.getStatus(),
                document.getAuthor(),
                document.getCreatedAt(),
                document.getUpdatedAt()
        );
    }
}
