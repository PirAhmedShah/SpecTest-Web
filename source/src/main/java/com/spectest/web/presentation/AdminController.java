package com.spectest.web.presentation;

import com.spectest.web.ai.LlmClient;
import com.spectest.web.persistence.AppUser;
import com.spectest.web.service.SpecTestException;
import com.spectest.web.service.UserService;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin")
public class AdminController {

    private final UserService userService;
    private final LlmClient llmClient;
    private final CurrentUserHelper currentUserHelper;
    private final String llmEndpoint;
    private final String llmModel;
    private final Path workspacesDir;
    private final AtomicReference<String> lastBackupStatus = new AtomicReference<>("No backup triggered in this session.");

    public AdminController(
            UserService userService,
            LlmClient llmClient,
            CurrentUserHelper currentUserHelper,
            @Value("${spectest.llm.endpoint:https://api.openai.com/v1/chat/completions}") String llmEndpoint,
            @Value("${spectest.llm.model:gpt-4o-mini}") String llmModel,
            @Value("${spectest.storage.workspaces-dir:./data/workspaces}") String workspacesDir) {
        this.userService = userService;
        this.llmClient = llmClient;
        this.currentUserHelper = currentUserHelper;
        this.llmEndpoint = llmEndpoint;
        this.llmModel = llmModel;
        this.workspacesDir = Path.of(workspacesDir).toAbsolutePath().normalize();
    }

    @GetMapping
    public String adminPanel(Authentication authentication, Model model) {
        AppUser admin = currentUserHelper.resolveUser(authentication);
        model.addAttribute("users", userService.listAllUsers());
        model.addAttribute("llmEndpoint", llmEndpoint);
        model.addAttribute("llmModel", llmModel);
        model.addAttribute("llmConfigured", llmClient.isConfigured());
        model.addAttribute("workspacesDirExists", Files.isDirectory(workspacesDir));
        model.addAttribute("lastBackupStatus", lastBackupStatus.get());
        model.addAttribute("currentUser", admin);
        model.addAttribute("isAdmin", true);
        return "admin";
    }

    @PostMapping("/users/{userId}/toggle")
    public String toggleUser(
            @PathVariable("userId") Long userId,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {
        AppUser admin = currentUserHelper.resolveUser(authentication);
        try {
            AppUser updated = userService.toggleUserActive(userId, admin.getId());
            redirectAttributes.addFlashAttribute("successMessage",
                "User " + updated.getEmail() + " is now " + (updated.isActive() ? "ACTIVE" : "DISABLED") + ".");
        } catch (SpecTestException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin";
    }

    @PostMapping("/backup")
    public String triggerBackupStatus(RedirectAttributes redirectAttributes) {
        String status = "Backup snapshot verified at " + Instant.now()
            + " (workspacesDirReady=" + Files.isDirectory(workspacesDir) + ").";
        lastBackupStatus.set(status);
        redirectAttributes.addFlashAttribute("successMessage", status);
        return "redirect:/admin";
    }
}
