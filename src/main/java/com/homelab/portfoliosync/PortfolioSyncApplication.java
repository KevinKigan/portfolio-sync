package com.homelab.portfoliosync;

import com.homelab.portfoliosync.portfolio.PortfolioPerformanceReader;
import com.homelab.portfoliosync.portfolio.PortfolioPerformanceWriter;
import com.homelab.portfoliosync.portfolio.helpers.ActualBudgetHelper;
import com.homelab.portfoliosync.portfolio.model.Security;
import com.homelab.portfoliosync.portfolio.model.enums.ExecutionMode;
import com.homelab.portfoliosync.portfolio.utils.WriterUtils;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.w3c.dom.Document;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.List;

public class PortfolioSyncApplication {

        private static final Logger log = LoggerFactory.getLogger(PortfolioSyncApplication.class);

        private static final String BASE_PATH = "/home/kevin/homelab/scripts/portfolio-sync/";
        private static final String SOURCE_PATH = BASE_PATH.concat("imports/");
        private static final String TARGET_PATH = BASE_PATH.concat("data/");
        private static final String FILENAME = "sync_portfolio.xml";

        public static void main(String[] args) {
                log.info("Iniciando Portfolio Sync");
                handleArgs(args);
                copyFileToWorkspace();

                Path portfolioPath = Path.of("data", FILENAME);
                PortfolioPerformanceReader reader = new PortfolioPerformanceReader();
                Document document = reader.read(portfolioPath);
                log.info("XML de Portfolio Performance cargado correctamente. Elemento raíz: {}",
                                document.getDocumentElement().getNodeName());

                List<Security> assets = handleAssets(reader, document);
                handleFiles(assets);

                log.info("Portfolio Sync finalizado");
        }

        private static void handleArgs(String[] args) {
                for (String arg : args) {
                        arg = arg.replaceAll("-", "");
                        if (ExecutionMode.PREVIEW.name().equalsIgnoreCase(arg)) {
                                WriterUtils.executionMode = ExecutionMode.PREVIEW;
                        }
                        if (ExecutionMode.APPLY.name().equalsIgnoreCase(arg)) {
                                WriterUtils.executionMode = ExecutionMode.APPLY;
                        }
                }
        }

        /**
         * Guarda los archivos resultantes de los assets tanto individualmente como en
         * conjunto de forma unificada
         * 
         * @param assets Assets a guardar con sus respectivos datos
         */
        private static void handleFiles(List<Security> assets) {
                ActualBudgetHelper actualHelper = new ActualBudgetHelper();
                PortfolioPerformanceWriter.handleFileByAssets(assets);
                PortfolioPerformanceWriter.handleGeneralFile(assets, actualHelper.readActualAccounts());
        }

        /**
         * Copy source data of Portfolio Parformance from sourcePath to targetPath
         * (workspace) to use it
         */
        private static void copyFileToWorkspace() {
                log.info("Copiando fichero de entrada: {}\nSource: {}\nTarget: {}", FILENAME, SOURCE_PATH, TARGET_PATH);
                Path sourceFilePath = Paths.get(SOURCE_PATH.concat(FILENAME));
                Path targetFilePath = Paths.get(TARGET_PATH.concat(FILENAME));
                try {
                        Files.copy(sourceFilePath, targetFilePath, StandardCopyOption.REPLACE_EXISTING);
                        log.info("Fichero copiado correctamente");
                } catch (IOException e) {
                        log.error("No se ha podido copiar el fichero fuente de datos (" + FILENAME + ")", e);
                }
        }

        private static List<Security> handleAssets(PortfolioPerformanceReader reader, Document document) {
                List<Security> securities = reader.findSecurities(document);
                reader.addSharesBySecurity(document, securities);
                return securities;
        }
}