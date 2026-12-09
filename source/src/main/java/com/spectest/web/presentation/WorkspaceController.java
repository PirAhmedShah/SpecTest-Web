package com.spectest.web.presentation;

import com.spectest.web.parser.JavaAstInventoryService;
import com.spectest.web.persistence.AppUser;
import com.spectest.web.persistence.Requirement;
import com.spectest.web.persistence.Workspace;
import com.spectest.web.service.RequirementService;
import com.spectest.web.service.SpecTestException;
import com.spectest.web.service.WorkspaceService;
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
public class WorkspaceController {

    private final WorkspaceService workspaceService;
    private final RequirementService requirementService;
    private final CurrentUserHelper currentUserHelper;

    public WorkspaceController(
            WorkspaceService workspaceService,
            RequirementService requirementService,
            CurrentUserHelper currentUserHelper) {
        this.workspaceService = workspaceService;
        this.requirementService = requirementService;
        this.currentUserHelper = currentUserHelper;
    }

    @GetMapping("/workspaces/{id}")
    public String workspaceDetail(@PathVariable("id") Long id, Authentication authentication, Model model) {
        AppUser user = currentUserHelper.resolveUser(authentication);
        boolean isAdmin = currentUserHelper.isAdmin(authentication);
        Workspace workspace = workspaceService.getAccessibleWorkspace(id, user.getId(), isAdmin);
        JavaAstInventoryService.InventoryResult inventory = workspaceService.loadInventorySafely(workspace);
        List<Requirement> requirements = requirementService.listByWorkspace(id, user.getId(), isAdmin);
        boolean canEdit = isAdmin || workspace.getOwner().getId().equals(user.getId());

        model.addAttribute("workspace", workspace);
        model.addAttribute("inventory", inventory);
        model.addAttribute("requirements", requirements);
        model.addAttribute("canEdit", canEdit);
        model.addAttribute("currentUser", user);
        model.addAttribute("isAdmin", isAdmin);
        return "workspace-detail";
    }

    @PostMapping("/workspaces/{id}/rescan")
    public String rescanWorkspace(
            @PathVariable("id") Long id,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {
        AppUser user = currentUserHelper.resolveUser(authentication);
        boolean isAdmin = currentUserHelper.isAdmin(authentication);
        try {
            workspaceService.rescanWorkspace(id, user.getId(), isAdmin);
            redirectAttributes.addFlashAttribute("successMessage", "AST inventory re-scanned successfully.");
        } catch (SpecTestException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/workspaces/" + id;
    }

    @PostMapping("/workspaces/{id}/delete")
    public String deleteWorkspace(
            @PathVariable("id") Long id,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {
        AppUser user = currentUserHelper.resolveUser(authentication);
        boolean isAdmin = currentUserHelper.isAdmin(authentication);
        workspaceService.deleteWorkspace(id, user.getId(), isAdmin);
        redirectAttributes.addFlashAttribute("successMessage", "Workspace deleted.");
        return "redirect:/dashboard";
    }

    @PostMapping("/workspaces/{id}/requirements")
    public String createRequirement(
            @PathVariable("id") Long id,
            @RequestParam("title") String title,
            @RequestParam("statement") String statement,
            @RequestParam("targetClass") String targetClass,
            @RequestParam("targetMethod") String targetMethod,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {
        AppUser user = currentUserHelper.resolveUser(authentication);
        boolean isAdmin = currentUserHelper.isAdmin(authentication);
        try {
            Requirement req = requirementService.createRequirement(
                id, user.getId(), isAdmin, title, statement, targetClass, targetMethod);
            redirectAttributes.addFlashAttribute("successMessage",
                "Requirement " + req.getExternalKey() + " created.");
            return "redirect:/requirements/" + req.getId();
        } catch (SpecTestException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/workspaces/" + id;
        }
    }
}
