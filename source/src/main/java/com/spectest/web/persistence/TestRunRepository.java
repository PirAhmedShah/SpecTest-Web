package com.spectest.web.persistence;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TestRunRepository extends JpaRepository<TestRun, Long> {
    List<TestRun> findByWorkspaceIdOrderByStartedAtDesc(Long workspaceId);
}
