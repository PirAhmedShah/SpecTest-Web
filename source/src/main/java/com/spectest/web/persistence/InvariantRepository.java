package com.spectest.web.persistence;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InvariantRepository extends JpaRepository<Invariant, Long> {
    List<Invariant> findByRequirementIdOrderByCreatedAtDesc(Long requirementId);
    List<Invariant> findByRequirementWorkspaceIdAndStatus(Long workspaceId, Invariant.Status status);
}
