package com.company.docs.controller;

import com.company.docs.dto.CreateSpaceRequest;
import com.company.docs.dto.DocumentIdResponse;
import com.company.docs.dto.SpaceResponse;
import com.company.docs.dto.UpdateSpaceRequest;
import com.company.docs.service.SpaceService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/spaces")
public class SpaceController {

    private final SpaceService spaceService;

    public SpaceController(SpaceService spaceService) {
        this.spaceService = spaceService;
    }

    @PostMapping
    public ResponseEntity<DocumentIdResponse> createSpace(@Valid @RequestBody CreateSpaceRequest request) {
        UUID id = spaceService.createSpace(request);
        return ResponseEntity.created(URI.create("/api/spaces/" + id)).body(new DocumentIdResponse(id));
    }

    @GetMapping("/{id}")
    public ResponseEntity<SpaceResponse> getSpace(@PathVariable UUID id) {
        return ResponseEntity.ok(spaceService.getSpace(id));
    }

    @GetMapping
    public ResponseEntity<List<SpaceResponse>> listSpaces() {
        return ResponseEntity.ok(spaceService.listSpaces());
    }

    @PutMapping("/{id}")
    public ResponseEntity<SpaceResponse> updateSpace(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateSpaceRequest request
    ) {
        return ResponseEntity.ok(spaceService.updateSpace(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteSpace(@PathVariable UUID id) {
        spaceService.deleteSpace(id);
        return ResponseEntity.noContent().build();
    }
}
