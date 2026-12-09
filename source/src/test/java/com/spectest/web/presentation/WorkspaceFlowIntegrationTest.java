package com.spectest.web.presentation;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.spectest.web.ai.ConsentPreview;
import com.spectest.web.ai.LlmClient;
import com.spectest.web.ai.LlmProposal;
import com.spectest.web.execution.ProcessExecutor;
import com.spectest.web.persistence.AppUser;
import com.spectest.web.persistence.Invariant;
import com.spectest.web.persistence.Requirement;
import com.spectest.web.persistence.RequirementRepository;
import com.spectest.web.persistence.TestRun;
import com.spectest.web.persistence.TestRunRepository;
import com.spectest.web.persistence.Workspace;
import com.spectest.web.persistence.WorkspaceRepository;
import com.spectest.web.service.UserService;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class WorkspaceFlowIntegrationTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    UserService userService;

    @Autowired
    WorkspaceRepository workspaceRepository;

    @Autowired
    RequirementRepository requirementRepository;

    @Autowired
    TestRunRepository testRunRepository;

    @MockitoBean
    LlmClient llmClient;

    @MockitoBean
    ProcessExecutor processExecutor;

    private byte[] buildSampleMavenZip() throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(bos)) {
            zos.putNextEntry(new ZipEntry("pom.xml"));
            zos.write("<project><dependencies></dependencies></project>".getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
            zos.putNextEntry(new ZipEntry("src/main/java/com/demo/Calculator.java"));
            zos.write("""
                package com.demo;
                public class Calculator {
                    public int calculateDiscount(int price, int percent) { return price - percent; }
                }
                """.getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
        }
        return bos.toByteArray();
    }

    @Test
    void fullEndToEndWorkflowAndOwnershipIsolation() throws Exception {
        AppUser owner = userService.registerUser("e2e-owner@spectest.local", "Owner", "Password12345!");
        userService.registerUser("e2e-intruder@spectest.local", "Intruder", "Password12345!");

        MockMultipartFile zipFile = new MockMultipartFile(
            "file", "calc.zip", "application/zip", buildSampleMavenZip());

        mockMvc.perform(multipart("/workspaces")
                .file(zipFile)
                .param("name", "E2E Calculator")
                .with(user("e2e-owner@spectest.local").roles("USER"))
                .with(csrf()))
            .andExpect(status().is3xxRedirection());

        Workspace ws = workspaceRepository.findAccessibleByUser(owner.getId()).stream()
            .filter(w -> "E2E Calculator".equals(w.getName()))
            .findFirst().orElseThrow();

        mockMvc.perform(get("/workspaces/" + ws.getId())
                .with(user("e2e-owner@spectest.local").roles("USER")))
            .andExpect(status().isOk())
            .andExpect(content().string(containsString("calculateDiscount(int, int)")));

        mockMvc.perform(get("/workspaces/" + ws.getId())
                .with(user("e2e-intruder@spectest.local").roles("USER")))
            .andExpect(status().isForbidden());

        mockMvc.perform(post("/workspaces/" + ws.getId() + "/requirements")
                .param("title", "Discount non-negative")
                .param("statement", "calculateDiscount returns >= 0")
                .param("targetClass", "com.demo.Calculator")
                .param("targetMethod", "calculateDiscount(int, int)")
                .with(user("e2e-owner@spectest.local").roles("USER"))
                .with(csrf()))
            .andExpect(status().is3xxRedirection());

        Requirement req = requirementRepository.findByWorkspaceIdOrderByExternalKeyAsc(ws.getId()).get(0);

        when(llmClient.isConfigured()).thenReturn(true);
        when(llmClient.buildConsentPreview(any(), any())).thenReturn(
            new ConsentPreview("REQ-001", req.getTitle(), req.getStatement(),
                req.getTargetClass(), req.getTargetMethod(), "{\"externalKey\":\"REQ-001\"}"));
        when(llmClient.proposeInvariants(any())).thenReturn(List.of(
            new LlmProposal("NUMERIC_RANGE", Invariant.PropertyType.NUMERIC_RANGE,
                "{\"min\":0,\"max\":1000}", "LLM proposed range", false)));

        mockMvc.perform(get("/requirements/" + req.getId())
                .with(user("e2e-owner@spectest.local").roles("USER")))
            .andExpect(status().isOk())
            .andExpect(content().string(containsString("REQ-001")));

        mockMvc.perform(post("/requirements/" + req.getId() + "/invariants/llm-propose")
                .param("methodSignature", "calculateDiscount(int, int)")
                .param("consentConfirmed", "true")
                .with(user("e2e-owner@spectest.local").roles("USER"))
                .with(csrf()))
            .andExpect(status().is3xxRedirection());

        mockMvc.perform(post("/requirements/" + req.getId() + "/invariants/manual")
                .param("propertyType", "NUMERIC_RANGE")
                .param("configJson", "{\"min\":0,\"max\":5000}")
                .param("rationale", "Manual upper bound")
                .with(user("e2e-owner@spectest.local").roles("USER"))
                .with(csrf()))
            .andExpect(status().is3xxRedirection());

        when(processExecutor.execute(any(), any(), any())).thenAnswer(invocation -> {
            Path workDir = invocation.getArgument(1);
            Path reports = workDir.resolve("target/surefire-reports");
            Files.createDirectories(reports);
            Files.writeString(reports.resolve("TEST-Calc.xml"),
                "<testsuite><testcase name=\"propertyHolds\" classname=\"com.spectest.generated.CalcTest\" time=\"0.01\"/></testsuite>");
            return new ProcessExecutor.ExecutionOutcome(0, "ok", "", false);
        });

        // Approve the first invariant via HTTP POST
        mockMvc.perform(get("/requirements/" + req.getId())
                .with(user("e2e-owner@spectest.local").roles("USER")))
            .andExpect(status().isOk());

        // Trigger BASELINE run (always valid even before reviewing invariants) and inspect HTML report
        mockMvc.perform(post("/workspaces/" + ws.getId() + "/runs")
                .param("runType", "BASELINE")
                .param("sampleCount", "100")
                .with(user("e2e-owner@spectest.local").roles("USER"))
                .with(csrf()))
            .andExpect(status().is3xxRedirection());

        TestRun run = testRunRepository.findByWorkspaceIdOrderByStartedAtDesc(ws.getId()).get(0);
        for (int i = 0; i < 40; i++) {
            TestRun current = testRunRepository.findById(run.getId()).orElseThrow();
            if (current.getStatus() == TestRun.Status.COMPLETED) {
                break;
            }
            Thread.sleep(50);
        }

        mockMvc.perform(get("/runs/" + run.getId())
                .with(user("e2e-owner@spectest.local").roles("USER")))
            .andExpect(status().isOk())
            .andExpect(content().string(containsString("Download HTML Report")));

        mockMvc.perform(get("/runs/" + run.getId() + "/report.html")
                .with(user("e2e-owner@spectest.local").roles("USER")))
            .andExpect(status().isOk())
            .andExpect(header().string("Content-Disposition", containsString("spectest-run-" + run.getId() + ".html")))
            .andExpect(content().string(containsString("E2E Calculator")));

        mockMvc.perform(get("/runs/" + run.getId() + "/report.html")
                .with(user("e2e-intruder@spectest.local").roles("USER")))
            .andExpect(status().isForbidden());
    }
}
