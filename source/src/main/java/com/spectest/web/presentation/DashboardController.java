package com.spectest.web.presentation;

import com.spectest.web.persistence.AppUser;
import com.spectest.web.persistence.Workspace;
import com.spectest.web.service.SpecTestException;
import com.spectest.web.service.WorkspaceService;
import java.io.IOException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class DashboardController {

    private final WorkspaceService workspaceService;
    private final CurrentUserHelper currentUserHelper;

    public DashboardController(WorkspaceService workspaceService, CurrentUserHelper currentUserHelper) {
        this.workspaceService = workspaceService;
        this.currentUserHelper = currentUserHelper;
    }

    @GetMapping("/dashboard")
    public String dashboard(Authentication authentication, Model model) {
        AppUser user = currentUserHelper.resolveUser(authentication);
        model.addAttribute("workspaces", workspaceService.listAccessibleWorkspaces(user.getId()));
        model.addAttribute("currentUser", user);
        model.addAttribute("isAdmin", currentUserHelper.isAdmin(authentication));
        return "dashboard";
    }

    @PostMapping("/workspaces")
    public String uploadWorkspace(
            @RequestParam("name") String name,
            @RequestParam("file") MultipartFile file,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {
        AppUser user = currentUserHelper.resolveUser(authentication);
        try {
            byte[] zipBytes = file == null ? new byte[0] : file.getBytes();
            Workspace workspace = workspaceService.createAndImportWorkspace(user.getId(), name, zipBytes);
            redirectAttributes.addFlashAttribute("successMessage",
                "Workspace '" + workspace.getName() + "' imported and parsed successfully.");
            return "redirect:/workspaces/" + workspace.getId();
        } catch (SpecTestException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/dashboard";
        } catch (IOException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", "Failed to read uploaded ZIP file.");
            return "redirect:/dashboard";
        }
    }
}
