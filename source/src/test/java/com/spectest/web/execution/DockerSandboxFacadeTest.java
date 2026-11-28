package com.spectest.web.execution;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.spectest.web.persistence.TestResult;
import com.spectest.web.persistence.TestRun;
import com.spectest.web.persistence.Workspace;
import com.spectest.web.service.SandboxExecutionException;
import com.spectest.web.service.ValidationException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DockerSandboxFacadeTest {

    @TempDir
    Path tempDir;

    private Workspace setupWorkspace(Long id, Path snapshotDir, Path workspacesDir) throws Exception {
        Files.createDirectories(snapshotDir.resolve("src/main/java/com/demo"));
        Files.writeString(snapshotDir.resolve("pom.xml"),
            "<project><dependencies></dependencies></project>");
        Files.writeString(snapshotDir.resolve("src/main/java/com/demo/App.java"),
            "package com.demo; public class App {}");

        Path stagedGen = workspacesDir.resolve("generated-tests/" + id + "/src/test/java/com/spectest/generated");
        Files.createDirectories(stagedGen);
        Files.writeString(stagedGen.resolve("Req001Inv1PropertyTest.java"),
            "package com.spectest.generated; public class Req001Inv1PropertyTest {}");

        Workspace ws = new Workspace() {
            @Override
            public Long getId() {
                return id;
            }
        };
        ws.setName("Sandbox WS");
        ws.setRootPath(snapshotDir.toString());
        return ws;
    }

    @Test
    void isolatesBaselineFromGeneratedAndEnforcesHardenedDockerCliArgs() throws Exception {
        Path workspacesDir = tempDir.resolve("workspaces");
        Path snapshotDir = workspacesDir.resolve("ws-snapshot");
        Workspace ws = setupWorkspace(42L, snapshotDir, workspacesDir);

        AtomicReference<List<String>> capturedCommand = new AtomicReference<>();
        AtomicReference<Boolean> hadGeneratedTestInSandbox = new AtomicReference<>(false);
        AtomicReference<Boolean> hadJqwikInSandboxPom = new AtomicReference<>(false);

        ProcessExecutor mockExecutor = (cmd, workDir, timeout) -> {
            capturedCommand.set(cmd);
            hadGeneratedTestInSandbox.set(Files.exists(
                workDir.resolve("src/test/java/com/spectest/generated/Req001Inv1PropertyTest.java")));
            try {
                hadJqwikInSandboxPom.set(Files.readString(workDir.resolve("pom.xml")).contains("net.jqwik"));
                Path reports = workDir.resolve("target/surefire-reports");
                Files.createDirectories(reports);
                Files.writeString(reports.resolve("TEST-Baseline.xml"),
                    "<testsuite><testcase name=\"ok\" classname=\"BaselineTest\" time=\"0.02\"/></testsuite>");
            } catch (Exception ignored) {
                // ignore
            }
            return new ProcessExecutor.ExecutionOutcome(0, "ok", "", false);
        };

        DockerSandboxFacade facade = new DockerSandboxFacade(
            workspacesDir.toString(), "maven:3.9.9-eclipse-temurin-21", 60, "1", "1g",
            mockExecutor, new SurefireXmlParser());

        DockerSandboxFacade.SandboxOutcome baselineOutcome = facade.executeInSandbox(ws, TestRun.RunType.BASELINE);
        assertEquals(TestRun.Status.COMPLETED, baselineOutcome.status());
        assertFalse(hadGeneratedTestInSandbox.get());
        assertFalse(hadJqwikInSandboxPom.get());
        assertEquals(1, baselineOutcome.results().size());
        assertEquals(TestResult.Outcome.PASSED, baselineOutcome.results().get(0).outcome());

        List<String> cmd = capturedCommand.get();
        assertEquals("docker", cmd.get(0));
        assertTrue(cmd.contains("--network=none"));
        assertTrue(cmd.contains("--cap-drop=ALL"));
        assertTrue(cmd.contains("--user"));
        assertTrue(cmd.contains("1000:1000"));
        assertTrue(cmd.contains("--cpus=1"));
        assertTrue(cmd.contains("--memory=1g"));
        assertFalse(cmd.contains("sh"));
        assertFalse(cmd.contains("-c"));

        DockerSandboxFacade.SandboxOutcome generatedOutcome = facade.executeInSandbox(ws, TestRun.RunType.GENERATED);
        assertEquals(TestRun.Status.COMPLETED, generatedOutcome.status());
        assertTrue(hadGeneratedTestInSandbox.get());
        assertTrue(hadJqwikInSandboxPom.get());
        assertFalse(Files.exists(snapshotDir.resolve("src/test/java/com/spectest/generated")));
        assertFalse(Files.readString(snapshotDir.resolve("pom.xml")).contains("net.jqwik"));
    }

    @Test
    void returnsTimedOutAndThrowsOnNonZeroWithoutReportsAndMissingDirectory() throws Exception {
        Path workspacesDir = tempDir.resolve("workspaces2");
        Path snapshotDir = workspacesDir.resolve("ws-snapshot2");
        Workspace ws = setupWorkspace(43L, snapshotDir, workspacesDir);

        ProcessExecutor timeoutExecutor = (cmd, workDir, timeout) ->
            new ProcessExecutor.ExecutionOutcome(-1, "", "timeout", true);
        DockerSandboxFacade timeoutFacade = new DockerSandboxFacade(
            workspacesDir.toString(), "maven:3.9.9-eclipse-temurin-21", 60, "1", "1g",
            timeoutExecutor, new SurefireXmlParser());
        assertEquals(TestRun.Status.TIMED_OUT, timeoutFacade.executeInSandbox(ws, TestRun.RunType.BASELINE).status());

        ProcessExecutor failingExecutor = (cmd, workDir, timeout) ->
            new ProcessExecutor.ExecutionOutcome(1, "", "compile error", false);
        DockerSandboxFacade failingFacade = new DockerSandboxFacade(
            workspacesDir.toString(), "maven:3.9.9-eclipse-temurin-21", 60, "1", "1g",
            failingExecutor, new SurefireXmlParser());
        assertThrows(SandboxExecutionException.class, () -> failingFacade.executeInSandbox(ws, TestRun.RunType.BASELINE));

        Workspace missingWs = new Workspace();
        missingWs.setRootPath(tempDir.resolve("does-not-exist").toString());
        assertThrows(ValidationException.class, () -> failingFacade.executeInSandbox(missingWs, TestRun.RunType.BASELINE));
    }
}
