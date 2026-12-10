package com.spectest.web.presentation;

import com.spectest.web.execution.TestRunService;
import com.spectest.web.persistence.AppUser;
import com.spectest.web.persistence.TestResult;
import com.spectest.web.persistence.TestRun;
import com.spectest.web.persistence.Workspace;
import com.spectest.web.reporting.CsvReportService;
import com.spectest.web.reporting.HtmlReportService;
import com.spectest.web.reporting.JsonReportService;
import com.spectest.web.service.SpecTestException;
import com.spectest.web.service.WorkspaceService;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class TestRunController {

    private final TestRunService testRunService;
    private final WorkspaceService workspaceService;
    private final HtmlReportService htmlReportService;
    private final CsvReportService csvReportService;
    private final JsonReportService jsonReportService;
    private final CurrentUserHelper currentUserHelper;

    public TestRunController(
            TestRunService testRunService,
            WorkspaceService workspaceService,
            HtmlReportService htmlReportService,
            CsvReportService csvReportService,
            JsonReportService jsonReportService,
            CurrentUserHelper currentUserHelper) {
        this.testRunService = testRunService;
        this.workspaceService = workspaceService;
        this.htmlReportService = htmlReportService;
        this.csvReportService = csvReportService;
        this.jsonReportService = jsonReportService;
        this.currentUserHelper = currentUserHelper;
    }

    @GetMapping("/workspaces/{id}/runs")
    public String listRuns(@PathVariable("id") Long id, Authentication authentication, Model model) {
        AppUser user = currentUserHelper.resolveUser(authentication);
        boolean isAdmin = currentUserHelper.isAdmin(authentication);
        Workspace workspace = workspaceService.getAccessibleWorkspace(id, user.getId(), isAdmin);
        List<TestRun> runs = testRunService.listByWorkspace(id, user.getId(), isAdmin);
        boolean hasActiveRuns = runs.stream()
            .anyMatch(r -> r.getStatus() == TestRun.Status.QUEUED || r.getStatus() == TestRun.Status.RUNNING);
        boolean canEdit = isAdmin || workspace.getOwner().getId().equals(user.getId());

        model.addAttribute("workspace", workspace);
        model.addAttribute("runs", runs);
        model.addAttribute("hasActiveRuns", hasActiveRuns);
        model.addAttribute("canEdit", canEdit);
        model.addAttribute("currentUser", user);
        model.addAttribute("isAdmin", isAdmin);
        return "test-runs";
    }

    @PostMapping("/workspaces/{id}/runs")
    public String triggerRun(
            @PathVariable("id") Long id,
            @RequestParam("runType") TestRun.RunType runType,
            @RequestParam(value = "sampleCount", defaultValue = "100") int sampleCount,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {
        AppUser user = currentUserHelper.resolveUser(authentication);
        boolean isAdmin = currentUserHelper.isAdmin(authentication);
        try {
            TestRun run = testRunService.triggerRun(id, runType, sampleCount, user.getId(), isAdmin);
            redirectAttributes.addFlashAttribute("successMessage",
                "Test run #" + run.getId() + " (" + runType.name() + ") queued.");
            return "redirect:/runs/" + run.getId();
        } catch (SpecTestException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/workspaces/" + id + "/runs";
        }
    }

    @GetMapping("/runs/{runId}")
    public String runDetail(@PathVariable("runId") Long runId, Authentication authentication, Model model) {
        AppUser user = currentUserHelper.resolveUser(authentication);
        boolean isAdmin = currentUserHelper.isAdmin(authentication);
        TestRun run = testRunService.getRun(runId, user.getId(), isAdmin);
        List<TestResult> results = testRunService.getResults(runId, user.getId(), isAdmin);
        boolean isActive = run.getStatus() == TestRun.Status.QUEUED || run.getStatus() == TestRun.Status.RUNNING;

        model.addAttribute("run", run);
        model.addAttribute("workspace", run.getWorkspace());
        model.addAttribute("results", results);
        model.addAttribute("isActive", isActive);
        model.addAttribute("passedCount", countOutcome(results, TestResult.Outcome.PASSED));
        model.addAttribute("failedCount", countOutcome(results, TestResult.Outcome.FAILED));
        model.addAttribute("errorCount", countOutcome(results, TestResult.Outcome.ERROR));
        model.addAttribute("skippedCount", countOutcome(results, TestResult.Outcome.SKIPPED));
        model.addAttribute("timedOutCount", countOutcome(results, TestResult.Outcome.TIMED_OUT));
        model.addAttribute("currentUser", user);
        model.addAttribute("isAdmin", isAdmin);
        return "run-detail";
    }

    @GetMapping("/runs/{runId}/report.html")
    public ResponseEntity<byte[]> downloadHtmlReport(
            @PathVariable("runId") Long runId,
            Authentication authentication) {
        AppUser user = currentUserHelper.resolveUser(authentication);
        boolean isAdmin = currentUserHelper.isAdmin(authentication);
        String html = htmlReportService.generateHtmlReport(runId, user.getId(), isAdmin);
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"spectest-run-" + runId + ".html\"")
            .contentType(new MediaType(MediaType.TEXT_HTML, StandardCharsets.UTF_8))
            .body(html.getBytes(StandardCharsets.UTF_8));
    }

    @GetMapping("/runs/{runId}/report.csv")
    public ResponseEntity<byte[]> downloadCsvReport(
            @PathVariable("runId") Long runId,
            Authentication authentication) {
        AppUser user = currentUserHelper.resolveUser(authentication);
        boolean isAdmin = currentUserHelper.isAdmin(authentication);
        String csv = csvReportService.generateCsvReport(runId, user.getId(), isAdmin);
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"spectest-run-" + runId + ".csv\"")
            .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
            .body(csv.getBytes(StandardCharsets.UTF_8));
    }

    @GetMapping("/runs/{runId}/report.json")
    public ResponseEntity<byte[]> downloadJsonReport(
            @PathVariable("runId") Long runId,
            Authentication authentication) {
        AppUser user = currentUserHelper.resolveUser(authentication);
        boolean isAdmin = currentUserHelper.isAdmin(authentication);
        String json = jsonReportService.generateJsonReport(runId, user.getId(), isAdmin);
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"spectest-run-" + runId + ".json\"")
            .contentType(new MediaType(MediaType.APPLICATION_JSON, StandardCharsets.UTF_8))
            .body(json.getBytes(StandardCharsets.UTF_8));
    }

    private long countOutcome(List<TestResult> results, TestResult.Outcome outcome) {
        return results.stream().filter(r -> r.getOutcome() == outcome).count();
    }
}
