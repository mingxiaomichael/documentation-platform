package com.company.docs.repository;

import com.company.docs.entity.Space;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SpaceRepository extends JpaRepository<Space, UUID> {

    List<Space> findAllByOrderByNameAsc();
}
