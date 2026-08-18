package com.homelab.portfoliosync.portfolio.helpers;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.stream.Collectors;

public final class EnvironmentHelper {

    private static Map<String, String> environment;

    private EnvironmentHelper() {
    }

    public static Map<String, String> readEnvironment() {
        if (environment == null) {
            environment = EnvironmentHelper.readEnvironment(Path.of(".env"));
        }
        return environment;

    }

    private static Map<String, String> readEnvironment(Path path) {
        try {
            return Files.readAllLines(path)
                    .stream()
                    .map(String::trim)
                    .filter(line -> !line.isBlank())
                    .filter(line -> !line.startsWith("#"))
                    .map(line -> line.split("=", 2))
                    .filter(parts -> parts.length == 2)
                    .collect(Collectors.toMap(
                            parts -> parts[0].trim(),
                            parts -> parts[1].trim()));

        } catch (IOException e) {
            throw new IllegalStateException(
                    "No se ha podido leer el fichero .env",
                    e);
        }
    }
}
