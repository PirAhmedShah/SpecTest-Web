package com.spectest.web.execution;

import com.spectest.web.persistence.TestRun;
import com.spectest.web.persistence.Workspace;
import com.spectest.web.service.SandboxExecutionException;
import com.spectest.web.service.ValidationException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Executes untrusted workspace Maven tests strictly inside ephemeral, network-disabled,
 * resource-capped Docker containers while keeping the original workspace snapshot immutable.
 */
@Service
public class DockerSandboxFacade {

    private static final Logger log = LoggerFactory.getLogger(DockerSandboxFacade.class);

    private static final String JQWIK_DEPENDENCY_SNIPPET = """
                <dependency>
                    <groupId>net.jqwik</groupId>
                    <artifactId>jqwik</artifactId>
                    <version>1.9.2</version>
                    <scope>test</scope>
                </dependency>
        """;

    private final Path workspacesDir;
    private final String dockerImage;
    private final int timeoutSeconds;
    private final String cpuLimit;
    private final String memoryLimit;
    private final ProcessExecutor processExecutor;
    private final SurefireXmlParser surefireXmlParser;

    public DockerSandboxFacade(
            @Value("${spectest.storage.workspaces-dir:./data/workspaces}") String workspacesDir,
            @Value("${spectest.sandbox.docker-image:maven:3.9.9-eclipse-temurin-21}") String dockerImage,
            @Value("${spectest.sandbox.timeout-seconds:60}") int timeoutSeconds,
            @Value("${spectest.sandbox.cpu-limit:1}") String cpuLimit,
            @Value("${spectest.sandbox.memory-limit:1g}") String memoryLimit,
            ProcessExecutor processExecutor,
            SurefireXmlParser surefireXmlParser) {
        this.workspacesDir = Path.of(workspacesDir).toAbsolutePath().normalize();
        this.dockerImage = dockerImage;
        this.timeoutSeconds = Math.max(1, timeoutSeconds);
        this.cpuLimit = cpuLimit;
        this.memoryLimit = memoryLimit;
        this.processExecutor = processExecutor;
        this.surefireXmlParser = surefireXmlParser;
    }

    public SandboxOutcome executeInSandbox(Workspace workspace, TestRun.RunType runType) {
        Path sourceRoot = Path.of(workspace.getRootPath());
        if (!Files.isDirectory(sourceRoot)) {
            throw new ValidationException("Workspace source directory is not present on disk.");
        }

        Path sandboxDir = null;
        try {
            sandboxDir = Files.createTempDirectory("spectest-sandbox-");
            copyDirectory(sourceRoot, sandboxDir, true);

            if (runType == TestRun.RunType.GENERATED) {
                Path stagingDir = workspacesDir.resolve("generated-tests")
                    .resolve(String.valueOf(workspace.getId()))
                    .normalize();
                if (Files.isDirectory(stagingDir)) {
                    copyDirectory(stagingDir, sandboxDir, false);
                }
                ensureJqwikDependency(sandboxDir.resolve("pom.xml"));
            }

            List<String> command = List.of(
                "docker", "run", "--rm",
                "--network=none",
                "--user", "1000:1000",
                "--cap-drop=ALL",
                "--cpus=" + cpuLimit,
                "--memory=" + memoryLimit,
                "-v", sandboxDir.toAbsolutePath().normalize() + ":/workspace:rw",
                "-w", "/workspace",
                dockerImage,
                "mvn", "-B", "test"
            );

            log.info("Launching Docker sandbox runType={} workspaceId={} timeout={}s",
                runType, workspace.getId(), timeoutSeconds);
            ProcessExecutor.ExecutionOutcome outcome =
                processExecutor.execute(command, sandboxDir, Duration.ofSeconds(timeoutSeconds));

            List<SurefireXmlParser.ParsedTestResult> results =
                surefireXmlParser.parseReports(sandboxDir.resolve("target/surefire-reports"));

            if (outcome.timedOut()) {
                return new SandboxOutcome(
                    TestRun.Status.TIMED_OUT,
                    results,
                    "Sandbox execution timed out after " + timeoutSeconds + " seconds."
                );
            }
            if (outcome.exitCode() != 0 && results.isEmpty()) {
                throw new SandboxExecutionException(
                    "Sandbox Maven execution failed (exit code " + outcome.exitCode() + ") with no Surefire reports.");
            }
            return new SandboxOutcome(
                TestRun.Status.COMPLETED,
                results,
                "Sandbox execution completed with " + results.size() + " test result(s)."
            );
        } catch (IOException ex) {
            throw new SandboxExecutionException("Failed to prepare disposable sandbox directory.", ex);
        } finally {
            if (sandboxDir != null) {
                deleteDirectoryQuietly(sandboxDir);
            }
        }
    }

    private void copyDirectory(Path source, Path target, boolean excludeTargetDir) throws IOException {
        try (var stream = Files.walk(source)) {
            for (Path srcPath : stream.toList()) {
                Path relative = source.relativize(srcPath);
                if (excludeTargetDir && !relative.toString().isEmpty()
                        && "target".equals(relative.getName(0).toString())) {
                    continue;
                }
                Path destPath = target.resolve(relative.toString());
                if (Files.isDirectory(srcPath)) {
                    Files.createDirectories(destPath);
                } else {
                    Path parent = destPath.getParent();
                    if (parent != null) {
                        Files.createDirectories(parent);
                    }
                    Files.copy(srcPath, destPath, StandardCopyOption.REPLACE_EXISTING);
                }
            }
        }
    }

    private void ensureJqwikDependency(Path pomPath) throws IOException {
        if (!Files.isRegularFile(pomPath)) {
            return;
        }
        String pomContent = Files.readString(pomPath, StandardCharsets.UTF_8);
        if (pomContent.contains("net.jqwik")) {
            return;
        }
        String updated;
        if (pomContent.contains("</dependencies>")) {
            updated = pomContent.replace("</dependencies>", JQWIK_DEPENDENCY_SNIPPET + "    </dependencies>");
        } else if (pomContent.contains("</project>")) {
            updated = pomContent.replace("</project>",
                "    <dependencies>\n" + JQWIK_DEPENDENCY_SNIPPET + "    </dependencies>\n</project>");
        } else {
            updated = pomContent;
        }
        Files.writeString(pomPath, updated, StandardCharsets.UTF_8);
    }

    private void deleteDirectoryQuietly(Path dir) {
        try (var stream = Files.walk(dir)) {
            stream.sorted(Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException ignored) {
                    // Best-effort cleanup of temporary sandbox folder
                }
            });
        } catch (IOException ignored) {
            // Best-effort cleanup
        }
    }

    public record SandboxOutcome(
        TestRun.Status status,
        List<SurefireXmlParser.ParsedTestResult> results,
        String summaryMessage
    ) {
        public SandboxOutcome {
            results = results == null ? List.of() : List.copyOf(results);
        }
    }
}
