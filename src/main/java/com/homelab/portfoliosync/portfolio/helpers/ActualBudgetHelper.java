package com.homelab.portfoliosync.portfolio.helpers;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.YearMonth;
import java.util.Map;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.homelab.portfoliosync.portfolio.model.actual_budget.ActualAccountsResponse;
import com.homelab.portfoliosync.portfolio.model.actual_budget.ActualAdjustmentResponse;

public class ActualBudgetHelper {

    private static final Logger log = LoggerFactory.getLogger(ActualBudgetHelper.class);

    private final Map<String, String> environment;

    public ActualBudgetHelper() {
        this.environment = EnvironmentHelper.readEnvironment(
                Path.of(".env"));
    }

    public ActualAdjustmentResponse buildAccountSync(String accountId, BigDecimal portfolioValue, YearMonth month) {
        ObjectMapper mapper = new ObjectMapper();
        mapper.findAndRegisterModules();
        ActualAdjustmentResponse response = null;
        ProcessBuilder processBuilder = new ProcessBuilder("node", "index.js", "apply-adjustment", accountId,
                portfolioValue.toPlainString(), month.toString());
        putEnvironment(processBuilder);
        Process process;
        String stdout = null;
        String stderr;
        try {
            process = processBuilder.start();

            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream()))) {
                stdout = reader.lines()
                        .collect(Collectors.joining(System.lineSeparator()));
            }

            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getErrorStream()))) {
                stderr = reader.lines()
                        .collect(Collectors.joining(System.lineSeparator()));
            }

            int exitCode = process.waitFor();

            if (exitCode != 0) {
                throw new IllegalStateException(
                        "Actual bridge ha fallado:\n" + stderr);
            }

            response = mapper.readValue(stdout, ActualAdjustmentResponse.class);
        } catch (InterruptedException e) {
            log.error("Error al esperar por el final del proceso node", e);
        } catch (IOException e) {
            log.error("Error al leer las cuentas de Actual Budget", e);
        }
        return response;
    }

    public ActualAccountsResponse readActualAccounts() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.findAndRegisterModules();
        ActualAccountsResponse response = null;
        ProcessBuilder processBuilder = new ProcessBuilder("node", "index.js", "get-accounts");
        putEnvironment(processBuilder);
        Process process;
        String stdout = null;
        String stderr;
        try {
            process = processBuilder.start();

            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream()))) {
                stdout = reader.lines()
                        .collect(Collectors.joining(System.lineSeparator()));
            }

            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getErrorStream()))) {
                stderr = reader.lines()
                        .collect(Collectors.joining(System.lineSeparator()));
            }

            int exitCode = process.waitFor();

            if (exitCode != 0) {
                throw new IllegalStateException(
                        "Actual bridge ha fallado:\n" + stderr);
            }

            response = mapper.readValue(stdout, ActualAccountsResponse.class);
        } catch (InterruptedException e) {
            log.error("Error al esperar por el final del proceso node", e);
        } catch (IOException e) {
            log.error("Error al leer las cuentas de Actual Budget", e);
        }
        return response;
    }

    private void putEnvironment(ProcessBuilder processBuilder) {
        Map<String, String> environment = EnvironmentHelper.readEnvironment(
                Path.of(".env"));

        String caCert = environment.get("ACTUAL_CA_CERT");

        if (caCert == null || caCert.isBlank()) {
            throw new IllegalStateException(
                    "Falta ACTUAL_CA_CERT en .env");
        }

        processBuilder.directory(Path.of("actual-bridge").toFile());
        processBuilder.environment().put("NODE_EXTRA_CA_CERTS", caCert);
        processBuilder.redirectErrorStream(false);
    }
}
