package com.spectest.web.presentation;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.spectest.web.persistence.AppUser;
import com.spectest.web.persistence.TestResult;
import com.spectest.web.persistence.TestResultRepository;
import com.spectest.web.persistence.TestRun;
import com.spectest.web.persistence.TestRunRepository;
import com.spectest.web.persistence.Workspace;
import com.spectest.web.persistence.WorkspaceRepository;
import com.spectest.web.service.UserService;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class TestRunControllerTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    UserService userService;

    @Autowired
    WorkspaceRepository workspaceRepository;

    @Autowired
    TestRunRepository testRunRepository;

    @Autowired
    TestResultRepository testResultRepository;

    @Test
    void exportsCsvAndJsonWithHeadersAndEnforcesWorkspaceIsolation() throws Exception {
        AppUser owner = userService.registerUser("cr001-owner@spectest.local", "Owner", "Password12345!");
        userService.registerUser("cr001-other@spectest.local", "Other", "Password12345!");

        Workspace ws = new Workspace();
        ws.setOwner(owner);
        ws.setName("CR001 Export WS");
        ws.setRootPath("/tmp/cr001");
        ws.setSourceHash("f00d1234");
        ws.setState(Workspace.State.PARSED);
        ws = workspaceRepository.save(ws);

        TestRun run = new TestRun();
        run.setWorkspace(ws);
        run.setRunType(TestRun.RunType.BASELINE);
        run.setSampleCount(100);
        run.setStatus(TestRun.Status.COMPLETED);
        run.setCompletedAt(Instant.now());
        run = testRunRepository.save(run);

        TestResult res = new TestResult();
        res.setTestRun(run);
        res.setTestName("com.demo.CalcTest#addsNumbers");
        res.setOutcome(TestResult.Outcome.PASSED);
        res.setDurationMs(22L);
        testResultRepository.save(res);

        mockMvc.perform(get("/runs/" + run.getId())
                .with(user("cr001-owner@spectest.local").roles("USER")))
            .andExpect(status().isOk())
            .andExpect(content().string(containsString("Download CSV")))
            .andExpect(content().string(containsString("Download JSON")));

        mockMvc.perform(get("/runs/" + run.getId() + "/report.csv")
                .with(user("cr001-owner@spectest.local").roles("USER")))
            .andExpect(status().isOk())
            .andExpect(header().string("Content-Type", containsString("text/csv")))
            .andExpect(header().string("Content-Disposition",
                containsString("spectest-run-" + run.getId() + ".csv")))
            .andExpect(content().string(containsString(
                "run_id,workspace_name,source_hash,run_type,sample_count,test_name,invariant_id,outcome,duration_ms,failure_message")))
            .andExpect(content().string(containsString("com.demo.CalcTest#addsNumbers")));

        mockMvc.perform(get("/runs/" + run.getId() + "/report.json")
                .with(user("cr001-owner@spectest.local").roles("USER")))
            .andExpect(status().isOk())
            .andExpect(header().string("Content-Type", containsString("application/json")))
            .andExpect(header().string("Content-Disposition",
                containsString("spectest-run-" + run.getId() + ".json")))
            .andExpect(jsonPath("$.workspaceName").value("CR001 Export WS"))
            .andExpect(jsonPath("$.sourceHash").value("f00d1234"))
            .andExpect(jsonPath("$.summary.passed").value(1))
            .andExpect(jsonPath("$.results[0].outcome").value("PASSED"));

        mockMvc.perform(get("/runs/" + run.getId() + "/report.csv")
                .with(user("cr001-other@spectest.local").roles("USER")))
            .andExpect(status().isForbidden());

        mockMvc.perform(get("/runs/" + run.getId() + "/report.json")
                .with(user("cr001-other@spectest.local").roles("USER")))
            .andExpect(status().isForbidden());
    }
}
