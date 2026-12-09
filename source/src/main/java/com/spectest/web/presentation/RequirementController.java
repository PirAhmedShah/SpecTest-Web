package com.spectest.web.presentation;

import com.spectest.web.ai.ConsentPreview;
import com.spectest.web.ai.LlmClient;
import com.spectest.web.ai.LlmProposalOrchestrator;
import com.spectest.web.ai.LlmProposalOutcome;
import com.spectest.web.persistence.AppUser;
import com.spectest.web.persistence.Invariant;
import com.spectest.web.persistence.Requirement;
import com.spectest.web.persistence.Workspace;
import com.spectest.web.service.InvariantService;
import com.spectest.web.service.RequirementService;
import com.spectest.web.service.SpecTestException;
import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class RequirementController {

    private final RequirementService requirementService;
    private final InvariantService invariantService;
    private final LlmProposalOrchestrator llmProposalOrchestrator;
    private final LlmClient llmClient;
    private final CurrentUserHelper currentUserHelper;

    public RequirementController(
            RequirementService requirementService,
            InvariantService invariantService,
            LlmProposalOrchestrator llmProposalOrchestrator,
            LlmClient llmClient,
            CurrentUserHelper currentUserHelper) {
        this.requirementService = requirementService;
        this.invariantService = invariantService;
        this.llmProposalOrchestrator = llmProposalOrchestrator;
        this.llmClient = llmClient;
        this.currentUserHelper = currentUserHelper;
    }

    @GetMapping("/requirements/{reqId}")
    public String requirementDetail(@PathVariable("reqId") Long reqId, Authentication authentication, Model model) {
        AppUser user = currentUserHelper.resolveUser(authentication);
        boolean isAdmin = currentUserHelper.isAdmin(authentication);
        Requirement requirement = requirementService.getRequirement(reqId, user.getId(), isAdmin);
        Workspace workspace = requirement.getWorkspace();
        List<Invariant> invariants = invariantService.listByRequirement(reqId, user.getId(), isAdmin);
        ConsentPreview consentPreview = llmProposalOrchestrator.prepareConsentPreview(
            reqId, requirement.getTargetMethod(), user.getId(), isAdmin);
        boolean canEdit = isAdmin || workspace.getOwner().getId().equals(user.getId());

        model.addAttribute("requirement", requirement);
        model.addAttribute("workspace", workspace);
        model.addAttribute("invariants", invariants);
        model.addAttribute("consentPreview", consentPreview);
        model.addAttribute("llmConfigured", llmClient.isConfigured());
        model.addAttribute("propertyTypes", Invariant.PropertyType.values());
        model.addAttribute("canEdit", canEdit);
        model.addAttribute("currentUser", user);
        model.addAttribute("isAdmin", isAdmin);
        return "requirement-detail";
    }

    @PostMapping("/requirements/{reqId}/edit")
    public String updateRequirement(
            @PathVariable("reqId") Long reqId,
            @RequestParam("title") String title,
            @RequestParam("statement") String statement,
            @RequestParam("targetClass") String targetClass,
            @RequestParam("targetMethod") String targetMethod,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {
        AppUser user = currentUserHelper.resolveUser(authentication);
        boolean isAdmin = currentUserHelper.isAdmin(authentication);
        try {
            requirementService.updateRequirement(
                reqId, user.getId(), isAdmin, title, statement, targetClass, targetMethod);
            redirectAttributes.addFlashAttribute("successMessage", "Requirement updated.");
        } catch (SpecTestException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/requirements/" + reqId;
    }

    @PostMapping("/requirements/{reqId}/delete")
    public String deleteRequirement(
            @PathVariable("reqId") Long reqId,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {
        AppUser user = currentUserHelper.resolveUser(authentication);
        boolean isAdmin = currentUserHelper.isAdmin(authentication);
        Requirement requirement = requirementService.getRequirement(reqId, user.getId(), isAdmin);
        Long workspaceId = requirement.getWorkspace().getId();
        requirementService.deleteRequirement(reqId, user.getId(), isAdmin);
        redirectAttributes.addFlashAttribute("successMessage", "Requirement deleted.");
        return "redirect:/workspaces/" + workspaceId;
    }

    @PostMapping("/requirements/{reqId}/invariants/manual")
    public String createManualInvariant(
            @PathVariable("reqId") Long reqId,
            @RequestParam("propertyType") Invariant.PropertyType propertyType,
            @RequestParam("configJson") String configJson,
            @RequestParam("rationale") String rationale,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {
        AppUser user = currentUserHelper.resolveUser(authentication);
        boolean isAdmin = currentUserHelper.isAdmin(authentication);
        try {
            invariantService.createManualInvariant(
                reqId, user.getId(), isAdmin, propertyType, configJson, rationale);
            redirectAttributes.addFlashAttribute("successMessage", "Invariant added for review.");
        } catch (SpecTestException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/requirements/" + reqId;
    }

    @PostMapping("/requirements/{reqId}/invariants/llm-propose")
    public String proposeWithLlm(
            @PathVariable("reqId") Long reqId,
            @RequestParam(value = "methodSignature", required = false) String methodSignature,
            @RequestParam(value = "consentConfirmed", defaultValue = "false") boolean consentConfirmed,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {
        AppUser user = currentUserHelper.resolveUser(authentication);
        boolean isAdmin = currentUserHelper.isAdmin(authentication);
        try {
            LlmProposalOutcome outcome = llmProposalOrchestrator.proposeAndSave(
                reqId, methodSignature, consentConfirmed, user.getId(), isAdmin);
            if (outcome.fallbackToManual()) {
                redirectAttributes.addFlashAttribute("errorMessage", outcome.message());
            } else {
                redirectAttributes.addFlashAttribute("successMessage", outcome.message());
            }
        } catch (SpecTestException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/requirements/" + reqId;
    }

    @PostMapping("/invariants/{invId}/review")
    public String reviewInvariant(
            @PathVariable("invId") Long invId,
            @RequestParam("decision") Invariant.Status decision,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {
        AppUser user = currentUserHelper.resolveUser(authentication);
        boolean isAdmin = currentUserHelper.isAdmin(authentication);
        Invariant invariant = invariantService.getInvariant(invId, user.getId(), isAdmin);
        Long reqId = invariant.getRequirement().getId();
        try {
            invariantService.reviewInvariant(invId, user.getId(), isAdmin, decision);
            redirectAttributes.addFlashAttribute("successMessage", "Invariant marked " + decision.name() + ".");
        } catch (SpecTestException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/requirements/" + reqId;
    }

    @PostMapping("/invariants/{invId}/delete")
    public String deleteInvariant(
            @PathVariable("invId") Long invId,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {
        AppUser user = currentUserHelper.resolveUser(authentication);
        boolean isAdmin = currentUserHelper.isAdmin(authentication);
        Invariant invariant = invariantService.getInvariant(invId, user.getId(), isAdmin);
        Long reqId = invariant.getRequirement().getId();
        invariantService.deleteInvariant(invId, user.getId(), isAdmin);
        redirectAttributes.addFlashAttribute("successMessage", "Invariant deleted.");
        return "redirect:/requirements/" + reqId;
    }
}
