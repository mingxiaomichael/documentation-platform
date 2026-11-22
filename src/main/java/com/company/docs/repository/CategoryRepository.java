package com.company.docs.repository;

import com.company.docs.entity.Category;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CategoryRepository extends JpaRepository<Category, UUID> {

    @EntityGraph(attributePaths = "space")
    List<Category> findBySpaceIdOrderByNameAsc(UUID spaceId);
}
