package com.company.docs.search.controller;

import com.company.docs.search.service.DocumentChunkService;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/search")
public class SearchAdminController {

    private final DocumentChunkService documentChunkService;

    public SearchAdminController(DocumentChunkService documentChunkService) {
        this.documentChunkService = documentChunkService;
    }

    @PostMapping("/reindex/{documentId}")
    public ResponseEntity<Void> reindexDocument(@PathVariable UUID documentId) {
        documentChunkService.rebuildChunks(documentId);
        return ResponseEntity.accepted().build();
    }

    @PostMapping("/reindex-all")
    public ResponseEntity<Void> reindexAllDocuments() {
        documentChunkService.rebuildAllChunks();
        return ResponseEntity.accepted().build();
    }
}
