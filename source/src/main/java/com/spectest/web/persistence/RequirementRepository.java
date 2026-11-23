package com.spectest.web.persistence;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RequirementRepository extends JpaRepository<Requirement, Long> {
    List<Requirement> findByWorkspaceIdOrderByExternalKeyAsc(Long workspaceId);
    long countByWorkspaceId(Long workspaceId);
}
