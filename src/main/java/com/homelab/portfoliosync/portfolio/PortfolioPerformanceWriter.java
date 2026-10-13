package com.homelab.portfoliosync.portfolio;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.homelab.portfoliosync.portfolio.commons.constants.GlobalConstants;
import com.homelab.portfoliosync.portfolio.commons.constants.Messages;
import com.homelab.portfoliosync.portfolio.helpers.EnvironmentHelper;
import com.homelab.portfoliosync.portfolio.model.Security;
import com.homelab.portfoliosync.portfolio.model.actual_budget.ActualAccountsResponse;
import com.homelab.portfoliosync.portfolio.model.json.AssetsByAccount.Assets;
import com.homelab.portfoliosync.portfolio.model.json.actual_budget_review.ActualBudgetSync;
import com.homelab.portfoliosync.portfolio.model.json.actual_budget_review.ActualBudgetSyncFile;
import com.homelab.portfoliosync.portfolio.model.json.human_review.AssetHistory;
import com.homelab.portfoliosync.portfolio.model.json.human_review.AssetHistoryFile;
import com.homelab.portfoliosync.portfolio.model.json.human_review.AssetMonthlySnapshot;
import com.homelab.portfoliosync.portfolio.utils.WriterUtils;

public class PortfolioPerformanceWriter {

    private static final String BASE_PATH = EnvironmentHelper.readEnvironment()
            .get(GlobalConstants.PORTFOLIO_SYNC_OUTPUT_DATA_BASE_PATH);
    private static final String FILENAME_BY_ASSETS = EnvironmentHelper.readEnvironment()
            .get(GlobalConstants.FILENAME_BY_ASSETS);
    private static final String FILENAME_GLOBAL = EnvironmentHelper.readEnvironment()
            .get(GlobalConstants.FILENAME_GLOBAL);

    private static final Logger log = LoggerFactory.getLogger(PortfolioPerformanceWriter.class);

    /**
     * Guarda el archivo resultantes de los assets de forma unificada
     * 
     * @param assets Assets a guardar con sus respectivos datos
     */
    public static void handleGeneralFile(List<Security> assets, ActualAccountsResponse actualAccountsResponse) {
        Path path = createIfNotExist(FILENAME_GLOBAL);
        writeGeneralJson(path, assets, actualAccountsResponse);
    }

    /**
     * Guarda el archivo resultantes de los assets individualmente
     * 
     * @param assets Assets a guardar con sus respectivos datos
     */
    public static void handleFileByAssets(List<Security> assets) {
        Path path = createIfNotExist(FILENAME_BY_ASSETS);
        writeByAssetsJson(path, assets);
        logChanges(path);
    }

    /**
     * Escribe el fichero json de assets individuales
     * 
     * @param filePath Ruta del fichero a actualizar/crear
     * @param assets   Activos con los datos a actualizar
     */
    private static void writeByAssetsJson(Path filePath, List<Security> assets) {
        ObjectMapper mapper = new ObjectMapper();
        mapper.findAndRegisterModules();
        AssetHistoryFile assetHistoryFile;

        try {
            assetHistoryFile = mapper.readValue(filePath.toFile(), AssetHistoryFile.class);
        } catch (IOException e) {
            assetHistoryFile = new AssetHistoryFile();
        }

        if (assetHistoryFile.getAssetHistory() == null) {
            assetHistoryFile.setAssetHistory(new ArrayList<>());
        }

        List<AssetHistory> assetHistoryList = assetHistoryFile.getAssetHistory();

        for (Security asset : assets) {
            AssetHistory assetHistory = assetHistoryList.stream()
                    .filter(history -> Objects.equals(history.getIsin(), asset.isin()))
                    .findFirst()
                    .orElseGet(() -> WriterUtils.addNewAssetHistory(asset, assetHistoryList));

            WriterUtils.addNewAssetMonthlySnapshot(asset, assetHistory);
        }

        try {
            mapper.writerWithDefaultPrettyPrinter()
                    .writeValue(filePath.toFile(), assetHistoryFile);
        } catch (IOException e) {
            throw new UncheckedIOException(Messages.ERROR_WRITING_ASSETS, e);
        }
    }

    /**
     * 
     * @param filePath               Ruta del fichero a actualizar/crear
     * @param assets                 Activos con los datos nuevos a actualizar en el
     *                               json
     * @param actualAccountsResponse Datos de Actual Budget a utilizar en el json
     */
    private static void writeGeneralJson(Path filePath, List<Security> assets,
            ActualAccountsResponse actualAccountsResponse) {
        ObjectMapper mapper = new ObjectMapper();
        mapper.findAndRegisterModules();

        ActualBudgetSyncFile actualBudgetSyncFile;

        try {
            actualBudgetSyncFile = mapper.readValue(filePath.toFile(), ActualBudgetSyncFile.class);
        } catch (IOException e) {
            actualBudgetSyncFile = new ActualBudgetSyncFile();
        }

        if (actualBudgetSyncFile.getActualBudgetSyncList() == null) {
            actualBudgetSyncFile.setActualBudgetSyncList(new ArrayList<>());
        }

        List<ActualBudgetSync> actualBudgetSyncList = actualBudgetSyncFile.getActualBudgetSyncList();
        ActualBudgetSync actualBudgetSync = actualBudgetSyncList.stream()
                // .filter(sync -> sync.getMonth().equals(YearMonth.now().minusMonths(1))).findFirst().orElse(null);
                .filter(sync -> sync.getMonth().equals(YearMonth.now())).findFirst().orElse(null);

        if (actualBudgetSync != null) {
            // Existe datos del mes actual (estamos reejecutando el script este mes)
            WriterUtils.addNewActualBudgetSync(actualBudgetSyncList, actualBudgetSync, assets, actualAccountsResponse);
        } else {
            // No existen datos del mes actual. Registro nuevo
            WriterUtils.addNewActualBudgetSync(actualBudgetSyncList, assets, actualAccountsResponse);
        }

        try {
            mapper.writerWithDefaultPrettyPrinter()
                    .writeValue(filePath.toFile(), actualBudgetSyncFile);
        } catch (IOException e) {
            throw new UncheckedIOException(Messages.ERROR_WRITING_GLOBAL, e);
        }

    }

    /**
     * Loggea los resultados de los ajustes por asset por consola
     * 
     * @param path Ruta del fichero a leer para poder loggear los datos
     */
    private static void logChanges(Path path) {
        ObjectMapper mapper = new ObjectMapper();
        mapper.findAndRegisterModules();

        AssetHistoryFile assetHistoryFile;

        try {
            assetHistoryFile = mapper.readValue(path.toFile(), AssetHistoryFile.class);
            final String EQUALS_STR = "=".repeat(50);
            final String NEW_LINE = "\n";
            StringBuilder loggerInfo = new StringBuilder(NEW_LINE.repeat(3)).append(EQUALS_STR).append(NEW_LINE);
            BigDecimal globalPerformance = new BigDecimal(0);
            for (AssetHistory assetHistory : assetHistoryFile.getAssetHistory()) {
                List<AssetMonthlySnapshot> snapshots = assetHistory.getAssetMonthlySnapshots();
                if (snapshots.size() >= 2) {
                    AssetMonthlySnapshot snapshotThisMonth = snapshots.get(snapshots.size() - 1);
                    AssetMonthlySnapshot snapshotPreviousMonth = snapshots.get(snapshots.size() - 2);
                    BigDecimal performance = snapshotThisMonth.getValue().subtract(snapshotPreviousMonth.getValue());
                    String currency = "EUR".equals(assetHistory.getCurrency()) ? " €" : " $";
                    loggerInfo.append(assetHistory.getName()).append(": ").append(performance).append(currency)
                            .append(NEW_LINE);
                    if (!assetHistory.getName().equals(Assets.BITCOIN.getName())) {
                        globalPerformance = globalPerformance.add(performance);
                    }
                }
            }
            loggerInfo.append(EQUALS_STR).append(NEW_LINE);
            loggerInfo.append("Global performance (No cripto): ").append(globalPerformance).append(" €")
                    .append(NEW_LINE);
            loggerInfo.append(EQUALS_STR);
            loggerInfo.append(NEW_LINE.repeat(3));
            log.info(loggerInfo.toString());
        } catch (IOException e) {
            assetHistoryFile = new AssetHistoryFile();
            assetHistoryFile.setAssetHistory(new ArrayList<>());
        }

    }

    /**
     * Crea el fichero si no existe
     * 
     * @param filename Nombre del fichero a crear
     * @return Ruta del fichero creado
     */
    private static Path createIfNotExist(String filename) {
        final String pathFile = BASE_PATH.concat(filename);
        Path path = Paths.get(pathFile);
        if (!Files.exists(path, LinkOption.NOFOLLOW_LINKS)) {
            try {
                Files.createFile(path);
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
        return path;
    }
}
