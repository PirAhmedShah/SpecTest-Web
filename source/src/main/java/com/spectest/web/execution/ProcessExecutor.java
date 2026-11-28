package com.spectest.web.execution;

import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

public interface ProcessExecutor {

    ExecutionOutcome execute(List<String> command, Path workingDirectory, Duration timeout);

    record ExecutionOutcome(int exitCode, String stdout, String stderr, boolean timedOut) {
    }
}
