package com.spectest.web.service;

import com.spectest.web.persistence.Requirement;
import com.spectest.web.persistence.RequirementRepository;
import com.spectest.web.persistence.Workspace;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.hibernate.Hibernate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RequirementService {

    private static final Pattern REQ_KEY_PATTERN = Pattern.compile("^REQ-(\\d+)$");

    private final RequirementRepository requirementRepository;
    private final WorkspaceService workspaceService;

    public RequirementService(RequirementRepository requirementRepository, WorkspaceService workspaceService) {
        this.requirementRepository = requirementRepository;
        this.workspaceService = workspaceService;
    }

    @Transactional(readOnly = true)
    public List<Requirement> listByWorkspace(Long workspaceId, Long userId, boolean isAdmin) {
        workspaceService.getAccessibleWorkspace(workspaceId, userId, isAdmin);
        return requirementRepository.findByWorkspaceIdOrderByExternalKeyAsc(workspaceId);
    }

    @Transactional(readOnly = true)
    public Requirement getRequirement(Long reqId, Long userId, boolean isAdmin) {
        Requirement requirement = requirementRepository.findById(reqId)
            .orElseThrow(() -> new NotFoundException("Requirement not found."));
        workspaceService.getAccessibleWorkspace(requirement.getWorkspace().getId(), userId, isAdmin);
        Hibernate.initialize(requirement.getWorkspace());
        return requirement;
    }

    @Transactional
    public Requirement createRequirement(
            Long workspaceId,
            Long userId,
            boolean isAdmin,
            String title,
            String statement,
            String targetClass,
            String targetMethod) {
        Workspace workspace = workspaceService.getOwnedOrAdminWorkspace(workspaceId, userId, isAdmin);
        validateFields(title, statement, targetClass, targetMethod);

        String externalKey = nextExternalKey(workspaceId);
        Requirement requirement = new Requirement();
        requirement.setWorkspace(workspace);
        requirement.setExternalKey(externalKey);
        requirement.setTitle(title.trim());
        requirement.setStatement(statement.trim());
        requirement.setTargetClass(targetClass.trim());
        requirement.setTargetMethod(targetMethod.trim());
        return requirementRepository.save(requirement);
    }

    @Transactional
    public Requirement updateRequirement(
            Long reqId,
            Long userId,
            boolean isAdmin,
            String title,
            String statement,
            String targetClass,
            String targetMethod) {
        Requirement requirement = requirementRepository.findById(reqId)
            .orElseThrow(() -> new NotFoundException("Requirement not found."));
        workspaceService.getOwnedOrAdminWorkspace(requirement.getWorkspace().getId(), userId, isAdmin);
        validateFields(title, statement, targetClass, targetMethod);

        requirement.setTitle(title.trim());
        requirement.setStatement(statement.trim());
        requirement.setTargetClass(targetClass.trim());
        requirement.setTargetMethod(targetMethod.trim());
        return requirementRepository.save(requirement);
    }

    @Transactional
    public void deleteRequirement(Long reqId, Long userId, boolean isAdmin) {
        Requirement requirement = requirementRepository.findById(reqId)
            .orElseThrow(() -> new NotFoundException("Requirement not found."));
        workspaceService.getOwnedOrAdminWorkspace(requirement.getWorkspace().getId(), userId, isAdmin);
        requirementRepository.delete(requirement);
    }

    private String nextExternalKey(Long workspaceId) {
        List<Requirement> existing = requirementRepository.findByWorkspaceIdOrderByExternalKeyAsc(workspaceId);
        int maxNum = 0;
        for (Requirement req : existing) {
            if (req.getExternalKey() == null) {
                continue;
            }
            Matcher matcher = REQ_KEY_PATTERN.matcher(req.getExternalKey().trim());
            if (matcher.matches()) {
                int num = Integer.parseInt(matcher.group(1));
                if (num > maxNum) {
                    maxNum = num;
                }
            }
        }
        return String.format("REQ-%03d", maxNum + 1);
    }

    private void validateFields(String title, String statement, String targetClass, String targetMethod) {
        if (title == null || title.isBlank()) {
            throw new ValidationException("Requirement title is required.");
        }
        if (statement == null || statement.isBlank()) {
            throw new ValidationException("Requirement statement is required.");
        }
        if (targetClass == null || targetClass.isBlank()) {
            throw new ValidationException("Target class is required.");
        }
        if (targetMethod == null || targetMethod.isBlank()) {
            throw new ValidationException("Target method is required.");
        }
    }
}
