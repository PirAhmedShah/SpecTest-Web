package com.spectest.web.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.spectest.web.ai.LlmProposal;
import com.spectest.web.generation.PropertyTemplateStrategy;
import com.spectest.web.parser.JavaAstInventoryService;
import com.spectest.web.persistence.AppUser;
import com.spectest.web.persistence.AppUserRepository;
import com.spectest.web.persistence.Invariant;
import com.spectest.web.persistence.InvariantRepository;
import com.spectest.web.persistence.Requirement;
import com.spectest.web.persistence.Workspace;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.hibernate.Hibernate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InvariantService {

    private final InvariantRepository invariantRepository;
    private final AppUserRepository userRepository;
    private final RequirementService requirementService;
    private final WorkspaceService workspaceService;
    private final ObjectMapper objectMapper;
    private final Map<Invariant.PropertyType, PropertyTemplateStrategy> strategies;

    public InvariantService(
            InvariantRepository invariantRepository,
            AppUserRepository userRepository,
            RequirementService requirementService,
            WorkspaceService workspaceService,
            ObjectMapper objectMapper,
            List<PropertyTemplateStrategy> strategyList) {
        this.invariantRepository = invariantRepository;
        this.userRepository = userRepository;
        this.requirementService = requirementService;
        this.workspaceService = workspaceService;
        this.objectMapper = objectMapper;
        this.strategies = new EnumMap<>(Invariant.PropertyType.class);
        for (PropertyTemplateStrategy strategy : strategyList) {
            this.strategies.put(strategy.supportedType(), strategy);
        }
    }

    @Transactional(readOnly = true)
    public List<Invariant> listByRequirement(Long reqId, Long userId, boolean isAdmin) {
        requirementService.getRequirement(reqId, userId, isAdmin);
        List<Invariant> list = invariantRepository.findByRequirementIdOrderByCreatedAtDesc(reqId);
        list.forEach(inv -> Hibernate.initialize(inv.getReviewedBy()));
        return list;
    }

    @Transactional(readOnly = true)
    public Invariant getInvariant(Long invId, Long userId, boolean isAdmin) {
        Invariant invariant = invariantRepository.findById(invId)
            .orElseThrow(() -> new NotFoundException("Invariant not found."));
        workspaceService.getAccessibleWorkspace(invariant.getRequirement().getWorkspace().getId(), userId, isAdmin);
        Hibernate.initialize(invariant.getRequirement());
        Hibernate.initialize(invariant.getReviewedBy());
        return invariant;
    }

    @Transactional
    public Invariant createManualInvariant(
            Long reqId,
            Long userId,
            boolean isAdmin,
            Invariant.PropertyType propertyType,
            String configJson,
            String rationale) {
        Requirement requirement = requirementService.getRequirement(reqId, userId, isAdmin);
        Workspace workspace = workspaceService.getOwnedOrAdminWorkspace(
            requirement.getWorkspace().getId(), userId, isAdmin);

        if (propertyType == null) {
            throw new ValidationException("Property type is required.");
        }
        if (rationale == null || rationale.isBlank()) {
            throw new ValidationException("Invariant rationale is required.");
        }
        String normalizedJson = validateJsonObject(configJson);

        if (propertyType != Invariant.PropertyType.MANUAL_ONLY) {
            PropertyTemplateStrategy strategy = strategies.get(propertyType);
            if (strategy != null) {
                JavaAstInventoryService.MethodSignature method = resolveMethodSignature(workspace, requirement);
                strategy.validateConfig(normalizedJson, method);
            }
        }

        Invariant invariant = new Invariant();
        invariant.setRequirement(requirement);
        invariant.setPropertyType(propertyType);
        invariant.setConfigJson(normalizedJson);
        invariant.setRationale(rationale.trim());
        invariant.setStatus(propertyType == Invariant.PropertyType.MANUAL_ONLY
            ? Invariant.Status.MANUAL_ONLY
            : Invariant.Status.DRAFT);
        return invariantRepository.save(invariant);
    }

    @Transactional
    public Invariant saveLlmProposal(Long reqId, Long userId, boolean isAdmin, LlmProposal proposal) {
        Requirement requirement = requirementService.getRequirement(reqId, userId, isAdmin);
        workspaceService.getOwnedOrAdminWorkspace(requirement.getWorkspace().getId(), userId, isAdmin);
        if (proposal == null) {
            throw new ValidationException("LLM proposal is required.");
        }

        Invariant invariant = new Invariant();
        invariant.setRequirement(requirement);
        invariant.setPropertyType(proposal.mappedPropertyType());
        invariant.setConfigJson(validateJsonObject(proposal.configJson()));
        invariant.setRationale(proposal.rationale().trim());
        boolean manualOnly = proposal.manualOnly()
            || proposal.mappedPropertyType() == Invariant.PropertyType.MANUAL_ONLY;
        invariant.setStatus(manualOnly ? Invariant.Status.MANUAL_ONLY : Invariant.Status.DRAFT);
        return invariantRepository.save(invariant);
    }

    @Transactional
    public Invariant reviewInvariant(Long invId, Long reviewerId, boolean isAdmin, Invariant.Status decision) {
        Invariant invariant = invariantRepository.findById(invId)
            .orElseThrow(() -> new NotFoundException("Invariant not found."));
        workspaceService.getOwnedOrAdminWorkspace(
            invariant.getRequirement().getWorkspace().getId(), reviewerId, isAdmin);

        if (decision == null || decision == Invariant.Status.DRAFT) {
            throw new ValidationException("Review decision must be APPROVED, REJECTED, or MANUAL_ONLY.");
        }
        if (decision == Invariant.Status.APPROVED
                && invariant.getPropertyType() == Invariant.PropertyType.MANUAL_ONLY) {
            throw new ValidationException("MANUAL_ONLY invariants cannot be approved for automated jqwik generation.");
        }

        AppUser reviewer = userRepository.findById(reviewerId)
            .orElseThrow(() -> new NotFoundException("Reviewer account not found."));
        invariant.setStatus(decision);
        invariant.setReviewedBy(reviewer);
        return invariantRepository.save(invariant);
    }

    @Transactional
    public void deleteInvariant(Long invId, Long userId, boolean isAdmin) {
        Invariant invariant = invariantRepository.findById(invId)
            .orElseThrow(() -> new NotFoundException("Invariant not found."));
        workspaceService.getOwnedOrAdminWorkspace(
            invariant.getRequirement().getWorkspace().getId(), userId, isAdmin);
        invariantRepository.delete(invariant);
    }

    private String validateJsonObject(String configJson) {
        if (configJson == null || configJson.isBlank()) {
            throw new ValidationException("Config JSON must be a valid JSON object.");
        }
        try {
            JsonNode node = objectMapper.readTree(configJson);
            if (!node.isObject()) {
                throw new ValidationException("Config JSON must be a JSON object.");
            }
            return objectMapper.writeValueAsString(node);
        } catch (JsonProcessingException ex) {
            throw new ValidationException("Config JSON is malformed.");
        }
    }

    private JavaAstInventoryService.MethodSignature resolveMethodSignature(
            Workspace workspace, Requirement requirement) {
        JavaAstInventoryService.InventoryResult inventory = workspaceService.loadInventorySafely(workspace);
        for (JavaAstInventoryService.ClassInventory cls : inventory.classes()) {
            if (cls.fullyQualifiedName().equals(requirement.getTargetClass())
                    || cls.simpleName().equals(requirement.getTargetClass())) {
                for (JavaAstInventoryService.MethodSignature method : cls.eligibleMethods()) {
                    if (method.signatureDisplay().equals(requirement.getTargetMethod())
                            || method.methodName().equals(requirement.getTargetMethod())) {
                        return method;
                    }
                }
            }
        }
        return null;
    }
}
