package com.company.docs.service;

import com.company.docs.dto.CategoryResponse;
import com.company.docs.dto.CreateCategoryRequest;
import com.company.docs.dto.UpdateCategoryRequest;
import com.company.docs.entity.Category;
import com.company.docs.entity.Space;
import com.company.docs.exception.ResourceNotFoundException;
import com.company.docs.repository.CategoryRepository;
import com.company.docs.repository.SpaceRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final SpaceRepository spaceRepository;

    public CategoryService(CategoryRepository categoryRepository, SpaceRepository spaceRepository) {
        this.categoryRepository = categoryRepository;
        this.spaceRepository = spaceRepository;
    }

    @Transactional
    public UUID createCategory(CreateCategoryRequest request) {
        Space space = findSpace(request.spaceId());
        Category category = new Category();
        category.setSpace(space);
        category.setName(request.name());
        category.setDescription(request.description());
        return categoryRepository.save(category).getId();
    }

    public CategoryResponse getCategory(UUID id) {
        return toResponse(findCategory(id));
    }

    public List<CategoryResponse> listCategories(UUID spaceId) {
        if (spaceId == null) {
            return categoryRepository.findAll().stream().map(this::toResponse).toList();
        }
        return categoryRepository.findBySpaceIdOrderByNameAsc(spaceId).stream().map(this::toResponse).toList();
    }

    @Transactional
    public CategoryResponse updateCategory(UUID id, UpdateCategoryRequest request) {
        Category category = findCategory(id);
        category.setSpace(findSpace(request.spaceId()));
        category.setName(request.name());
        category.setDescription(request.description());
        return toResponse(categoryRepository.saveAndFlush(category));
    }

    @Transactional
    public void deleteCategory(UUID id) {
        categoryRepository.delete(findCategory(id));
    }

    private Space findSpace(UUID id) {
        return spaceRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("SPACE", id));
    }

    private Category findCategory(UUID id) {
        return categoryRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("CATEGORY", id));
    }

    private CategoryResponse toResponse(Category category) {
        return new CategoryResponse(
                category.getId(),
                category.getSpace().getId(),
                category.getSpace().getName(),
                category.getName(),
                category.getDescription(),
                category.getCreatedAt(),
                category.getUpdatedAt()
        );
    }
}
