package com.homelab.portfoliosync.portfolio;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;

import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import com.homelab.portfoliosync.portfolio.model.AccountTransaction;
import com.homelab.portfoliosync.portfolio.model.InvestmentPortfolio;
import com.homelab.portfoliosync.portfolio.model.Security;
import com.homelab.portfoliosync.portfolio.utils.ReaderUtils;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

public class PortfolioPerformanceReader {

    private static final Logger log = LoggerFactory.getLogger(PortfolioPerformanceReader.class);

    /**
     * Obtiene el DOM del fichero XML solicitado
     * 
     * @param xmlPath Ruta del fichero XML
     * @return DOM con el contenido del XML
     */
    public Document read(Path xmlPath) {
        if (!Files.exists(xmlPath)) {
            throw new IllegalArgumentException(
                    "No existe el fichero de Portfolio Performance: " + xmlPath);
        }

        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();

            // Evitamos que el parser resuelva entidades XML externas.
            factory.setFeature(
                    "http://apache.org/xml/features/disallow-doctype-decl",
                    true);
            factory.setFeature(
                    "http://xml.org/sax/features/external-general-entities",
                    false);
            factory.setFeature(
                    "http://xml.org/sax/features/external-parameter-entities",
                    false);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");

            DocumentBuilder builder = factory.newDocumentBuilder();

            Document document = builder.parse(xmlPath.toFile());
            document.getDocumentElement().normalize();

            return document;

        } catch (Exception e) {
            throw new IllegalStateException(
                    "No se ha podido leer el XML de Portfolio Performance",
                    e);
        }
    }

    /**
     * Obtiene el listado de portafolios existentes en el XML de entrada
     * 
     * @param document   XML completo con el contenido
     * @param securities
     * @return Listado de portafolios encontrados
     */
    public List<InvestmentPortfolio> findPortfolios(Document document, List<Security> securities,
            HashMap<Integer, Security> securityHash) {
        NodeList investNodeList = document.getElementsByTagName("portfolio");

        List<InvestmentPortfolio> portfolios = new ArrayList<>();

        for (int i = 0; i < investNodeList.getLength(); i++) {
            Node node = investNodeList.item(i);
            if (node.getNodeType() != Node.ELEMENT_NODE) {
                continue;
            }
            Element investElement = (Element) node;
            NodeList transactions = investElement.getElementsByTagName("transactions");

            Element element = (Element) transactions.item(0);
            if (element != null) {
                NodeList transactionList = element.getElementsByTagName("portfolio-transaction");
                // Añadir a un nuevo metodo
                for (int index = 0; index < transactionList.getLength(); index++) {
                    handlePortfolioTransaction(transactionList.item(index), securityHash);
                }

                String uuid = ReaderUtils.getDirectChildText(investElement, "uuid");
                String name = ReaderUtils.getDirectChildText(investElement, "name");
                if (name == null || name.isBlank()) {
                    continue;
                }

                portfolios.add(new InvestmentPortfolio(uuid, name));
            }
        }
        return portfolios;

    }

    private void handlePortfolioTransaction(Node transactionNode, HashMap<Integer, Security> securityHash) {

        Element transaction = (Element) transactionNode;
        String shares = ReaderUtils.getDirectChildText(transaction, "shares");
        String type = ReaderUtils.getDirectChildText(transaction, "type");
        Element securityElement = ReaderUtils.getDirectChildElement(transaction, "security");
        String security = "";
        if (securityElement != null && securityElement.hasAttribute("reference")) {
            security = securityElement.getAttribute("reference");
            String[] securityItems = security.split("/");
            security = securityItems[securityItems.length - 1];
            Integer securityIndex = ReaderUtils.getSecurityIndex(security);
            Security securityEntHash = securityHash.get(securityIndex);
            if (securityEntHash != null) {
                BigDecimal sharesBD = switch (type) {
                    case "BUY" -> securityEntHash.shares().add(BigDecimal.valueOf(Long.valueOf(shares), 8));
                    case "SELL" -> securityEntHash.shares().subtract(BigDecimal.valueOf(Long.valueOf(shares), 8));
                    default -> securityEntHash.shares();
                };
                securityHash.replace(securityIndex, ReaderUtils.buildSecurityChangingShares(securityEntHash, sharesBD));
            }
        }
    }

    /**
     * Obtiene el listado de securities (activos) existentes en el XML de entrada
     * 
     * @param document XML completo con el contenido
     * @return Listado de securities encontrados
     */
    public List<Security> findSecurities(Document document) {
        NodeList securityNodeList = document.getElementsByTagName("security");

        List<Security> securities = new ArrayList<>();

        for (int i = 0; i < securityNodeList.getLength(); i++) {
            Node node = securityNodeList.item(i);
            if (node.getNodeType() != Node.ELEMENT_NODE) {
                continue;
            }
            Element securityElement = (Element) node;
            if (ReaderUtils.getDirectChildText(securityElement, "name") != null) {
                String uuid = ReaderUtils.getDirectChildText(securityElement, "uuid");
                String name = ReaderUtils.getDirectChildText(securityElement, "name");
                String currency = ReaderUtils.getDirectChildText(securityElement, "currencyCode");
                String isin = ReaderUtils.getDirectChildText(securityElement, "isin");
                String ticker = ReaderUtils.getDirectChildText(securityElement, "tickerSymbol");
                BigDecimal lastPrice = BigDecimal.valueOf(Long.valueOf(getLastPrice(securityElement)), 8);

                if (name == null || name.isBlank()) {
                    continue;
                }

                securities.add(new Security(
                        uuid,
                        name,
                        currency,
                        isin != null ? isin : name,
                        ticker,
                        lastPrice,
                        new BigDecimal(0)));
            }
        }
        return securities;

    }

    /**
     * Obtain the last price recorded
     * 
     * @param securityElement Security element with all the history prices
     * @return Last price recorded
     */
    private String getLastPrice(Element securityElement) {
        Element pricesElement = ReaderUtils.getDirectChildElement(securityElement, "prices");
        if (pricesElement != null) {
            NodeList priceNodeList = pricesElement.getElementsByTagName("price");
            Element lastPrice = (Element) priceNodeList.item(priceNodeList.getLength() - 1);
            return lastPrice.getAttribute("v");
        }
        return null;
    }

    public void addSharesBySecurity(Document document, List<Security> securities) {
        NodeList accountsNodeList = document.getElementsByTagName("accounts");
        Map<String, BigDecimal> sharesBySecurityUuid = new HashMap<>();
        List<Security> securitiesWithShares = new ArrayList<>();
        Set<String> processedPortfolioUuids = new HashSet<>();
        if (accountsNodeList.getLength() > 0) {
            Element accountsElement = (Element) accountsNodeList.item(0);
            List<Element> accountElements = ReaderUtils.getDirectChildElements(accountsElement, "account");
            for (Element element : accountElements) {
                Element transactionsElement = ReaderUtils.getDirectChildElement(element, "transactions");

                List<Element> accountTransactions = ReaderUtils.getDirectChildElements(transactionsElement,
                        "account-transaction");
                int i = 0;
                for (Element accountTransaction : accountTransactions) {
                    if (accountTransaction.hasAttribute("reference")) {
                        continue;
                    }
                    i++;
                    Element crossEntry = ReaderUtils.getDirectChildElement(accountTransaction, "crossEntry");
                    if (crossEntry == null)
                        continue;
                    Element portfolioElement = ReaderUtils.getDirectChildElement(crossEntry, "portfolio");
                    String portfolioUuid = ReaderUtils.getDirectChildText(portfolioElement, "uuid");

                    /*
                     * El XML puede serializar el mismo portfolio dentro de
                     * varios crossEntry. Lo procesamos una única vez.
                     */
                    if (!processedPortfolioUuids.add(portfolioUuid)) {
                        continue;
                    }

                    String portfolioName = ReaderUtils.getDirectChildText(portfolioElement, "name");
                    Element portfolioTransactionsElement = ReaderUtils.getDirectChildElement(portfolioElement,
                            "transactions");
                    List<Element> portfolioTransactions = ReaderUtils
                            .getDirectChildElements(portfolioTransactionsElement, "portfolio-transaction");

                    for (Element portfolioTransaction : portfolioTransactions) {

                        /*
                         * Igual que con account-transaction:
                         * algunas son solo referencias.
                         */
                        if (portfolioTransaction.hasAttribute("reference")) {
                            continue;
                        }

                        String type = ReaderUtils.getDirectChildText(portfolioTransaction, "type");

                        String sharesRaw = ReaderUtils.getDirectChildText(portfolioTransaction, "shares");

                        Element securityElement = ReaderUtils.getDirectChildElement(portfolioTransaction, "security");
                        String securityReference = securityElement.getAttribute("reference");
                        Security security = ReaderUtils.resolveSecurity(securityReference, securities);
                        Long shares = Long.parseLong(sharesRaw);
                        BigDecimal signedShares = BigDecimal.valueOf(Long.valueOf(shares), 8);
                        signedShares = switch (type) {
                            case "BUY", "TRANSFER_IN" -> signedShares;
                            case "SELL", "TRANSFER_OUT" -> signedShares.negate();
                            default -> new BigDecimal(0);
                        };

                        if (signedShares == new BigDecimal(0)) {
                            continue;
                        }
                        sharesBySecurityUuid.merge(security.uuid(), signedShares, BigDecimal::add);

                        log.debug("Portfolio: {} | Security: {} | Type: {} | Shares: {}", portfolioName,
                                security.name(), type, signedShares);
                    }
                }
            }
            for (Security security : securities) {
                securitiesWithShares.add(new Security(
                        security.uuid(),
                        security.name(),
                        security.currency(),
                        security.isin(),
                        security.ticker(),
                        security.lastPrice(),
                        sharesBySecurityUuid.get(security.uuid())));
            }
            securities.clear();
            securities.addAll(securitiesWithShares);
        }
    }

    private List<AccountTransaction> getAllAccountTransactions(Element accountElement, List<Security> securities) {
        List<AccountTransaction> accountTransactions = new ArrayList<>();
        Element transactionsElement = ReaderUtils.getDirectChildElement(accountElement, "transactions");

        if (transactionsElement == null) {
            return accountTransactions;
        }

        List<Element> transactionElements = ReaderUtils.getDirectChildElements(transactionsElement,
                "account-transaction");

        for (Element transactionElement : transactionElements) {
            if (transactionElement.hasAttribute("reference"))
                continue;
            String date = ReaderUtils.getDirectChildText(transactionElement, "date");
            String type = ReaderUtils.getDirectChildText(transactionElement, "type");
            String amountRaw = ReaderUtils.getDirectChildText(transactionElement, "amount");
            BigDecimal amount = new BigDecimal(amountRaw).movePointLeft(2);
            amount = ReaderUtils.applyAccountTransactionSign(type, amount);
            accountTransactions.add(new AccountTransaction(type, amount, date));

            // BigDecimal shares = new BigDecimal(Long.parseLong(
            // ReaderUtils.getDirectChildText(transactionElement, "shares")));

            // Element securityElement =
            // ReaderUtils.getDirectChildElement(transactionElement, "security");

            // String securityReference = securityElement.getAttribute("reference");
        }

        return accountTransactions;
    }
}
