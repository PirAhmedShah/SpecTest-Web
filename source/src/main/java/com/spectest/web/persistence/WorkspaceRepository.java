package com.spectest.web.persistence;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface WorkspaceRepository extends JpaRepository<Workspace, Long> {
    @Query("SELECT w FROM Workspace w WHERE w.owner.id = :ownerId OR w.sharedDemo = true ORDER BY w.createdAt DESC")
    List<Workspace> findAccessibleByUser(@Param("ownerId") Long ownerId);
}
