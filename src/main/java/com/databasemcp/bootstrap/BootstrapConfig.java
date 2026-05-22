package com.databasemcp.bootstrap;

import java.nio.file.Path;

public record BootstrapConfig(
        Path configPath,
        int serverPort,
        String serverHost,
        String loggingFile,
        String loggingLevel
) {
}
