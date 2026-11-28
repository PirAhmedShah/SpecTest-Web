package com.spectest.web.service;

import com.spectest.web.importer.SafeZipImportService;
import com.spectest.web.parser.JavaAstInventoryService;
import com.spectest.web.persistence.AppUser;
import com.spectest.web.persistence.AppUserRepository;
import com.spectest.web.persistence.Workspace;
import com.spectest.web.persistence.WorkspaceRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import org.hibernate.Hibernate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WorkspaceService {

    private static final int MAX_NAME_LENGTH = 150;

    private final WorkspaceRepository workspaceRepository;
    private final AppUserRepository userRepository;
    private final SafeZipImportService zipImportService;
    private final JavaAstInventoryService astInventoryService;

    public WorkspaceService(
            WorkspaceRepository workspaceRepository,
            AppUserRepository userRepository,
            SafeZipImportService zipImportService,
            JavaAstInventoryService astInventoryService) {
        this.workspaceRepository = workspaceRepository;
        this.userRepository = userRepository;
        this.zipImportService = zipImportService;
        this.astInventoryService = astInventoryService;
    }

    @Transactional(readOnly = true)
    public List<Workspace> listAccessibleWorkspaces(Long userId) {
        List<Workspace> workspaces = workspaceRepository.findAccessibleByUser(userId);
        workspaces.forEach(w -> Hibernate.initialize(w.getOwner()));
        return workspaces;
    }

    @Transactional(readOnly = true)
    public Workspace getAccessibleWorkspace(Long workspaceId, Long userId, boolean isAdmin) {
        Workspace workspace = workspaceRepository.findById(workspaceId)
            .orElseThrow(() -> new NotFoundException("Workspace not found."));
        Long ownerId = workspace.getOwner().getId();
        Hibernate.initialize(workspace.getOwner());
        if (isAdmin || ownerId.equals(userId) || workspace.isSharedDemo()) {
            return workspace;
        }
        throw new ResourceAccessException("You do not have access to this workspace.");
    }

    @Transactional(readOnly = true)
    public Workspace getOwnedOrAdminWorkspace(Long workspaceId, Long userId, boolean isAdmin) {
        Workspace workspace = workspaceRepository.findById(workspaceId)
            .orElseThrow(() -> new NotFoundException("Workspace not found."));
        Long ownerId = workspace.getOwner().getId();
        Hibernate.initialize(workspace.getOwner());
        if (isAdmin || ownerId.equals(userId)) {
            return workspace;
        }
        throw new ResourceAccessException("You do not have permission to modify this workspace.");
    }

    @Transactional(noRollbackFor = AstParseException.class)
    public Workspace createAndImportWorkspace(Long ownerId, String name, byte[] zipBytes) {
        if (name == null || name.isBlank()) {
            throw new ValidationException("Workspace name is required.");
        }
        String trimmedName = name.trim();
        if (trimmedName.length() > MAX_NAME_LENGTH) {
            throw new ValidationException("Workspace name must not exceed " + MAX_NAME_LENGTH + " characters.");
        }

        AppUser owner = userRepository.findById(ownerId)
            .orElseThrow(() -> new NotFoundException("Owner user not found."));

        String slug = toSlug(trimmedName);
        SafeZipImportService.ImportResult importResult = zipImportService.importProjectZip(slug, zipBytes);

        Workspace workspace = new Workspace();
        workspace.setOwner(owner);
        workspace.setName(trimmedName);
        workspace.setRootPath(importResult.rootPath());
        workspace.setSourceHash(importResult.sha256Hash());
        workspace.setState(Workspace.State.IMPORTED);
        workspace.setSharedDemo(false);
        Workspace saved = workspaceRepository.save(workspace);

        try {
            astInventoryService.scanProject(Path.of(importResult.rootPath()));
            saved.setState(Workspace.State.PARSED);
            return workspaceRepository.save(saved);
        } catch (AstParseException ex) {
            saved.setState(Workspace.State.ERROR);
            workspaceRepository.save(saved);
            throw ex;
        }
    }

    @Transactional(noRollbackFor = AstParseException.class)
    public Workspace rescanWorkspace(Long workspaceId, Long userId, boolean isAdmin) {
        Workspace workspace = getOwnedOrAdminWorkspace(workspaceId, userId, isAdmin);
        Path rootPath = Path.of(workspace.getRootPath());
        if (!Files.isDirectory(rootPath)) {
            throw new ValidationException("Workspace source directory is not present on disk.");
        }
        try {
            astInventoryService.scanProject(rootPath);
            workspace.setState(Workspace.State.PARSED);
            return workspaceRepository.save(workspace);
        } catch (AstParseException ex) {
            workspace.setState(Workspace.State.ERROR);
            workspaceRepository.save(workspace);
            throw ex;
        }
    }

    public JavaAstInventoryService.InventoryResult loadInventorySafely(Workspace workspace) {
        Path rootPath = Path.of(workspace.getRootPath());
        if (workspace.isSharedDemo() && !Files.isDirectory(rootPath)) {
            return new JavaAstInventoryService.InventoryResult(List.of(), 0);
        }
        if (!Files.isDirectory(rootPath)) {
            return new JavaAstInventoryService.InventoryResult(List.of(), 0);
        }
        try {
            return astInventoryService.scanProject(rootPath);
        } catch (AstParseException ex) {
            return new JavaAstInventoryService.InventoryResult(List.of(), 0);
        }
    }

    @Transactional
    public void deleteWorkspace(Long workspaceId, Long userId, boolean isAdmin) {
        Workspace workspace = getOwnedOrAdminWorkspace(workspaceId, userId, isAdmin);
        workspaceRepository.delete(workspace);
    }

    private String toSlug(String rawName) {
        String slug = rawName.toLowerCase(Locale.ROOT)
            .replaceAll("[^a-z0-9]+", "-")
            .replaceAll("^-+|-+$", "");
        return slug.isEmpty() ? "workspace" : slug;
    }
}
