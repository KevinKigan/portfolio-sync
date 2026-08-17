package com.homelab.portfoliosync.portfolio.helpers;

import java.io.IOException;
import java.io.StringReader;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

public class CurrencyConverterImpl implements CurrencyConverter {

    private BigDecimal usdRate;

    @Override
    public BigDecimal convert(BigDecimal amount, String fromCurrency, String toCurrency) {
        if (fromCurrency.equals(toCurrency)) {
            return amount;
        }
        if (!"EUR".equals(toCurrency)) {
            throw new IllegalArgumentException("Por ahora solo se soportan conversiones hacia EUR");
        }
        if ("USD".equals(fromCurrency)) {
            BigDecimal rate = getUsdRate();
            return convertUsdToEur(amount, rate);
        }
        throw new IllegalArgumentException(
                "Moneda no soportada: " + fromCurrency);

    }

    private BigDecimal convertUsdToEur(
            BigDecimal amountUsd,
            BigDecimal eurUsdRate) {
        return amountUsd.divide(
                eurUsdRate,
                10,
                RoundingMode.HALF_UP);
    }

    private BigDecimal getUsdRate() {
        if (usdRate == null) {
            usdRate = fetchUsdRate();
        }

        return usdRate;
    }

    private BigDecimal fetchUsdRate() {
        HttpClient client = HttpClient.newHttpClient();

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(
                        "https://www.ecb.europa.eu/stats/eurofxref/eurofxref-daily.xml"))
                .GET()
                .build();

        try {
            HttpResponse<String> response = client.send(
                    request,
                    HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                throw new IllegalStateException(
                        "Error consultando BCE. HTTP " + response.statusCode());
            }
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            DocumentBuilder builder;
            try {
                builder = factory.newDocumentBuilder();
                Document document = builder.parse(new InputSource(new StringReader(response.body())));
                NodeList cubes = document.getElementsByTagName("Cube");
                for (int index = 0; index < cubes.getLength(); index++) {
                    Element element = (Element) cubes.item(index);
                    element.hasAttribute("currency");
                    if ("USD".equals(element.getAttribute("currency"))) {
                        return new BigDecimal(element.getAttribute("rate"));
                    }
                }
            } catch (ParserConfigurationException e) {
                // TODO Auto-generated catch block
                e.printStackTrace();
            } catch (SAXException e) {
                // TODO Auto-generated catch block
                e.printStackTrace();
            }

        } catch (IOException | InterruptedException e) {
            // TODO Auto-generated catch block
            e.printStackTrace();
        }
        throw new IllegalArgumentException("No se ha encontrado la moneda en el European Central Exchange");
    }

}
