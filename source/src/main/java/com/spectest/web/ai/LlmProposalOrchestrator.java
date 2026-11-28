package com.spectest.web.ai;

import com.spectest.web.persistence.Invariant;
import com.spectest.web.persistence.Requirement;
import com.spectest.web.service.InvariantService;
import com.spectest.web.service.LlmIntegrationException;
import com.spectest.web.service.RequirementService;
import com.spectest.web.service.ValidationException;
import com.spectest.web.service.WorkspaceService;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Coordinates explicit user consent verification, LLM proposal retrieval,
 * persistence as DRAFT/MANUAL_ONLY invariants, and manual fallback on LLM failure.
 */
@Service
public class LlmProposalOrchestrator {

    private static final Logger log = LoggerFactory.getLogger(LlmProposalOrchestrator.class);

    private final LlmClient llmClient;
    private final RequirementService requirementService;
    private final WorkspaceService workspaceService;
    private final InvariantService invariantService;

    public LlmProposalOrchestrator(
            LlmClient llmClient,
            RequirementService requirementService,
            WorkspaceService workspaceService,
            InvariantService invariantService) {
        this.llmClient = llmClient;
        this.requirementService = requirementService;
        this.workspaceService = workspaceService;
        this.invariantService = invariantService;
    }

    public ConsentPreview prepareConsentPreview(Long reqId, String methodSignature, Long userId, boolean isAdmin) {
        Requirement requirement = requirementService.getRequirement(reqId, userId, isAdmin);
        return llmClient.buildConsentPreview(requirement, methodSignature);
    }

    public LlmProposalOutcome proposeAndSave(
            Long reqId,
            String methodSignature,
            boolean consentConfirmed,
            Long userId,
            boolean isAdmin) {
        if (!consentConfirmed) {
            throw new ValidationException(
                "Explicit user consent is required before sending requirement data to an external LLM.");
        }
        Requirement requirement = requirementService.getRequirement(reqId, userId, isAdmin);
        workspaceService.getOwnedOrAdminWorkspace(requirement.getWorkspace().getId(), userId, isAdmin);

        ConsentPreview preview = llmClient.buildConsentPreview(requirement, methodSignature);
        try {
            List<LlmProposal> proposals = llmClient.proposeInvariants(preview);
            List<Invariant> created = new ArrayList<>();
            for (LlmProposal proposal : proposals) {
                created.add(invariantService.saveLlmProposal(reqId, userId, isAdmin, proposal));
            }
            return new LlmProposalOutcome(
                true,
                false,
                "Created " + created.size() + " LLM-proposed invariant(s) for review.",
                created
            );
        } catch (LlmIntegrationException ex) {
            log.warn("LLM proposal fallback triggered for reqId={}: {}", reqId, ex.getMessage());
            return new LlmProposalOutcome(false, true, ex.getMessage(), List.of());
        }
    }
}
