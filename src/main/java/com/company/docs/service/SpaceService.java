package com.company.docs.service;

import com.company.docs.dto.CreateSpaceRequest;
import com.company.docs.dto.SpaceResponse;
import com.company.docs.dto.UpdateSpaceRequest;
import com.company.docs.entity.Space;
import com.company.docs.exception.ResourceNotFoundException;
import com.company.docs.repository.SpaceRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class SpaceService {

    private final SpaceRepository spaceRepository;

    public SpaceService(SpaceRepository spaceRepository) {
        this.spaceRepository = spaceRepository;
    }

    @Transactional
    public UUID createSpace(CreateSpaceRequest request) {
        Space space = new Space();
        space.setName(request.name());
        space.setDescription(request.description());
        return spaceRepository.save(space).getId();
    }

    public SpaceResponse getSpace(UUID id) {
        return toResponse(findSpace(id));
    }

    public List<SpaceResponse> listSpaces() {
        return spaceRepository.findAllByOrderByNameAsc().stream().map(this::toResponse).toList();
    }

    @Transactional
    public SpaceResponse updateSpace(UUID id, UpdateSpaceRequest request) {
        Space space = findSpace(id);
        space.setName(request.name());
        space.setDescription(request.description());
        return toResponse(spaceRepository.saveAndFlush(space));
    }

    @Transactional
    public void deleteSpace(UUID id) {
        spaceRepository.delete(findSpace(id));
    }

    private Space findSpace(UUID id) {
        return spaceRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("SPACE", id));
    }

    private SpaceResponse toResponse(Space space) {
        return new SpaceResponse(
                space.getId(),
                space.getName(),
                space.getDescription(),
                space.getCreatedAt(),
                space.getUpdatedAt()
        );
    }
}
