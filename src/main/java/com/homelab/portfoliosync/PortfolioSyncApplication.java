package com.homelab.portfoliosync;

import com.homelab.portfoliosync.portfolio.PortfolioPerformanceReader;
import com.homelab.portfoliosync.portfolio.PortfolioPerformanceWriter;
import com.homelab.portfoliosync.portfolio.commons.constants.GlobalConstants;
import com.homelab.portfoliosync.portfolio.commons.constants.Messages;
import com.homelab.portfoliosync.portfolio.commons.enums.ExecutionMode;
import com.homelab.portfoliosync.portfolio.helpers.ActualBudgetHelper;
import com.homelab.portfoliosync.portfolio.helpers.EnvironmentHelper;
import com.homelab.portfoliosync.portfolio.model.Security;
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
        private static final String BASE_PATH = EnvironmentHelper.readEnvironment()
                        .get(GlobalConstants.PORTFOLIO_SYNC_BASE_PATH);
        private static final String SOURCE_PATH = BASE_PATH.concat(GlobalConstants.IMPORTS_PATH);
        private static final String TARGET_PATH = BASE_PATH.concat(GlobalConstants.DATA_PATH);
        private static final String FILENAME = EnvironmentHelper.readEnvironment()
                        .get(GlobalConstants.FILENAME_INPUT);

        /**
         * Main Method
         */
        public static void main(String[] args) {
                log.info(Messages.INIT_PORTFOLIO_SYNC_PROCESS);
                handleArgs(args);
                copyFileToWorkspace();

                Path portfolioPath = Path.of("data", FILENAME);
                PortfolioPerformanceReader reader = new PortfolioPerformanceReader();
                Document document = reader.read(portfolioPath);
                log.info(String.format(Messages.LOAD_SUCCESFULLY_XML, document.getDocumentElement().getNodeName()));

                List<Security> assets = handleAssets(document);
                handleFiles(assets);

                log.info(Messages.END_PORTFOLIO_SYNC_PROCESS);
        }

        /**
         * En base a los argumentos de entrada de la ejecucion, trabajamos con un modo u
         * otro
         * 
         * @param args Listado de argumentos de entrada
         */
        private static void handleArgs(String[] args) {
                for (String arg : args) {
                        arg = arg.replaceAll(GlobalConstants.DASH, GlobalConstants.EMPTY);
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
                log.info(String.format(Messages.COPYING_INPUT_FILE, FILENAME));
                Path sourceFilePath = Paths.get(SOURCE_PATH.concat(FILENAME));
                Path targetFilePath = Paths.get(TARGET_PATH.concat(FILENAME));
                try {
                        Files.copy(sourceFilePath, targetFilePath, StandardCopyOption.REPLACE_EXISTING);
                        log.info(Messages.COPIED_INPUT_FILE);
                } catch (IOException e) {
                        log.error(String.format(Messages.ERROR_COPYING_INPUT_FILE, FILENAME), e);
                }
        }

        /**
         * Obtiene la lista de securities (activos diferentes) a partir del xml
         * 
         * @param reader
         * @param document
         * @return
         */
        private static List<Security> handleAssets(Document document) {
                PortfolioPerformanceReader reader = new PortfolioPerformanceReader();
                List<Security> securities = reader.findSecurities(document);
                reader.addSharesBySecurity(document, securities);
                return securities;
        }
}