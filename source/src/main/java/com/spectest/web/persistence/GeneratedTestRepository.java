package com.spectest.web.persistence;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GeneratedTestRepository extends JpaRepository<GeneratedTest, Long> {
    List<GeneratedTest> findByInvariantId(Long invariantId);
    List<GeneratedTest> findByInvariantRequirementWorkspaceId(Long workspaceId);
}
