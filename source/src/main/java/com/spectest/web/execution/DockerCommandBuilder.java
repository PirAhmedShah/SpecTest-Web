package com.spectest.web.execution;

import java.nio.file.Path;
import java.util.List;

/**
 * Builds hardened, argument-array Docker CLI commands for ephemeral sandbox runs.
 */
public class DockerCommandBuilder {

    private final String dockerImage;
    private final String cpuLimit;
    private final String memoryLimit;

    public DockerCommandBuilder(String dockerImage, String cpuLimit, String memoryLimit) {
        this.dockerImage = dockerImage;
        this.cpuLimit = cpuLimit;
        this.memoryLimit = memoryLimit;
    }

    public List<String> buildDockerRunCommand(Path sandboxDir) {
        String hostMount = sandboxDir.toAbsolutePath().normalize() + ":/workspace:rw";
        return List.of(
            "docker", "run", "--rm",
            "--network=none",
            "--user", "1000:1000",
            "--cap-drop=ALL",
            "--cpus=" + cpuLimit,
            "--memory=" + memoryLimit,
            "-v", hostMount,
            "-w", "/workspace",
            dockerImage,
            "mvn", "-B", "test"
        );
    }
}
