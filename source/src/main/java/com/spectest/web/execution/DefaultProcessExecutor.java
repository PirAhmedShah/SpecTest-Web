package com.spectest.web.execution;

import com.spectest.web.service.SandboxExecutionException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.springframework.stereotype.Component;

@Component
public class DefaultProcessExecutor implements ProcessExecutor {

    @Override
    public ExecutionOutcome execute(List<String> command, Path workingDirectory, Duration timeout) {
        ProcessBuilder pb = new ProcessBuilder(command);
        pb.directory(workingDirectory.toFile());
        try {
            Process process = pb.start();
            CompletableFuture<String> stdoutFuture = CompletableFuture.supplyAsync(() -> readFully(process.getInputStream()));
            CompletableFuture<String> stderrFuture = CompletableFuture.supplyAsync(() -> readFully(process.getErrorStream()));

            boolean finished = process.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS);
            if (!finished) {
                process.destroyForcibly();
                process.waitFor(5, TimeUnit.SECONDS);
                return new ExecutionOutcome(-1, stdoutFuture.getNow(""), stderrFuture.getNow(""), true);
            }
            String stdout = stdoutFuture.join();
            String stderr = stderrFuture.join();
            return new ExecutionOutcome(process.exitValue(), stdout, stderr, false);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new SandboxExecutionException("Sandbox process execution was interrupted.", ex);
        } catch (IOException ex) {
            throw new SandboxExecutionException("Failed to start sandbox process.", ex);
        }
    }

    private String readFully(InputStream stream) {
        try (stream) {
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            return "";
        }
    }
}
